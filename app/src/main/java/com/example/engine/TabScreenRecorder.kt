package com.example.engine

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.Surface
import android.view.Window
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class TabRecordConfig(
    val shortCap: Float = 720f,
    val longCap: Float = 1280f,
    val fps: Int = 30,
    val recordMicAudio: Boolean = false
)

data class TabRecordingState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedSeconds: Int = 0,
    val recordingTabId: String? = null,
    val hasMicAudio: Boolean = false
)

sealed interface TabRecordingResult {
    data class Success(
        val uri: Uri?,
        val fileName: String,
        val durationSeconds: Int,
        val savedInGallery: Boolean,
        val hasAudio: Boolean = false
    ) : TabRecordingResult

    data class Failure(val message: String) : TabRecordingResult
}

/**
 * Records only the active WebView tab area (excluding status bar and app toolbars)
 * to a local MP4 file using MediaCodec + MediaMuxer with configurable resolution,
 * FPS, and optional microphone AAC audio track.
 */
class TabScreenRecorder(private val context: Context) {

    private val _state = MutableStateFlow(TabRecordingState())
    val state: StateFlow<TabRecordingState> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val isActive = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)

    @Volatile
    private var workerThread: Thread? = null

    @Volatile
    private var onFinishedCallback: ((TabRecordingResult) -> Unit)? = null

    fun start(
        tabId: String,
        window: Window,
        webView: WebView,
        config: TabRecordConfig = TabRecordConfig(),
        onFinished: (TabRecordingResult) -> Unit
    ): Boolean {
        if (!isActive.compareAndSet(false, true)) return false
        isPaused.set(false)
        onFinishedCallback = onFinished

        val srcWidth = webView.width
        val srcHeight = webView.height
        if (srcWidth < 32 || srcHeight < 32) {
            isActive.set(false)
            onFinished(TabRecordingResult.Failure("Tampilan halaman belum siap direkam."))
            return false
        }

        val safeConfig = config.copy(
            fps = config.fps.coerceIn(15, 60)
        )
        val (encWidth, encHeight) = computeEncoderSize(srcWidth, srcHeight, safeConfig.shortCap, safeConfig.longCap)
        val fileName = buildFileName()
        val windowRef = WeakReference(window)
        val webViewRef = WeakReference(webView)

        _state.value = TabRecordingState(
            isRecording = true,
            isPaused = false,
            elapsedSeconds = 0,
            recordingTabId = tabId,
            hasMicAudio = safeConfig.recordMicAudio
        )

        workerThread = Thread({
            val result = runRecordingLoop(
                windowRef = windowRef,
                webViewRef = webViewRef,
                encWidth = encWidth,
                encHeight = encHeight,
                config = safeConfig,
                fileName = fileName
            )
            isActive.set(false)
            isPaused.set(false)
            _state.value = TabRecordingState()
            val cb = onFinishedCallback
            onFinishedCallback = null
            mainHandler.post { cb?.invoke(result) }
        }, "PerisaiTabRecorder").apply { start() }

        return true
    }

    fun togglePause() {
        if (!isActive.get()) return
        val nextPaused = !isPaused.get()
        isPaused.set(nextPaused)
        _state.value = _state.value.copy(isPaused = nextPaused)
    }

    fun stop() {
        if (!isActive.get()) return
        isActive.set(false)
        isPaused.set(false)
    }

    fun release() {
        stop()
        onFinishedCallback = null
    }

    @SuppressLint("MissingPermission")
    private fun initAudioCapture(): Triple<AudioRecord, MediaCodec, Int>? {
        val sampleRate = AUDIO_SAMPLE_RATE
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
        if (minBuf <= 0) return null
        val bufferSize = maxOf(minBuf * 2, 4096)

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                encoding,
                bufferSize
            )
        }.getOrNull() ?: return null

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            return null
        }

        val audioCodec = runCatching {
            val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BIT_RATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, bufferSize)
            }
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
        }.getOrNull()

        if (audioCodec == null) {
            runCatching { record.release() }
            return null
        }

        return Triple(record, audioCodec, bufferSize)
    }

    private fun runRecordingLoop(
        windowRef: WeakReference<Window>,
        webViewRef: WeakReference<WebView>,
        encWidth: Int,
        encHeight: Int,
        config: TabRecordConfig,
        fileName: String
    ): TabRecordingResult {
        var videoCodec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: Surface? = null
        var pfd: ParcelFileDescriptor? = null
        var mediaStoreUri: Uri? = null
        var fallbackFile: File? = null
        var savedInGallery = false

        val muxerLock = Any()
        var muxerStarted = false
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var pendingVideoFormat: MediaFormat? = null
        var pendingAudioFormat: MediaFormat? = null
        var audioActive = false
        var audioFailedEarly = false
        var framesWritten = 0
        var activeMs = 0L
        var lastReportedSec = 0
        var lastVideoPtsUs = -1L

        val pixelCopyThread = HandlerThread("PerisaiPixelCopy").apply { start() }
        val pixelCopyHandler = Handler(pixelCopyThread.looper)
        val rawBitmap = Bitmap.createBitmap(encWidth, encHeight, Bitmap.Config.ARGB_8888)
        val videoBufferInfo = MediaCodec.BufferInfo()

        val fps = config.fps
        val frameIntervalMs = (1000L / fps).coerceAtLeast(16L)
        val frameIntervalUs = 1_000_000L / fps

        var audioRecord: AudioRecord? = null
        var audioCodec: MediaCodec? = null
        var audioBufferSize = 0
        var audioThread: Thread? = null

        fun tryStartMuxerLocked() {
            val m = muxer ?: return
            if (muxerStarted) return
            val vFmt = pendingVideoFormat ?: return
            val expectAudio = audioActive && !audioFailedEarly
            if (expectAudio && pendingAudioFormat == null) return

            videoTrackIndex = m.addTrack(vFmt)
            if (expectAudio && pendingAudioFormat != null) {
                audioTrackIndex = m.addTrack(pendingAudioFormat!!)
            }
            m.start()
            muxerStarted = true
        }

        fun drainVideoEncoder(endOfStream: Boolean) {
            val c = videoCodec ?: return
            val m = muxer ?: return
            if (endOfStream) {
                runCatching { c.signalEndOfInputStream() }
            }
            var timeoutRetries = 0
            while (true) {
                val outIndex = runCatching {
                    c.dequeueOutputBuffer(videoBufferInfo, if (endOfStream) 15_000L else 0L)
                }.getOrDefault(MediaCodec.INFO_TRY_AGAIN_LATER)

                when {
                    outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                        timeoutRetries++
                        if (timeoutRetries > 25) break
                    }
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        synchronized(muxerLock) {
                            if (pendingVideoFormat == null) {
                                pendingVideoFormat = c.outputFormat
                                tryStartMuxerLocked()
                            }
                        }
                    }
                    outIndex >= 0 -> {
                        val outputBuffer = c.getOutputBuffer(outIndex)
                        if (outputBuffer != null &&
                            (videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                            videoBufferInfo.size > 0
                        ) {
                            synchronized(muxerLock) {
                                if (muxerStarted && videoTrackIndex >= 0) {
                                    outputBuffer.position(videoBufferInfo.offset)
                                    outputBuffer.limit(videoBufferInfo.offset + videoBufferInfo.size)
                                    val safePts = maxOf(
                                        lastVideoPtsUs + frameIntervalUs / 2L,
                                        framesWritten * frameIntervalUs
                                    )
                                    videoBufferInfo.presentationTimeUs = safePts
                                    lastVideoPtsUs = safePts
                                    runCatching {
                                        m.writeSampleData(videoTrackIndex, outputBuffer, videoBufferInfo)
                                        framesWritten++
                                    }
                                }
                            }
                        }
                        runCatching { c.releaseOutputBuffer(outIndex, false) }
                        if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                    else -> break
                }
            }
        }

        fun runAudioLoop() {
            val rec = audioRecord ?: return
            val ac = audioCodec ?: return
            val m = muxer ?: return
            val pcmBuf = ByteArray(audioBufferSize)
            val audioBufInfo = MediaCodec.BufferInfo()
            var samplesEncoded = 0L
            var lastAudioPtsUs = -1L

            fun drainAudio(eos: Boolean) {
                var retries = 0
                while (true) {
                    val outIndex = runCatching {
                        ac.dequeueOutputBuffer(audioBufInfo, if (eos) 10_000L else 0L)
                    }.getOrDefault(MediaCodec.INFO_TRY_AGAIN_LATER)
                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!eos) break
                            retries++
                            if (retries > 20) break
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            synchronized(muxerLock) {
                                if (pendingAudioFormat == null) {
                                    pendingAudioFormat = ac.outputFormat
                                    tryStartMuxerLocked()
                                }
                            }
                        }
                        outIndex >= 0 -> {
                            val outBuf = ac.getOutputBuffer(outIndex)
                            if (outBuf != null &&
                                (audioBufInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                                audioBufInfo.size > 0
                            ) {
                                synchronized(muxerLock) {
                                    if (muxerStarted && audioTrackIndex >= 0) {
                                        outBuf.position(audioBufInfo.offset)
                                        outBuf.limit(audioBufInfo.offset + audioBufInfo.size)
                                        val safePts = maxOf(lastAudioPtsUs + 1L, audioBufInfo.presentationTimeUs)
                                        audioBufInfo.presentationTimeUs = safePts
                                        lastAudioPtsUs = safePts
                                        runCatching {
                                            m.writeSampleData(audioTrackIndex, outBuf, audioBufInfo)
                                        }
                                    }
                                }
                            }
                            runCatching { ac.releaseOutputBuffer(outIndex, false) }
                            if ((audioBufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                        else -> break
                    }
                }
            }

            try {
                rec.startRecording()
                while (isActive.get()) {
                    if (isPaused.get()) {
                        drainAudio(eos = false)
                        Thread.sleep(30L)
                        continue
                    }
                    val read = rec.read(pcmBuf, 0, pcmBuf.size)
                    if (read > 0) {
                        val inIndex = runCatching { ac.dequeueInputBuffer(10_000L) }.getOrDefault(-1)
                        if (inIndex >= 0) {
                            val inBuf = ac.getInputBuffer(inIndex)
                            if (inBuf != null) {
                                inBuf.clear()
                                val toPut = minOf(read, inBuf.remaining())
                                inBuf.put(pcmBuf, 0, toPut)
                                val ptsUs = samplesEncoded * 1_000_000L / AUDIO_SAMPLE_RATE
                                samplesEncoded += (toPut / 2L) // 16-bit mono = 2 bytes/sample
                                runCatching { ac.queueInputBuffer(inIndex, 0, toPut, ptsUs, 0) }
                            }
                        }
                        drainAudio(eos = false)
                    } else if (read < 0) {
                        break
                    }
                }
                val inIndex = runCatching { ac.dequeueInputBuffer(10_000L) }.getOrDefault(-1)
                if (inIndex >= 0) {
                    val ptsUs = samplesEncoded * 1_000_000L / AUDIO_SAMPLE_RATE
                    runCatching {
                        ac.queueInputBuffer(inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    }
                }
                drainAudio(eos = true)
            } catch (_: Throwable) {
                synchronized(muxerLock) {
                    if (!muxerStarted) {
                        audioFailedEarly = true
                        tryStartMuxerLocked()
                    }
                }
            } finally {
                runCatching { rec.stop() }
                runCatching { rec.release() }
                runCatching { ac.stop() }
                runCatching { ac.release() }
            }
        }

        return try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, encWidth, encHeight).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, computeBitrate(encWidth, encHeight, fps))
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }

            videoCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = createInputSurface()
                start()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Perisai")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                mediaStoreUri = context.contentResolver.insert(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    values
                ) ?: return TabRecordingResult.Failure("Tidak dapat membuat file video di Galeri.")
                pfd = context.contentResolver.openFileDescriptor(mediaStoreUri, "rw")
                    ?: return TabRecordingResult.Failure("Tidak dapat membuka file video untuk merekam.")
                muxer = MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                savedInGallery = true
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                    ?: File(context.filesDir, "recordings")
                dir.mkdirs()
                fallbackFile = File(dir, fileName)
                muxer = MediaMuxer(fallbackFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                savedInGallery = false
            }

            if (config.recordMicAudio) {
                val audioSetup = initAudioCapture()
                if (audioSetup != null) {
                    audioRecord = audioSetup.first
                    audioCodec = audioSetup.second
                    audioBufferSize = audioSetup.third
                    audioActive = true
                    audioThread = Thread({ runAudioLoop() }, "PerisaiTabAudio").apply { start() }
                } else {
                    _state.value = _state.value.copy(hasMicAudio = false)
                }
            }

            while (isActive.get()) {
                val loopStart = System.currentTimeMillis()
                if (isPaused.get()) {
                    drainVideoEncoder(endOfStream = false)
                    Thread.sleep(60L)
                    continue
                }

                val win = windowRef.get()
                val wv = webViewRef.get()
                if (win == null || wv == null) {
                    break
                }

                val captured = captureTabBitmap(win, wv, rawBitmap, pixelCopyHandler)
                if (captured) {
                    val surface = inputSurface
                    if (surface != null && surface.isValid) {
                        val canvas: Canvas? = runCatching { surface.lockCanvas(null) }.getOrNull()
                        if (canvas != null) {
                            try {
                                canvas.drawColor(Color.BLACK)
                                canvas.drawBitmap(rawBitmap, 0f, 0f, null)
                            } finally {
                                runCatching { surface.unlockCanvasAndPost(canvas) }
                            }
                        }
                    }
                    drainVideoEncoder(endOfStream = false)
                }

                activeMs += frameIntervalMs
                val sec = (activeMs / 1000L).toInt()
                if (sec != lastReportedSec) {
                    lastReportedSec = sec
                    _state.value = _state.value.copy(elapsedSeconds = sec)
                }

                val spent = System.currentTimeMillis() - loopStart
                val remaining = frameIntervalMs - spent
                if (remaining > 2L) {
                    Thread.sleep(remaining)
                }
            }

            // Wait briefly for audio encoder thread to drain EOS before stopping muxer
            audioThread?.let { t ->
                runCatching { t.join(2_500L) }
            }
            synchronized(muxerLock) {
                if (!muxerStarted && pendingVideoFormat != null) {
                    audioFailedEarly = true
                    tryStartMuxerLocked()
                }
            }
            drainVideoEncoder(endOfStream = true)

            if (!muxerStarted || framesWritten == 0) {
                deleteIncompleteOutput(mediaStoreUri, fallbackFile)
                TabRecordingResult.Failure("Tidak ada tampilan halaman yang berhasil direkam.")
            } else {
                val hadAudio = audioTrackIndex >= 0
                synchronized(muxerLock) {
                    runCatching { muxer?.stop() }
                    muxerStarted = false
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && mediaStoreUri != null) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    runCatching { context.contentResolver.update(mediaStoreUri, doneValues, null, null) }
                }
                val resultUri = mediaStoreUri ?: fallbackFile?.let { Uri.fromFile(it) }
                TabRecordingResult.Success(
                    uri = resultUri,
                    fileName = fileName,
                    durationSeconds = maxOf(1, (activeMs / 1000L).toInt()),
                    savedInGallery = savedInGallery,
                    hasAudio = hadAudio
                )
            }
        } catch (t: Throwable) {
            deleteIncompleteOutput(mediaStoreUri, fallbackFile)
            TabRecordingResult.Failure("Gagal merekam tab: ${t.localizedMessage ?: "kesalahan sistem"}")
        } finally {
            isActive.set(false)
            audioThread?.let { t -> runCatching { t.join(1_500L) } }
            synchronized(muxerLock) {
                if (muxerStarted) {
                    runCatching { muxer?.stop() }
                    muxerStarted = false
                }
            }
            runCatching { muxer?.release() }
            runCatching { videoCodec?.stop() }
            runCatching { videoCodec?.release() }
            runCatching { inputSurface?.release() }
            runCatching { pfd?.close() }
            runCatching { rawBitmap.recycle() }
            runCatching { pixelCopyThread.quitSafely() }
        }
    }

    private fun captureTabBitmap(
        window: Window,
        webView: WebView,
        destination: Bitmap,
        pixelCopyHandler: Handler
    ): Boolean {
        val rectResult = Rect()
        val ready = CountDownLatch(1)
        val hasBounds = AtomicBoolean(false)

        mainHandler.post {
            runCatching {
                val loc = IntArray(2)
                webView.getLocationInWindow(loc)
                val decor = window.decorView
                val left = loc[0].coerceIn(0, decor.width)
                val top = loc[1].coerceIn(0, decor.height)
                val right = (loc[0] + webView.width).coerceIn(left, decor.width)
                val bottom = (loc[1] + webView.height).coerceIn(top, decor.height)
                if (right - left >= 16 && bottom - top >= 16) {
                    rectResult.set(left, top, right, bottom)
                    hasBounds.set(true)
                }
            }
            ready.countDown()
        }

        if (!ready.await(150L, TimeUnit.MILLISECONDS) || !hasBounds.get()) {
            return false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val copyLatch = CountDownLatch(1)
            val copyStatus = AtomicInteger(PixelCopy.ERROR_UNKNOWN)
            val requested = runCatching {
                PixelCopy.request(window, rectResult, destination, { result ->
                    copyStatus.set(result)
                    copyLatch.countDown()
                }, pixelCopyHandler)
                true
            }.getOrDefault(false)

            if (requested && copyLatch.await(180L, TimeUnit.MILLISECONDS) && copyStatus.get() == PixelCopy.SUCCESS) {
                return true
            }
        }

        val drawLatch = CountDownLatch(1)
        val drawn = AtomicBoolean(false)
        mainHandler.post {
            runCatching {
                val w = webView.width
                val h = webView.height
                if (w > 0 && h > 0) {
                    val canvas = Canvas(destination)
                    canvas.drawColor(Color.WHITE)
                    val sx = destination.width.toFloat() / w.toFloat()
                    val sy = destination.height.toFloat() / h.toFloat()
                    canvas.save()
                    canvas.scale(sx, sy)
                    canvas.translate(-webView.scrollX.toFloat(), -webView.scrollY.toFloat())
                    webView.draw(canvas)
                    canvas.restore()
                    drawn.set(true)
                }
            }
            drawLatch.countDown()
        }
        return drawLatch.await(180L, TimeUnit.MILLISECONDS) && drawn.get()
    }

    private fun deleteIncompleteOutput(mediaStoreUri: Uri?, fallbackFile: File?) {
        if (mediaStoreUri != null) {
            runCatching { context.contentResolver.delete(mediaStoreUri, null, null) }
        }
        if (fallbackFile != null && fallbackFile.exists()) {
            runCatching { fallbackFile.delete() }
        }
    }

    private fun computeEncoderSize(
        srcWidth: Int,
        srcHeight: Int,
        shortCap: Float,
        longCap: Float
    ): Pair<Int, Int> {
        val shortSide = minOf(srcWidth, srcHeight).toFloat()
        val longSide = maxOf(srcWidth, srcHeight).toFloat()
        val scale = minOf(1f, shortCap / shortSide, longCap / longSide)
        val rawW = (srcWidth * scale).toInt()
        val rawH = (srcHeight * scale).toInt()
        val alignedW = (rawW / 16 * 16).coerceAtLeast(160)
        val alignedH = (rawH / 16 * 16).coerceAtLeast(160)
        return alignedW to alignedH
    }

    private fun computeBitrate(width: Int, height: Int, fps: Int): Int {
        val pixels = width.toLong() * height.toLong()
        val fpsScale = (fps.toFloat() / 30f).coerceIn(0.75f, 1.8f)
        return (pixels * 4.5f * fpsScale).toLong().coerceIn(1_500_000L, 12_000_000L).toInt()
    }

    private fun buildFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "Perisai_$stamp.mp4"
    }

    companion object {
        private const val AUDIO_SAMPLE_RATE = 44100
        private const val AUDIO_BIT_RATE = 96_000
    }
}
