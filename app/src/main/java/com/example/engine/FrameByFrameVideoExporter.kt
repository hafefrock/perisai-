package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Base64
import android.view.Surface
import android.webkit.JavascriptInterface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FrameExportState(
    val isExporting: Boolean = false,
    val framesAdded: Int = 0,
    val fileName: String = "",
    val tabId: String? = null,
    val selectedAudioName: String? = null
)

sealed interface FrameExportResult {
    data class Success(
        val tabId: String?,
        val uri: Uri?,
        val fileName: String,
        val framesWritten: Int,
        val durationSeconds: Int,
        val savedInGallery: Boolean,
        val hasAudio: Boolean = false
    ) : FrameExportResult

    data class Cancelled(val tabId: String?, val fileName: String) : FrameExportResult
    data class Failure(val tabId: String?, val message: String) : FrameExportResult
}

/**
 * Hardware-accelerated frame-by-frame MP4 encoder powered by MediaCodec + MediaMuxer.
 * Accepts deterministic frames (PNG/JPEG/WebP data URLs or raw Base64) from local web projects
 * and optionally muxes a user-selected AAC (.m4a/.mp4) audio track trimmed to video duration.
 */
class FrameByFrameVideoExporter(
    private val context: Context,
    private val onResult: (FrameExportResult) -> Unit
) {
    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(FrameExportState())
    val state: StateFlow<FrameExportState> = _state.asStateFlow()

    private var selectedAudioUri: Uri? = null
    private var selectedAudioName: String? = null

    private var codec: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var inputSurface: Surface? = null
    private var pfd: ParcelFileDescriptor? = null
    private var mediaStoreUri: Uri? = null
    private var fallbackFile: File? = null
    private var savedInGallery = false
    private var muxerStarted = false
    private var trackIndex = -1
    private var audioTrackIndex = -1
    private var audioExtractor: MediaExtractor? = null

    private var encWidth = 720
    private var encHeight = 1280
    private var fps = 30
    private var frameIntervalUs = 1_000_000L / 30L
    private var framesSubmitted = 0
    private var framesWritten = 0
    private var activeFileName = ""
    private var activeTabId: String? = null
    private var bufferInfo = MediaCodec.BufferInfo()
    private var dstRect = Rect()
    private var lastPtsUs = -1L

    /**
     * Validates and stores an optional AAC audio track (.m4a / .mp4 audio) to mux into the next MP4 export.
     * Returns Pair(success, optionalErrorMessageInIndonesian).
     */
    fun setAudioTrack(uri: Uri, displayName: String): Pair<Boolean, String?> = synchronized(lock) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var foundAac = false
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/mp4a")) {
                    foundAac = true
                    break
                }
            }
            if (!foundAac) {
                return false to "Format audio belum didukung. Gunakan file AAC (.m4a / .mp4)."
            }
            selectedAudioUri = uri
            selectedAudioName = displayName.ifBlank { "audio.m4a" }
            _state.value = _state.value.copy(selectedAudioName = selectedAudioName)
            return true to null
        } catch (_: Throwable) {
            return false to "Tidak dapat membaca file audio."
        } finally {
            runCatching { extractor.release() }
        }
    }

    fun clearAudioTrack() = synchronized(lock) {
        selectedAudioUri = null
        selectedAudioName = null
        _state.value = _state.value.copy(selectedAudioName = null)
    }

    fun begin(
        tabId: String,
        width: Int,
        height: Int,
        targetFps: Int,
        requestedName: String? = null
    ): Boolean = synchronized(lock) {
        if (_state.value.isExporting) {
            return false
        }

        val alignedW = (width.coerceIn(160, 1920) / 16 * 16).coerceAtLeast(160)
        val alignedH = (height.coerceIn(160, 1920) / 16 * 16).coerceAtLeast(160)
        val safeFps = targetFps.coerceIn(1, 120)
        val safeFileName = sanitizeFileName(requestedName)

        return try {
            encWidth = alignedW
            encHeight = alignedH
            fps = safeFps
            frameIntervalUs = 1_000_000L / safeFps.toLong()
            framesSubmitted = 0
            framesWritten = 0
            lastPtsUs = -1L
            activeFileName = safeFileName
            activeTabId = tabId
            muxerStarted = false
            trackIndex = -1
            audioTrackIndex = -1
            bufferInfo = MediaCodec.BufferInfo()
            dstRect = Rect(0, 0, alignedW, alignedH)

            // Open optional AAC extractor if user selected an audio track
            selectedAudioUri?.let { audioUri ->
                val ext = MediaExtractor()
                val ok = runCatching {
                    ext.setDataSource(context, audioUri, null)
                    var selectedIdx = -1
                    for (i in 0 until ext.trackCount) {
                        val mime = ext.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                        if (mime.startsWith("audio/mp4a")) {
                            selectedIdx = i
                            break
                        }
                    }
                    if (selectedIdx >= 0) {
                        ext.selectTrack(selectedIdx)
                        true
                    } else false
                }.getOrDefault(false)
                if (ok) {
                    audioExtractor = ext
                } else {
                    runCatching { ext.release() }
                    audioExtractor = null
                }
            }

            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, alignedW, alignedH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, computeBitrate(alignedW, alignedH, safeFps))
                setInteger(MediaFormat.KEY_FRAME_RATE, safeFps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = createInputSurface()
                start()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, safeFileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Perisai")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                mediaStoreUri = context.contentResolver.insert(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    values
                ) ?: run {
                    cleanupLocked(deleteOutput = true)
                    notifyResult(FrameExportResult.Failure(tabId, "Tidak dapat membuat file video di Galeri."))
                    return false
                }
                pfd = context.contentResolver.openFileDescriptor(mediaStoreUri!!, "rw") ?: run {
                    cleanupLocked(deleteOutput = true)
                    notifyResult(FrameExportResult.Failure(tabId, "Tidak dapat membuka file video untuk ekspor."))
                    return false
                }
                muxer = MediaMuxer(pfd!!.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                savedInGallery = true
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                    ?: File(context.filesDir, "recordings")
                dir.mkdirs()
                fallbackFile = File(dir, safeFileName)
                muxer = MediaMuxer(fallbackFile!!.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                savedInGallery = false
            }

            _state.value = FrameExportState(
                isExporting = true,
                framesAdded = 0,
                fileName = safeFileName,
                tabId = tabId,
                selectedAudioName = selectedAudioName
            )
            true
        } catch (t: Throwable) {
            cleanupLocked(deleteOutput = true)
            notifyResult(FrameExportResult.Failure(tabId, "Gagal memulai ekspor MP4: ${t.localizedMessage ?: "kesalahan sistem"}"))
            false
        }
    }

    fun addFrame(dataUrlOrBase64: String?): Boolean = synchronized(lock) {
        if (!_state.value.isExporting || dataUrlOrBase64.isNullOrBlank()) return false
        if (dataUrlOrBase64.length > MAX_FRAME_BASE64_LENGTH) return false

        val payload = dataUrlOrBase64.substringAfter("base64,", dataUrlOrBase64)
        val bitmap = runCatching {
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull() ?: return false

        return try {
            val surface = inputSurface
            if (surface == null || !surface.isValid) return false
            val canvas: Canvas = surface.lockCanvas(null)
            try {
                canvas.drawColor(Color.BLACK)
                canvas.drawBitmap(bitmap, null, dstRect, null)
            } finally {
                surface.unlockCanvasAndPost(canvas)
            }
            framesSubmitted++
            drainEncoderLocked(endOfStream = false)
            _state.value = _state.value.copy(framesAdded = framesSubmitted)
            true
        } catch (_: Throwable) {
            false
        } finally {
            bitmap.recycle()
        }
    }

    fun finish(): Boolean = synchronized(lock) {
        if (!_state.value.isExporting) return false
        val currentTabId = activeTabId
        val name = activeFileName
        val uri = mediaStoreUri
        val file = fallbackFile
        val inGallery = savedInGallery

        return try {
            drainEncoderLocked(endOfStream = true)
            val totalWritten = framesWritten
            if (!muxerStarted || totalWritten == 0) {
                cleanupLocked(deleteOutput = true)
                notifyResult(FrameExportResult.Failure(currentTabId, "Tidak ada frame yang berhasil diekspor."))
                false
            } else {
                val videoDurationUs = totalWritten.toLong() * frameIntervalUs
                val hasAudio = muxAudioTrimmedLocked(videoDurationUs)
                runCatching { muxer?.stop() }
                muxerStarted = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri != null) {
                    val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    runCatching { context.contentResolver.update(uri, done, null, null) }
                }
                val resultUri = uri ?: file?.let { Uri.fromFile(it) }
                val durationSec = maxOf(1, (totalWritten / fps.coerceAtLeast(1)))
                cleanupLocked(deleteOutput = false)
                notifyResult(
                    FrameExportResult.Success(
                        tabId = currentTabId,
                        uri = resultUri,
                        fileName = name,
                        framesWritten = totalWritten,
                        durationSeconds = durationSec,
                        savedInGallery = inGallery,
                        hasAudio = hasAudio
                    )
                )
                true
            }
        } catch (t: Throwable) {
            cleanupLocked(deleteOutput = true)
            notifyResult(FrameExportResult.Failure(currentTabId, "Gagal menyelesaikan ekspor MP4: ${t.localizedMessage ?: "kesalahan sistem"}"))
            false
        }
    }

    private fun muxAudioTrimmedLocked(maxDurationUs: Long): Boolean {
        val ext = audioExtractor ?: return false
        val m = muxer ?: return false
        if (audioTrackIndex < 0 || !muxerStarted) return false
        return try {
            val buf = ByteBuffer.allocateDirect(256 * 1024)
            val info = MediaCodec.BufferInfo()
            var wroteAny = false
            var lastPts = -1L
            ext.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            while (true) {
                val sampleSize = ext.readSampleData(buf, 0)
                if (sampleSize < 0) break
                val sampleTimeUs = ext.sampleTime
                if (sampleTimeUs > maxDurationUs) break
                val safePts = maxOf(lastPts + 1L, sampleTimeUs.coerceAtLeast(0L))
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = safePts
                info.flags = ext.sampleFlags
                m.writeSampleData(audioTrackIndex, buf, info)
                lastPts = safePts
                wroteAny = true
                ext.advance()
            }
            wroteAny
        } catch (_: Throwable) {
            false
        }
    }

    fun cancel(tabIdOnly: String? = null): Unit = synchronized(lock) {
        if (!_state.value.isExporting) return
        if (tabIdOnly != null && activeTabId != tabIdOnly) return
        val currentTabId = activeTabId
        val name = activeFileName
        cleanupLocked(deleteOutput = true)
        notifyResult(FrameExportResult.Cancelled(currentTabId, name))
    }

    fun release() = synchronized(lock) {
        if (_state.value.isExporting) {
            cleanupLocked(deleteOutput = true)
        }
    }

    private fun drainEncoderLocked(endOfStream: Boolean) {
        val c = codec ?: return
        val m = muxer ?: return
        if (endOfStream) {
            runCatching { c.signalEndOfInputStream() }
        }
        var retries = 0
        while (true) {
            val outIndex = runCatching {
                c.dequeueOutputBuffer(bufferInfo, if (endOfStream) 15_000L else 0L)
            }.getOrDefault(MediaCodec.INFO_TRY_AGAIN_LATER)

            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                    retries++
                    if (retries > 25) break
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!muxerStarted) {
                        trackIndex = m.addTrack(c.outputFormat)
                        audioExtractor?.let { ext ->
                            runCatching {
                                val fmt = ext.getTrackFormat(0)
                                // Find currently selected AAC track format cleanly
                                var targetFmt: MediaFormat = fmt
                                for (i in 0 until ext.trackCount) {
                                    val candidate = ext.getTrackFormat(i)
                                    if (candidate.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/mp4a")) {
                                        targetFmt = candidate
                                        break
                                    }
                                }
                                audioTrackIndex = m.addTrack(targetFmt)
                            }.onFailure {
                                audioTrackIndex = -1
                            }
                        }
                        m.start()
                        muxerStarted = true
                    }
                }
                outIndex >= 0 -> {
                    val buf = c.getOutputBuffer(outIndex)
                    if (buf != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                        buf.position(bufferInfo.offset)
                        buf.limit(bufferInfo.offset + bufferInfo.size)
                        val pts = maxOf(lastPtsUs + 1L, framesWritten.toLong() * frameIntervalUs)
                        bufferInfo.presentationTimeUs = pts
                        lastPtsUs = pts
                        runCatching {
                            m.writeSampleData(trackIndex, buf, bufferInfo)
                            framesWritten++
                        }
                    }
                    runCatching { c.releaseOutputBuffer(outIndex, false) }
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
                else -> break
            }
        }
    }

    private fun cleanupLocked(deleteOutput: Boolean) {
        if (muxerStarted) {
            runCatching { muxer?.stop() }
            muxerStarted = false
        }
        runCatching { muxer?.release() }
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { inputSurface?.release() }
        runCatching { pfd?.close() }
        runCatching { audioExtractor?.release() }
        if (deleteOutput) {
            mediaStoreUri?.let { uri -> runCatching { context.contentResolver.delete(uri, null, null) } }
            fallbackFile?.takeIf { it.exists() }?.let { file -> runCatching { file.delete() } }
        }
        codec = null
        muxer = null
        inputSurface = null
        pfd = null
        audioExtractor = null
        mediaStoreUri = null
        fallbackFile = null
        trackIndex = -1
        audioTrackIndex = -1
        activeTabId = null
        _state.value = FrameExportState(selectedAudioName = selectedAudioName)
    }

    private fun notifyResult(result: FrameExportResult) {
        mainHandler.post { onResult(result) }
    }

    private fun sanitizeFileName(raw: String?): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        if (raw.isNullOrBlank()) return "Perisai_Export_$stamp.mp4"
        val cleaned = raw
            .replace(Regex("[/\\\\:*?\"<>|\\p{Cntrl}]"), "_")
            .replace("..", "_")
            .trim()
            .trimStart('.')
            .take(80)
        if (cleaned.isBlank()) return "Perisai_Export_$stamp.mp4"
        return if (cleaned.lowercase(Locale.ROOT).endsWith(".mp4")) cleaned else "$cleaned.mp4"
    }

    private fun computeBitrate(width: Int, height: Int, fps: Int): Int {
        val base = width.toLong() * height.toLong() * 5L * (fps.toLong() / 30L).coerceAtLeast(1L)
        return base.coerceIn(2_000_000L, 14_000_000L).toInt()
    }

    companion object {
        private const val MAX_FRAME_BASE64_LENGTH = 16 * 1024 * 1024
    }
}

/**
 * JavaScript interface exposed as `window.PerisaiVideo` inside WebView.
 * Strictly allows calls ONLY when the current tab URL is a local project/dev server origin.
 */
class PerisaiVideoJsBridge(
    private val tabId: String,
    private val exporter: FrameByFrameVideoExporter,
    private val isLocalOriginAllowed: () -> Boolean
) {
    @JavascriptInterface
    fun isAvailable(): Boolean = isLocalOriginAllowed()

    @JavascriptInterface
    fun begin(width: Int, height: Int, fps: Int): Boolean {
        if (!isLocalOriginAllowed()) return false
        return exporter.begin(tabId = tabId, width = width, height = height, targetFps = fps)
    }

    @JavascriptInterface
    fun begin(width: Int, height: Int, fps: Int, fileName: String?): Boolean {
        if (!isLocalOriginAllowed()) return false
        return exporter.begin(tabId = tabId, width = width, height = height, targetFps = fps, requestedName = fileName)
    }

    @JavascriptInterface
    fun addFrame(dataUrlOrBase64: String?): Boolean {
        if (!isLocalOriginAllowed()) return false
        return exporter.addFrame(dataUrlOrBase64)
    }

    @JavascriptInterface
    fun finish(): Boolean {
        if (!isLocalOriginAllowed()) return false
        return exporter.finish()
    }

    @JavascriptInterface
    fun cancel() {
        if (!isLocalOriginAllowed()) return
        exporter.cancel(tabIdOnly = tabId)
    }

    @JavascriptInterface
    fun getFrameCount(): Int {
        if (!isLocalOriginAllowed()) return 0
        val st = exporter.state.value
        return if (st.isExporting && st.tabId == tabId) st.framesAdded else 0
    }
}
