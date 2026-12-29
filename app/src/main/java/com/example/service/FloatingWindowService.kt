package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.engine.UrlSafety
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Optional system-level floating browser overlay using SYSTEM_ALERT_WINDOW so Perisai can stay
 * visible on top of other apps with drag-to-move, corner resize, and minimize-to-bubble controls.
 */
class FloatingWindowService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: FrameLayout? = null
    private var bubbleView: View? = null
    private var webView: WebView? = null
    private var headerTitle: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var currentUrl: String = DEFAULT_URL
    private var isIncognito: Boolean = false
    private var isMinimized: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                teardownOverlays()
                _isRunning.value = false
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_OPEN -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val incomingUrl = intent.getStringExtra(EXTRA_URL)
                    ?.takeIf { UrlSafety.isSafeWebUrl(it) }
                    ?: DEFAULT_URL
                isIncognito = intent.getBooleanExtra(EXTRA_INCOGNITO, false)
                currentUrl = incomingUrl
                promoteToForeground()
                if (rootView == null) {
                    createFloatingWindow(incomingUrl)
                } else {
                    setMinimized(false)
                    webView?.loadUrl(incomingUrl)
                    headerTitle?.text = UrlSafety.displayUrl(incomingUrl)
                }
                return START_NOT_STICKY
            }
            else -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }
    }

    override fun onDestroy() {
        teardownOverlays()
        _isRunning.value = false
        super.onDestroy()
    }

    private fun promoteToForeground() {
        _isRunning.value = true
        val notification = buildNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }.onFailure {
            _isRunning.value = false
            stopSelf()
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun createFloatingWindow(url: String) {
        val wm = windowManager ?: return
        val dm = resources.displayMetrics
        val density = dm.density
        val initialW = (dm.widthPixels * 0.78f).roundToInt().coerceIn(dp(220), dp(420))
        val initialH = (dm.heightPixels * 0.48f).roundToInt().coerceIn(dp(240), dp(580))

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            initialW,
            initialH,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                (if (isIncognito) WindowManager.LayoutParams.FLAG_SECURE else 0),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((dm.widthPixels - initialW) / 2).coerceAtLeast(0)
            y = dp(72)
        }
        layoutParams = lp

        val bgStrokeColor = if (isIncognito) Color.parseColor("#8B7CF6") else Color.parseColor("#3B82F6")
        val headerBgColor = if (isIncognito) Color.parseColor("#1D1B2B") else Color.parseColor("#18202C")

        val cardBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = density * 12f
            setColor(Color.parseColor("#111318"))
            setStroke(dp(1), bgStrokeColor)
        }

        val root = FrameLayout(this).apply {
            background = cardBg
            clipToOutline = true
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Draggable header bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(headerBgColor)
            setPadding(dp(10), dp(4), dp(4), dp(4))
        }

        val titleTv = TextView(this).apply {
            text = if (isIncognito) "Incognito • ${UrlSafety.extractHost(url)}" else UrlSafety.displayUrl(url)
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        headerTitle = titleTv

        val backBtn = makeHeaderButton("‹") { webView?.takeIf { it.canGoBack() }?.goBack() }
        val reloadBtn = makeHeaderButton("↻") { webView?.reload() }
        val minBtn = makeHeaderButton("—") { setMinimized(true) }
        val openAppBtn = makeHeaderButton("↗") {
            val activeUrl = webView?.url?.takeIf { UrlSafety.isSafeWebUrl(it) } ?: currentUrl
            val openIntent = Intent(Intent.ACTION_VIEW, Uri.parse(activeUrl), this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            runCatching { startActivity(openIntent) }
            stopSelf()
        }
        val closeBtn = makeHeaderButton("×", Color.parseColor("#F87171")) {
            stopSelf()
        }

        header.addView(titleTv)
        header.addView(backBtn)
        header.addView(reloadBtn)
        header.addView(minBtn)
        header.addView(openAppBtn)
        header.addView(closeBtn)

        // Drag window by header bar
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        header.setOnTouchListener { _, event ->
            val params = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = (startX + (event.rawX - touchX)).roundToInt()
                        .coerceIn(0, (dm.widthPixels - params.width / 3).coerceAtLeast(0))
                    params.y = (startY + (event.rawY - touchY)).roundToInt()
                        .coerceIn(0, (dm.heightPixels - dp(48)).coerceAtLeast(0))
                    runCatching { wm.updateViewLayout(root, params) }
                    true
                }
                else -> false
            }
        }

        // Embedded lightweight hardened WebView
        val wv = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#111318"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = !isIncognito
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            if (isIncognito) {
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val target = request?.url?.toString() ?: return true
                    return !UrlSafety.isSafeWebUrl(target)
                }

                override fun onPageFinished(view: WebView?, pageUrl: String?) {
                    if (!pageUrl.isNullOrBlank()) {
                        currentUrl = pageUrl
                        headerTitle?.text = if (isIncognito) {
                            "Incognito • ${UrlSafety.extractHost(pageUrl)}"
                        } else {
                            UrlSafety.displayUrl(pageUrl)
                        }
                    }
                }
            }
            loadUrl(url)
        }
        webView = wv

        column.addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)))
        column.addView(wv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // Corner resize grip handle (bottom-right)
        val resizeHandle = TextView(this).apply {
            text = "◢"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(density * 8f, density * 8f, 0f, 0f, density * 12f, density * 12f, 0f, 0f)
                setColor(Color.argb(190, 24, 32, 44))
            }
        }
        var rStartW = 0
        var rStartH = 0
        var rTouchX = 0f
        var rTouchY = 0f
        resizeHandle.setOnTouchListener { _, event ->
            val params = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    rStartW = params.width
                    rStartH = params.height
                    rTouchX = event.rawX
                    rTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.width = (rStartW + (event.rawX - rTouchX)).roundToInt()
                        .coerceIn(dp(200), (dm.widthPixels - dp(12)).coerceAtLeast(dp(200)))
                    params.height = (rStartH + (event.rawY - rTouchY)).roundToInt()
                        .coerceIn(dp(180), (dm.heightPixels - dp(40)).coerceAtLeast(dp(180)))
                    runCatching { wm.updateViewLayout(root, params) }
                    true
                }
                else -> false
            }
        }

        val handleLp = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.BOTTOM or Gravity.END)
        root.addView(resizeHandle, handleLp)

        rootView = root
        runCatching { wm.addView(root, lp) }.onFailure {
            stopSelf()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setMinimized(minimize: Boolean) {
        val wm = windowManager ?: return
        val dm = resources.displayMetrics
        if (minimize == isMinimized) return
        isMinimized = minimize

        if (minimize) {
            rootView?.visibility = View.GONE
            if (bubbleView == null) {
                val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }
                val bp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = dm.widthPixels - dp(100)
                    y = dp(180)
                }
                bubbleParams = bp

                val bubble = TextView(this).apply {
                    text = if (isIncognito) "Perisai • Inc" else "Perisai Mini"
                    setTextColor(Color.WHITE)
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dm.density * 24f
                        setColor(Color.parseColor(if (isIncognito) "#4C1D95" else "#1D4ED8"))
                        setStroke(dp(1), Color.WHITE)
                    }
                }
                var bStartX = 0
                var bStartY = 0
                var bTouchX = 0f
                var bTouchY = 0f
                var moved = false
                bubble.setOnTouchListener { _, event ->
                    val params = bubbleParams ?: return@setOnTouchListener false
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            bStartX = params.x
                            bStartY = params.y
                            bTouchX = event.rawX
                            bTouchY = event.rawY
                            moved = false
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.rawX - bTouchX
                            val dy = event.rawY - bTouchY
                            if (dx * dx + dy * dy > 36f) moved = true
                            params.x = (bStartX + dx).roundToInt().coerceIn(0, dm.widthPixels - dp(60))
                            params.y = (bStartY + dy).roundToInt().coerceIn(0, dm.heightPixels - dp(60))
                            runCatching { wm.updateViewLayout(bubble, params) }
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (!moved) setMinimized(false)
                            true
                        }
                        else -> false
                    }
                }
                bubbleView = bubble
                runCatching { wm.addView(bubble, bp) }
            } else {
                bubbleView?.visibility = View.VISIBLE
            }
        } else {
            bubbleView?.visibility = View.GONE
            rootView?.visibility = View.VISIBLE
        }
    }

    private fun makeHeaderButton(label: String, textColor: Int = Color.WHITE, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(textColor)
            textSize = 15f
            gravity = Gravity.CENTER
            minWidth = dp(32)
            minHeight = dp(36)
            setPadding(dp(4), 0, dp(4), 0)
            setOnClickListener { onClick() }
        }
    }

    private fun teardownOverlays() {
        val wm = windowManager
        bubbleView?.let { v -> runCatching { wm?.removeView(v) } }
        bubbleView = null
        rootView?.let { v -> runCatching { wm?.removeView(v) } }
        rootView = null
        webView?.let { wv ->
            runCatching {
                wv.stopLoading()
                if (isIncognito) {
                    wv.clearHistory()
                    wv.clearCache(false)
                }
                wv.destroy()
            }
        }
        webView = null
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.floating_window_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            REQ_STOP,
            Intent(this, FloatingWindowService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shortcut_new_tab)
            .setContentTitle(getString(R.string.floating_window_notif_title))
            .setContentText(if (isIncognito) "Mode Incognito mengambang aktif" else "Jendela browser mengambang aktif")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent)
            .addAction(0, "Tutup", stopIntent)
            .build()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val CHANNEL_ID = "perisai_floating_window"
        private const val NOTIFICATION_ID = 4422
        private const val DEFAULT_URL = "https://www.google.com"
        private const val REQ_OPEN = 201
        private const val REQ_STOP = 202

        const val ACTION_OPEN = "com.perisaibrowser.service.FLOATING_OPEN"
        const val ACTION_STOP = "com.perisaibrowser.service.FLOATING_STOP"
        const val EXTRA_URL = "extra_url"
        const val EXTRA_INCOGNITO = "extra_incognito"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context, url: String, isIncognito: Boolean) {
            val intent = Intent(context, FloatingWindowService::class.java).apply {
                action = ACTION_OPEN
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_INCOGNITO, isIncognito)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            if (!_isRunning.value) return
            val intent = Intent(context, FloatingWindowService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
