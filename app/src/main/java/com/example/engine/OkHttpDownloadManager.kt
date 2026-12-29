package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.webkit.CookieManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class DownloadTaskProgress(
    val id: Long,
    val url: String,
    val fileName: String,
    val mimeType: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: String = "DOWNLOADING", // "DOWNLOADING", "PAUSED", "COMPLETED", "FAILED"
    val isIncognito: Boolean = false,
    val savedUri: Uri? = null
)

/**
 * Resumable HTTP downloader powered by OkHttp with pause/resume (HTTP Range),
 * live speed & byte progress reporting, and zero extra storage permissions.
 * Streams into an app-private `.part` file and moves cleanly to MediaStore.Downloads upon completion.
 */
class OkHttpDownloadManager(
    private val context: Context,
    private val onStatusChanged: (id: Long, status: String, savedUri: Uri?, totalBytes: Long) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val partDir = File(context.applicationContext.filesDir, "download_parts").apply { mkdirs() }
    private val activeCalls = ConcurrentHashMap<Long, Call>()
    private val pauseFlags = ConcurrentHashMap<Long, AtomicBoolean>()

    private val _progress = MutableStateFlow<Map<Long, DownloadTaskProgress>>(emptyMap())
    val progress: StateFlow<Map<Long, DownloadTaskProgress>> = _progress.asStateFlow()

    fun startOrResume(
        id: Long,
        url: String,
        fileName: String,
        mimeType: String,
        userAgent: String,
        isIncognito: Boolean
    ) {
        if (activeCalls.containsKey(id)) return
        val paused = AtomicBoolean(false)
        pauseFlags[id] = paused

        val partFile = partFileFor(id)
        val existingBytes = if (partFile.exists()) partFile.length() else 0L

        updateProgress(
            DownloadTaskProgress(
                id = id,
                url = url,
                fileName = fileName,
                mimeType = mimeType,
                downloadedBytes = existingBytes,
                totalBytes = _progress.value[id]?.totalBytes ?: 0L,
                speedBytesPerSec = 0L,
                status = "DOWNLOADING",
                isIncognito = isIncognito
            )
        )

        Thread({
            runDownload(
                id = id,
                url = url,
                fileName = fileName,
                mimeType = mimeType,
                userAgent = userAgent,
                isIncognito = isIncognito,
                partFile = partFile,
                initialBytes = existingBytes,
                pauseFlag = paused
            )
        }, "PerisaiDownload-$id").start()
    }

    fun pause(id: Long) {
        pauseFlags[id]?.set(true)
        activeCalls.remove(id)?.cancel()
        val cur = _progress.value[id] ?: return
        val next = cur.copy(status = "PAUSED", speedBytesPerSec = 0L)
        updateProgress(next)
        notifyStatus(id, "PAUSED", null, next.totalBytes)
    }

    fun cancelAndClean(id: Long) {
        pauseFlags[id]?.set(true)
        activeCalls.remove(id)?.cancel()
        partFileFor(id).takeIf { it.exists() }?.delete()
        _progress.update { it - id }
        pauseFlags.remove(id)
    }

    fun release() {
        activeCalls.values.forEach { runCatching { it.cancel() } }
        activeCalls.clear()
        pauseFlags.clear()
    }

    private fun runDownload(
        id: Long,
        url: String,
        fileName: String,
        mimeType: String,
        userAgent: String,
        isIncognito: Boolean,
        partFile: File,
        initialBytes: Long,
        pauseFlag: AtomicBoolean
    ) {
        try {
            val reqBuilder = Request.Builder().url(url)
            if (userAgent.isNotBlank()) {
                reqBuilder.header("User-Agent", userAgent)
            }
            if (!isIncognito) {
                runCatching {
                    CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }?.let {
                        reqBuilder.header("Cookie", it)
                    }
                }
            }
            if (initialBytes > 0L) {
                reqBuilder.header("Range", "bytes=$initialBytes-")
            }

            val call = client.newCall(reqBuilder.build())
            activeCalls[id] = call

            val response = call.execute()
            response.use { res ->
                if (!res.isSuccessful && res.code != 206) {
                    if (res.code == 416 && partFile.exists() && partFile.length() > 0L) {
                        // File already completely downloaded in partFile
                        val uri = savePartToPublicDownloads(partFile, fileName, mimeType)
                        if (uri != null) {
                            markCompleted(id, url, fileName, mimeType, partFile.length(), isIncognito, uri, partFile)
                            return
                        }
                    }
                    markFailed(id, url, fileName, mimeType, initialBytes, isIncognito)
                    return
                }

                val isResumed = (res.code == 206 && initialBytes > 0L)
                val body = res.body ?: run {
                    markFailed(id, url, fileName, mimeType, initialBytes, isIncognito)
                    return
                }
                val contentLength = body.contentLength()
                val totalBytes = when {
                    isResumed && contentLength > 0L -> initialBytes + contentLength
                    contentLength > 0L -> contentLength
                    else -> _progress.value[id]?.totalBytes ?: 0L
                }
                val append = isResumed
                var downloaded = if (append) initialBytes else 0L
                val resolvedMime = mimeType.ifBlank {
                    body.contentType()?.toString()?.substringBefore(';').orEmpty().ifBlank { "application/octet-stream" }
                }

                var lastReportTime = System.currentTimeMillis()
                var lastReportBytes = downloaded

                body.byteStream().use { input ->
                    FileOutputStream(partFile, append).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (pauseFlag.get()) {
                                val pausedState = DownloadTaskProgress(
                                    id = id,
                                    url = url,
                                    fileName = fileName,
                                    mimeType = resolvedMime,
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes,
                                    speedBytesPerSec = 0L,
                                    status = "PAUSED",
                                    isIncognito = isIncognito
                                )
                                updateProgress(pausedState)
                                notifyStatus(id, "PAUSED", null, totalBytes)
                                return
                            }
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            val dt = now - lastReportTime
                            if (dt >= 250L) {
                                val speed = ((downloaded - lastReportBytes) * 1000L / dt.coerceAtLeast(1L)).coerceAtLeast(0L)
                                lastReportTime = now
                                lastReportBytes = downloaded
                                updateProgress(
                                    DownloadTaskProgress(
                                        id = id,
                                        url = url,
                                        fileName = fileName,
                                        mimeType = resolvedMime,
                                        downloadedBytes = downloaded,
                                        totalBytes = totalBytes,
                                        speedBytesPerSec = speed,
                                        status = "DOWNLOADING",
                                        isIncognito = isIncognito
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (pauseFlag.get()) {
                    val pausedState = DownloadTaskProgress(
                        id = id,
                        url = url,
                        fileName = fileName,
                        mimeType = resolvedMime,
                        downloadedBytes = downloaded,
                        totalBytes = totalBytes,
                        speedBytesPerSec = 0L,
                        status = "PAUSED",
                        isIncognito = isIncognito
                    )
                    updateProgress(pausedState)
                    notifyStatus(id, "PAUSED", null, totalBytes)
                    return
                }

                val savedUri = savePartToPublicDownloads(partFile, fileName, resolvedMime)
                if (savedUri != null) {
                    markCompleted(id, url, fileName, resolvedMime, downloaded, isIncognito, savedUri, partFile)
                } else {
                    markFailed(id, url, fileName, resolvedMime, downloaded, isIncognito)
                }
            }
        } catch (_: Throwable) {
            if (!pauseFlag.get()) {
                markFailed(id, url, fileName, mimeType, partFile.takeIf { it.exists() }?.length() ?: initialBytes, isIncognito)
            }
        } finally {
            activeCalls.remove(id)
        }
    }

    private fun savePartToPublicDownloads(partFile: File, fileName: String, mimeType: String): Uri? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    partFile.inputStream().use { input -> input.copyTo(out) }
                } ?: return null
                val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                context.contentResolver.update(uri, done, null, null)
                uri
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: File(context.filesDir, "downloads")
                dir.mkdirs()
                val target = File(dir, fileName)
                partFile.inputStream().use { input ->
                    FileOutputStream(target).use { out -> input.copyTo(out) }
                }
                Uri.fromFile(target)
            }
        }.getOrNull()
    }

    private fun markCompleted(
        id: Long,
        url: String,
        fileName: String,
        mimeType: String,
        totalBytes: Long,
        isIncognito: Boolean,
        uri: Uri,
        partFile: File
    ) {
        partFile.takeIf { it.exists() }?.delete()
        updateProgress(
            DownloadTaskProgress(
                id = id,
                url = url,
                fileName = fileName,
                mimeType = mimeType,
                downloadedBytes = totalBytes,
                totalBytes = totalBytes,
                speedBytesPerSec = 0L,
                status = "COMPLETED",
                isIncognito = isIncognito,
                savedUri = uri
            )
        )
        notifyStatus(id, "COMPLETED", uri, totalBytes)
    }

    private fun markFailed(
        id: Long,
        url: String,
        fileName: String,
        mimeType: String,
        downloadedBytes: Long,
        isIncognito: Boolean
    ) {
        updateProgress(
            DownloadTaskProgress(
                id = id,
                url = url,
                fileName = fileName,
                mimeType = mimeType,
                downloadedBytes = downloadedBytes,
                totalBytes = _progress.value[id]?.totalBytes ?: 0L,
                speedBytesPerSec = 0L,
                status = "FAILED",
                isIncognito = isIncognito
            )
        )
        notifyStatus(id, "FAILED", null, downloadedBytes)
    }

    private fun partFileFor(id: Long): File = File(partDir, "dl_$id.part")

    private fun updateProgress(item: DownloadTaskProgress) {
        _progress.update { it + (item.id to item) }
    }

    private fun notifyStatus(id: Long, status: String, uri: Uri?, totalBytes: Long) {
        mainHandler.post { onStatusChanged(id, status, uri, totalBytes) }
    }
}
