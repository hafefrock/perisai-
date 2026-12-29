package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.view.ActionMode
import android.view.HapticFeedbackConstants
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebViewDatabase
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs
import com.example.data.local.PrivacySettings
import com.example.data.local.UserAgentPreset
import com.example.data.local.UserScriptEntry
import com.example.engine.AdBlockEngine
import com.example.engine.BlockCategory
import com.example.engine.FrameByFrameVideoExporter
import com.example.engine.LocalProjectBundle
import com.example.engine.LocalProjectServer
import com.example.engine.PERISAI_NEWTAB_URL
import com.example.engine.PerisaiVideoJsBridge
import com.example.engine.UrlSafety
import com.example.engine.UserScriptEngine
import com.example.engine.WebScripts
import com.example.ui.BrowserTab
import com.example.ui.DownloadRequestPayload
import com.example.ui.LongPressContext
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

private val GPC_HEADERS: Map<String, String> = mapOf(
    "Sec-GPC" to "1",
    "DNT" to "1"
)

/**
 * Holds live WebView instances keyed by tab id so switching tabs preserves scroll position
 * and page state, while incognito tabs can be shredded cleanly on close or exit.
 */
class WebViewPool(
    private val context: Context,
    private val adBlockEngine: AdBlockEngine,
    private val getSettings: () -> PrivacySettings,
    private val onPageStarted: (tabId: String, url: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    private val onPageFinished: (tabId: String, url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    private val onProgress: (tabId: String, progress: Int) -> Unit,
    private val onTitle: (tabId: String, title: String) -> Unit,
    private val onResourceBlocked: (tabId: String, host: String, category: BlockCategory) -> Unit,
    private val onUnsafeSchemeBlocked: (scheme: String) -> Unit,
    private val onScrollDirection: (tabId: String, scrollingDown: Boolean, atTop: Boolean) -> Unit,
    private val onDownloadRequested: (DownloadRequestPayload) -> Unit,
    private val onReaderExtracted: (String?) -> Unit,
    private val onLongPress: (LongPressContext) -> Unit,
    private val onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
    private val onHideCustomView: () -> Unit,
    private val onShowFileChooser: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Boolean,
    private val onPullProgress: (Float) -> Unit,
    private val onPullRefresh: (tabId: String) -> Unit,
    private val onSearchSelectedText: (text: String, isIncognito: Boolean) -> Unit,
    private val onPermissionRequest: (request: PermissionRequest, isIncognito: Boolean) -> Unit,
    private val onGeolocationPrompt: (origin: String, callback: GeolocationPermissions.Callback, isIncognito: Boolean) -> Unit,
    private val onConsoleMessage: (tabId: String, level: String, message: String, source: String) -> Unit = { _, _, _, _ -> },
    private val onNetworkRequest: (tabId: String, url: String, status: String) -> Unit = { _, _, _ -> },
    private val frameExporter: FrameByFrameVideoExporter? = null
) {
    private val webViews = mutableMapOf<String, WebView>()
    private val defaultUserAgent: String by lazy { WebSettings.getDefaultUserAgent(context) }
    private val pageHosts = mutableMapOf<String, String>()
    private val pageUrls = ConcurrentHashMap<String, String>()
    private val pendingLocalHtml = mutableMapOf<String, Pair<String, String>>()
    private val localProjects = ConcurrentHashMap<String, LocalProjectBundle>()
    private val pendingLocalProjectUrl = ConcurrentHashMap<String, String>()
    private val userScriptsRef = AtomicReference<List<UserScriptEntry>>(emptyList())
    private val mainHandler = Handler(Looper.getMainLooper())
    private val revealRunnables = mutableMapOf<String, Runnable>()
    private val lastRequestedUrl = ConcurrentHashMap<String, String>()
    private val factoryInitiatedLoad = ConcurrentHashMap<String, Pair<String, Long>>()

    private fun isSameDocument(urlA: String?, urlB: String?): Boolean {
        if (urlA.isNullOrBlank() || urlB.isNullOrBlank()) return false
        return urlA.substringBefore('#') == urlB.substringBefore('#')
    }

    private fun revealWebView(tabId: String, wv: WebView?) {
        revealRunnables.remove(tabId)?.let { mainHandler.removeCallbacks(it) }
        if (wv != null && wv.visibility != View.VISIBLE) {
            wv.visibility = View.VISIBLE
        }
    }

    private fun hideUntilCommit(tabId: String, wv: WebView) {
        revealRunnables.remove(tabId)?.let { mainHandler.removeCallbacks(it) }
        wv.visibility = View.INVISIBLE
        val fallback = Runnable {
            revealRunnables.remove(tabId)
            if (wv.visibility != View.VISIBLE) {
                wv.visibility = View.VISIBLE
            }
        }
        revealRunnables[tabId] = fallback
        mainHandler.postDelayed(fallback, 1800L)
    }

    fun updateUserScripts(scripts: List<UserScriptEntry>) {
        userScriptsRef.set(scripts)
    }

    fun getWebView(tabId: String): WebView? = webViews[tabId]

    fun dispatchVideoExportEvent(tabId: String, ok: Boolean, fileName: String, frames: Int, error: String? = null) {
        val wv = webViews[tabId] ?: return
        val detail = JSONObject().apply {
            put("ok", ok)
            put("fileName", fileName)
            put("frames", frames)
            if (error != null) put("error", error)
        }.toString()
        val js = "window.dispatchEvent(new CustomEvent('perisai:video-done',{detail:$detail}));"
        wv.post { wv.evaluateJavascript(js, null) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreate(tab: BrowserTab): WebView {
        val existing = webViews[tab.id]
        val currentSettings = getSettings()
        if (existing != null) {
            applyDynamicSettings(existing, tab, currentSettings)
            return existing
        }

        val webView = PerisaiWebView(context) { selected ->
            onSearchSelectedText(selected, tab.isIncognito)
        }.apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            // Opaque theme-matched background prevents stale-frame ghosting during resize/animations
            setBackgroundColor(
                if (tab.isIncognito || currentSettings.forceDarkWeb) Color.rgb(20, 20, 20)
                else Color.WHITE
            )

            // Guard scroll direction callbacks against synthetic layout-resize/reflow feedback loops
            var lastHeight = 0
            var lastHeightChangeMs = 0L
            var userDragging = false
            var lastTouchEndMs = 0L
            var lastReportedPull = 0f

            addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
                val newH = bottom - top
                val oldH = oldBottom - oldTop
                if (oldH > 0 && newH != oldH && abs(newH - oldH) > 4) {
                    lastHeight = newH
                    lastHeightChangeMs = SystemClock.uptimeMillis()
                } else if (lastHeight == 0 && newH > 0) {
                    lastHeight = newH
                }
            }

            setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                val now = SystemClock.uptimeMillis()
                if (now - lastHeightChangeMs < 500L) return@setOnScrollChangeListener
                val dy = scrollY - oldScrollY
                if (scrollY <= 36) {
                    onScrollDirection(tab.id, false, true)
                } else if (userDragging || (now - lastTouchEndMs < 900L)) {
                    if (dy > 32 && scrollY > 140) {
                        onScrollDirection(tab.id, true, false)
                    } else if (dy < -32) {
                        onScrollDirection(tab.id, false, false)
                    }
                }
            }

            // Intentional pull-to-refresh only when truly at top and not dragging an inner container
            val density = context.resources.displayMetrics.density
            val startPullPx = 88f * density
            val minTriggerPx = 190f * density
            val cancelUpPx = -12f * density
            val cancelHorizontalMinPx = 16f * density
            var startY = 0f
            var startX = 0f
            var lastMoveY = 0f
            var lastMoveDeltaY = 0f
            var downTimeMs = 0L
            var lastPullRefreshMs = 0L
            var gestureToken = 0
            var innerScrollActive = false
            var pulling = false
            var pullRatio = 0f
            var thresholdHapticSent = false

            fun resetPullIndicator() {
                if (pullRatio > 0f || lastReportedPull > 0f) {
                    pullRatio = 0f
                    lastReportedPull = 0f
                    onPullProgress(0f)
                }
                thresholdHapticSent = false
            }

            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        userDragging = true
                        downTimeMs = SystemClock.uptimeMillis()
                        gestureToken++
                        innerScrollActive = false
                        thresholdHapticSent = false
                        lastMoveY = event.rawY
                        lastMoveDeltaY = 0f
                        if (v.scrollY == 0 && !v.canScrollVertically(-1) && event.pointerCount == 1) {
                            startY = event.rawY
                            startX = event.rawX
                            pulling = true
                            pullRatio = 0f
                            // Detect whether the touch starts inside a scrolled inner overflow container
                            val token = gestureToken
                            val cssX = (event.x / density).toInt()
                            val cssY = (event.y / density).toInt()
                            (v as? WebView)?.evaluateJavascript(
                                "(function(){var el=document.elementFromPoint($cssX,$cssY);while(el){if(el.scrollTop>1){var st=window.getComputedStyle(el);if(st&&(st.overflowY==='auto'||st.overflowY==='scroll'||st.overflowY==='overlay'))return true;}el=el.parentElement;}return false;})();"
                            ) { result ->
                                if (token == gestureToken && result == "true") {
                                    innerScrollActive = true
                                    pulling = false
                                    resetPullIndicator()
                                }
                            }
                        } else {
                            pulling = false
                        }
                        false
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        // Never hijack multi-touch pinch-to-zoom gestures
                        resetPullIndicator()
                        pulling = false
                        false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!pulling || innerScrollActive || event.pointerCount > 1) return@setOnTouchListener false
                        if (v.scrollY > 0 || v.canScrollVertically(-1)) {
                            pulling = false
                            resetPullIndicator()
                            return@setOnTouchListener false
                        }
                        val dy = event.rawY - startY
                        val dx = abs(event.rawX - startX)
                        lastMoveDeltaY = event.rawY - lastMoveY
                        lastMoveY = event.rawY

                        // Cancel permanently if user scrolled upward first or swiped diagonally/horizontally
                        if (dy < cancelUpPx || (dx > cancelHorizontalMinPx && dx > dy * 0.45f)) {
                            pulling = false
                            resetPullIndicator()
                            return@setOnTouchListener false
                        }
                        if (dy <= startPullPx) {
                            resetPullIndicator()
                            false
                        } else {
                            val now = SystemClock.uptimeMillis()
                            if (now - lastPullRefreshMs < 1500L) {
                                resetPullIndicator()
                                pulling = false
                                return@setOnTouchListener false
                            }
                            val effectiveTriggerPx = maxOf(minTriggerPx, v.height * 0.24f)
                            pullRatio = ((dy - startPullPx) / effectiveTriggerPx).coerceIn(0f, 1.15f)
                            if (pullRatio >= 1f && !thresholdHapticSent) {
                                thresholdHapticSent = true
                                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            } else if (pullRatio < 0.92f) {
                                thresholdHapticSent = false
                            }
                            if (abs(pullRatio - lastReportedPull) >= 0.04f || pullRatio >= 1f) {
                                lastReportedPull = pullRatio
                                onPullProgress(pullRatio)
                            }
                            true
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        userDragging = false
                        val now = SystemClock.uptimeMillis()
                        lastTouchEndMs = now
                        val heldLongEnough = (now - downTimeMs) >= 220L
                        val notCancelingUp = lastMoveDeltaY >= -4f * density
                        val cooldownPassed = (now - lastPullRefreshMs) >= 1500L
                        if (
                            pulling &&
                            !innerScrollActive &&
                            pullRatio >= 1f &&
                            heldLongEnough &&
                            notCancelingUp &&
                            cooldownPassed &&
                            event.actionMasked == MotionEvent.ACTION_UP
                        ) {
                            lastPullRefreshMs = now
                            onPullRefresh(tab.id)
                        }
                        resetPullIndicator()
                        pulling = false
                        innerScrollActive = false
                        false
                    }
                    else -> false
                }
            }

            // Long-press context menu for links and images
            setOnLongClickListener { v ->
                val wv = v as? WebView ?: return@setOnLongClickListener false
                val hit = wv.hitTestResult
                when (hit.type) {
                    WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                        val url = hit.extra?.takeIf { UrlSafety.isSafeWebUrl(it) } ?: return@setOnLongClickListener false
                        onLongPress(LongPressContext(linkUrl = url, isIncognito = tab.isIncognito))
                        true
                    }
                    WebView.HitTestResult.IMAGE_TYPE -> {
                        val imgUrl = hit.extra?.takeIf { UrlSafety.isSafeWebUrl(it) } ?: return@setOnLongClickListener false
                        onLongPress(LongPressContext(imageUrl = imgUrl, isIncognito = tab.isIncognito))
                        true
                    }
                    WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                        val imgUrl = hit.extra?.takeIf { UrlSafety.isSafeWebUrl(it) }
                        val handler = Handler(Looper.getMainLooper()) { msg ->
                            val linkUrl = msg.data?.getString("url")?.takeIf { UrlSafety.isSafeWebUrl(it) }
                            onLongPress(
                                LongPressContext(
                                    linkUrl = linkUrl,
                                    imageUrl = imgUrl,
                                    isIncognito = tab.isIncognito
                                )
                            )
                            true
                        }
                        val message = Message.obtain(handler)
                        wv.requestFocusNodeHref(message)
                        true
                    }
                    else -> false
                }
            }

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = !tab.isIncognito
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
                setSupportZoom(true)
                textZoom = currentSettings.pageZoomPercent.coerceIn(50, 200)
                // Harden WebView against local file/content injection & pop-up ad abuse
                allowFileAccess = false
                allowContentAccess = false
                javaScriptCanOpenWindowsAutomatically = !currentSettings.blockPopupsEnabled
                setSupportMultipleWindows(false)
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                cacheMode = if (tab.isIncognito) {
                    WebSettings.LOAD_NO_CACHE
                } else {
                    WebSettings.LOAD_DEFAULT
                }
                userAgentString = resolveUserAgent(tab, currentSettings)
            }

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(
                this,
                !currentSettings.blockThirdPartyCookies && !tab.isIncognito
            )

            if (frameExporter != null) {
                addJavascriptInterface(
                    PerisaiVideoJsBridge(
                        tabId = tab.id,
                        exporter = frameExporter,
                        isLocalOriginAllowed = {
                            val currentUrl = pageUrls[tab.id].orEmpty()
                            UrlSafety.isLocalHtmlUri(currentUrl) ||
                                UrlSafety.isLocalHost(UrlSafety.extractHost(currentUrl))
                        }
                    ),
                    "PerisaiVideo"
                )
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    if (scheme != "http" && scheme != "https") {
                        onUnsafeSchemeBlocked(scheme.ifBlank { "unknown" })
                        return true
                    }
                    if (this@WebViewPool.getSettings().httpsOnlyEnabled &&
                        scheme == "http" &&
                        request.isForMainFrame &&
                        !UrlSafety.isLocalHost(uri.host)
                    ) {
                        val upgraded = uri.buildUpon().scheme("https").build().toString()
                        val headers = gpcHeaders(this@WebViewPool.getSettings())
                        if (headers.isNotEmpty()) view?.loadUrl(upgraded, headers) else view?.loadUrl(upgraded)
                        return true
                    }
                    return false
                }

                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    val reqUrl = request?.url ?: return null
                    val reqUrlStr = reqUrl.toString()
                    if (reqUrl.host.equals("perisai.localhost", ignoreCase = true)) {
                        val project = localProjects[tab.id] ?: return null
                        if (!tab.isIncognito) {
                            view?.post { onNetworkRequest(tab.id, reqUrlStr, "LOKAL") }
                        }
                        return LocalProjectServer.buildResponse(context, project, reqUrl)
                    }
                    val privacy = this@WebViewPool.getSettings()
                    if (privacy.adBlockEnabled) {
                        val pageHost = pageHosts[tab.id]
                        val result = adBlockEngine.evaluateRequest(reqUrl, pageHost)
                        if (result != BlockCategory.ALLOWED) {
                            val host = reqUrl.host.orEmpty().removePrefix("www.")
                            view?.post {
                                onResourceBlocked(tab.id, host, result)
                                if (!tab.isIncognito) onNetworkRequest(tab.id, reqUrlStr, "BLOKIR")
                            }
                            return adBlockEngine.emptyBlockedResponse()
                        }
                    }
                    if (!tab.isIncognito && (reqUrl.scheme == "http" || reqUrl.scheme == "https")) {
                        view?.post { onNetworkRequest(tab.id, reqUrlStr, "OK") }
                    }
                    return null
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    val safeUrl = url.orEmpty()
                    pageUrls[tab.id] = safeUrl
                    pageHosts[tab.id] = UrlSafety.extractHost(safeUrl)
                    val isLocal = UrlSafety.isLocalHtmlUri(safeUrl) ||
                        UrlSafety.isLocalHost(UrlSafety.extractHost(safeUrl))
                    if (!isLocal) {
                        frameExporter?.cancel(tabIdOnly = tab.id)
                    }
                    if (this@WebViewPool.getSettings().gpcEnabled && !isLocal) {
                        view?.evaluateJavascript(WebScripts.GPC_ENABLE_JS, null)
                    }
                    onPageStarted(
                        tab.id,
                        safeUrl,
                        view?.canGoBack() == true,
                        view?.canGoForward() == true
                    )
                }

                override fun onPageCommitVisible(view: WebView?, url: String?) {
                    super.onPageCommitVisible(view, url)
                    revealWebView(tab.id, view)
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) {
                        revealWebView(tab.id, view)
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    if (request?.isForMainFrame == true) {
                        revealWebView(tab.id, view)
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    revealWebView(tab.id, view)
                    val safeUrl = url.orEmpty()
                    pageUrls[tab.id] = safeUrl
                    val host = UrlSafety.extractHost(safeUrl)
                    pageHosts[tab.id] = host
                    val privacy = this@WebViewPool.getSettings()
                    val isLocal = UrlSafety.isLocalHtmlUri(safeUrl)
                    if (privacy.gpcEnabled && !isLocal) {
                        view?.evaluateJavascript(WebScripts.GPC_ENABLE_JS, null)
                    }
                    if (!isLocal && privacy.adBlockEnabled && privacy.cosmeticFilterEnabled && !adBlockEngine.isSiteAllowlisted(host)) {
                        view?.evaluateJavascript(AdBlockEngine.COSMETIC_FILTER_JS, null)
                    }
                    if (!isLocal && privacy.adBlockEnabled && privacy.hideCookieBanners && !adBlockEngine.isSiteAllowlisted(host)) {
                        view?.evaluateJavascript(AdBlockEngine.COOKIE_BANNER_COSMETIC_JS, null)
                    }
                    if (privacy.forceDarkWeb) {
                        view?.evaluateJavascript(WebScripts.FORCE_DARK_ENABLE_JS, null)
                    }
                    val matchingScripts = UserScriptEngine.matchingScripts(userScriptsRef.get(), safeUrl)
                    matchingScripts.forEach { script ->
                        view?.evaluateJavascript(UserScriptEngine.buildInjectionJs(script), null)
                    }
                    onPageFinished(
                        tab.id,
                        safeUrl,
                        view?.title,
                        view?.canGoBack() == true,
                        view?.canGoForward() == true
                    )
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    onProgress(tab.id, newProgress)
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        onTitle(tab.id, title)
                    }
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view != null && callback != null) {
                        onShowCustomView(view, callback)
                    }
                }

                override fun onHideCustomView() {
                    onHideCustomView()
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    if (filePathCallback == null || fileChooserParams == null) return false
                    return onShowFileChooser(filePathCallback, fileChooserParams)
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    val supported = request.resources.filter {
                        it == PermissionRequest.RESOURCE_VIDEO_CAPTURE ||
                            it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
                    }
                    if (supported.isEmpty()) {
                        request.deny()
                        return
                    }
                    onPermissionRequest(request, tab.isIncognito)
                }

                override fun onGeolocationPermissionsShowPrompt(
                    origin: String?,
                    callback: GeolocationPermissions.Callback?
                ) {
                    if (origin.isNullOrBlank() || callback == null) {
                        callback?.invoke(origin, false, false)
                        return
                    }
                    onGeolocationPrompt(origin, callback, tab.isIncognito)
                }

                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    if (consoleMessage != null && !tab.isIncognito) {
                        val level = when (consoleMessage.messageLevel()) {
                            ConsoleMessage.MessageLevel.ERROR -> "ERR"
                            ConsoleMessage.MessageLevel.WARNING -> "WARN"
                            ConsoleMessage.MessageLevel.TIP, ConsoleMessage.MessageLevel.DEBUG -> "INFO"
                            else -> "LOG"
                        }
                        val src = consoleMessage.sourceId()
                            ?.substringAfterLast('/')
                            ?.ifBlank { "inline" }
                            ?: "inline"
                        val line = consoleMessage.lineNumber()
                        val sourceLabel = if (line > 0) "$src:$line" else src
                        onConsoleMessage(tab.id, level, consoleMessage.message().orEmpty(), sourceLabel)
                    }
                    return true
                }
            }

            setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
                onDownloadRequested(
                    DownloadRequestPayload(
                        url = url.orEmpty(),
                        userAgent = userAgent.orEmpty(),
                        contentDisposition = contentDisposition.orEmpty(),
                        mimeType = mimeType.orEmpty(),
                        contentLength = contentLength,
                        isIncognito = tab.isIncognito
                    )
                )
            }
        }

        val pendingHtml = pendingLocalHtml.remove(tab.id)
        val pendingProjectEntry = pendingLocalProjectUrl.remove(tab.id)
        if (pendingProjectEntry != null) {
            pageHosts[tab.id] = ""
            webView.loadUrl(pendingProjectEntry)
        } else if (pendingHtml != null) {
            pageHosts[tab.id] = ""
            webView.loadDataWithBaseURL(pendingHtml.second, pendingHtml.first, "text/html", "UTF-8", null)
        } else if (tab.url != PERISAI_NEWTAB_URL && !UrlSafety.isLocalHtmlUri(tab.url) && UrlSafety.isSafeWebUrl(tab.url)) {
            pageHosts[tab.id] = UrlSafety.extractHost(tab.url)
            val headers = gpcHeaders(currentSettings)
            if (headers.isNotEmpty()) webView.loadUrl(tab.url, headers) else webView.loadUrl(tab.url)
        }

        webViews[tab.id] = webView
        return webView
    }

    private fun resolveUserAgent(tab: BrowserTab, settings: PrivacySettings): String {
        val host = UrlSafety.extractHost(tab.url)
        val useDesktop = tab.isDesktopMode || (!tab.isIncognito && host in settings.desktopHosts)
        val preset = settings.userAgentPreset
        return when {
            useDesktop -> {
                if (preset.isDesktop && preset.userAgent != null) preset.userAgent
                else UserAgentPreset.DESKTOP_LINUX.userAgent ?: defaultUserAgent
            }
            preset.userAgent != null -> preset.userAgent
            else -> defaultUserAgent
        }
    }

    private fun gpcHeaders(settings: PrivacySettings): Map<String, String> =
        if (settings.gpcEnabled) GPC_HEADERS else emptyMap()

    private fun applyDynamicSettings(webView: WebView, tab: BrowserTab, settings: PrivacySettings) {
        webView.settings.javaScriptCanOpenWindowsAutomatically = !settings.blockPopupsEnabled
        webView.settings.cacheMode = if (tab.isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        val targetUa = resolveUserAgent(tab, settings)
        if (webView.settings.userAgentString != targetUa) {
            webView.settings.userAgentString = targetUa
        }
        val targetZoom = settings.pageZoomPercent.coerceIn(50, 200)
        if (webView.settings.textZoom != targetZoom) {
            webView.settings.textZoom = targetZoom
        }
        CookieManager.getInstance()
            .setAcceptThirdPartyCookies(webView, !settings.blockThirdPartyCookies && !tab.isIncognito)
    }

    fun clearSiteData(tabId: String, url: String) {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        val scheme = uri.scheme?.lowercase() ?: return
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return
        if (scheme != "http" && scheme != "https") return

        val origin = buildString {
            append(scheme).append("://").append(uri.host)
            if (uri.port != -1) append(":").append(uri.port)
        }
        runCatching { WebStorage.getInstance().deleteOrigin(origin) }

        val cookieManager = CookieManager.getInstance()
        val rawCookies = buildSet {
            cookieManager.getCookie(url)?.let { add(it) }
            cookieManager.getCookie("https://$host")?.let { add(it) }
            cookieManager.getCookie("http://$host")?.let { add(it) }
            cookieManager.getCookie("https://www.$host")?.let { add(it) }
        }
        rawCookies.forEach { cookieHeader ->
            cookieHeader.split(";").forEach { part ->
                val name = part.substringBefore("=").trim()
                if (name.isNotEmpty()) {
                    val expire = "$name=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/"
                    cookieManager.setCookie("https://$host", expire)
                    cookieManager.setCookie("http://$host", expire)
                    cookieManager.setCookie("https://.$host", "$expire; Domain=.$host")
                    cookieManager.setCookie("https://www.$host", expire)
                }
            }
        }
        cookieManager.flush()
        webViews[tabId]?.reload()
    }

    fun prepareSurfaceForTab(tab: BrowserTab, wv: WebView) {
        if (tab.isNewTab || tab.isLocalFile || !UrlSafety.isSafeWebUrl(tab.url)) return
        val currentWvUrl = wv.url
        val lastTracked = pageUrls[tab.id]
        val requested = lastRequestedUrl[tab.id]
        val needsImmediateLoad = tab.isLoading &&
            !isSameDocument(currentWvUrl, tab.url) &&
            !isSameDocument(lastTracked, tab.url) &&
            !isSameDocument(requested, tab.url)
        if (needsImmediateLoad) {
            factoryInitiatedLoad[tab.id] = tab.url to SystemClock.uptimeMillis()
            performLoadUrl(tab.id, wv, tab.url)
        } else if (!tab.isLoading) {
            revealWebView(tab.id, wv)
        }
    }

    private fun performLoadUrl(tabId: String, wv: WebView, url: String) {
        pageUrls[tabId] = url
        lastRequestedUrl[tabId] = url
        if (!UrlSafety.isLocalHtmlUri(url)) {
            localProjects.remove(tabId)
            pendingLocalProjectUrl.remove(tabId)
            if (!UrlSafety.isLocalHost(UrlSafety.extractHost(url))) {
                frameExporter?.cancel(tabIdOnly = tabId)
            }
        }
        pageHosts[tabId] = UrlSafety.extractHost(url)
        wv.stopLoading()
        val prevUrl = wv.url
        if (!prevUrl.isNullOrBlank() && prevUrl != "about:blank" && !isSameDocument(prevUrl, url)) {
            hideUntilCommit(tabId, wv)
        }
        val headers = gpcHeaders(getSettings())
        if (headers.isNotEmpty()) wv.loadUrl(url, headers) else wv.loadUrl(url)
    }

    fun loadUrl(tabId: String, url: String) {
        if (!UrlSafety.isSafeWebUrl(url) || url == PERISAI_NEWTAB_URL) return
        val initiated = factoryInitiatedLoad.remove(tabId)
        if (initiated != null && initiated.first == url && SystemClock.uptimeMillis() - initiated.second < 1500L) {
            return
        }
        val wv = webViews[tabId]
        if (wv == null) {
            pageUrls[tabId] = url
            lastRequestedUrl[tabId] = url
            pageHosts[tabId] = UrlSafety.extractHost(url)
            return
        }
        performLoadUrl(tabId, wv, url)
    }

    fun loadLocalHtml(tabId: String, html: String, baseUrl: String) {
        localProjects.remove(tabId)
        pendingLocalProjectUrl.remove(tabId)
        pageUrls[tabId] = baseUrl
        pageHosts[tabId] = ""
        val wv = webViews[tabId]
        if (wv != null) {
            pendingLocalHtml.remove(tabId)
            wv.loadDataWithBaseURL(baseUrl, html, "text/html", "UTF-8", null)
        } else {
            pendingLocalHtml[tabId] = html to baseUrl
        }
    }

    fun loadLocalProject(tabId: String, bundle: LocalProjectBundle, entryUrl: String) {
        pendingLocalHtml.remove(tabId)
        localProjects[tabId] = bundle
        pageUrls[tabId] = entryUrl
        pageHosts[tabId] = ""
        val wv = webViews[tabId]
        if (wv != null) {
            pendingLocalProjectUrl.remove(tabId)
            wv.loadUrl(entryUrl)
        } else {
            pendingLocalProjectUrl[tabId] = entryUrl
        }
    }

    fun goBack(tabId: String) {
        webViews[tabId]?.let { wv ->
            revealWebView(tabId, wv)
            if (wv.canGoBack()) wv.goBack()
        }
    }

    fun goForward(tabId: String) {
        webViews[tabId]?.let { wv ->
            revealWebView(tabId, wv)
            if (wv.canGoForward()) wv.goForward()
        }
    }

    fun reload(tabId: String) {
        val wv = webViews[tabId] ?: return
        revealWebView(tabId, wv)
        val headers = gpcHeaders(getSettings())
        val currentUrl = wv.url
        if (headers.isNotEmpty() && !currentUrl.isNullOrBlank() && UrlSafety.isSafeWebUrl(currentUrl) && currentUrl != PERISAI_NEWTAB_URL) {
            wv.loadUrl(currentUrl, headers)
        } else {
            wv.reload()
        }
    }

    fun stop(tabId: String) {
        webViews[tabId]?.let { wv ->
            wv.stopLoading()
            revealWebView(tabId, wv)
        }
    }

    fun findAll(tabId: String, query: String) {
        webViews[tabId]?.findAllAsync(query)
    }

    fun findNext(tabId: String, forward: Boolean) {
        webViews[tabId]?.findNext(forward)
    }

    fun clearFind(tabId: String) {
        webViews[tabId]?.clearMatches()
    }

    fun extractReader(tabId: String) {
        val wv = webViews[tabId] ?: run {
            onReaderExtracted(null)
            return
        }
        wv.evaluateJavascript(WebScripts.READER_MODE_EXTRACT_JS) { raw ->
            val decoded = runCatching {
                if (raw.isNullOrBlank() || raw == "null") null
                else JSONTokener(raw).nextValue()?.toString()
            }.getOrNull()
            onReaderExtracted(decoded)
        }
    }

    fun applyForceDark(enabled: Boolean) {
        val script = if (enabled) WebScripts.FORCE_DARK_ENABLE_JS else WebScripts.FORCE_DARK_DISABLE_JS
        val bg = if (enabled) Color.rgb(20, 20, 20) else Color.WHITE
        webViews.values.forEach { wv ->
            wv.setBackgroundColor(bg)
            wv.evaluateJavascript(script, null)
        }
    }

    fun applyPageZoom(percent: Int) {
        val clamped = percent.coerceIn(50, 200)
        webViews.values.forEach { wv ->
            if (wv.settings.textZoom != clamped) {
                wv.settings.textZoom = clamped
            }
        }
    }

    fun evaluateJs(tabId: String, script: String) {
        val wv = webViews[tabId] ?: return
        wv.evaluateJavascript(script) { result ->
            val display = result?.takeIf { it.isNotBlank() } ?: "undefined"
            onConsoleMessage(tabId, "RES", display, "Eval")
        }
    }

    fun destroyTab(tabId: String) {
        revealRunnables.remove(tabId)?.let { mainHandler.removeCallbacks(it) }
        lastRequestedUrl.remove(tabId)
        factoryInitiatedLoad.remove(tabId)
        frameExporter?.cancel(tabIdOnly = tabId)
        pageHosts.remove(tabId)
        pageUrls.remove(tabId)
        pendingLocalHtml.remove(tabId)
        localProjects.remove(tabId)
        pendingLocalProjectUrl.remove(tabId)
        webViews.remove(tabId)?.let { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.destroy()
        }
    }

    /**
     * Thoroughly wipes incognito tab WebViews, history, cache, form data, cookies, and web storage.
     */
    fun wipeIncognitoData(tabIds: List<String>) {
        tabIds.forEach { tabId ->
            revealRunnables.remove(tabId)?.let { mainHandler.removeCallbacks(it) }
            lastRequestedUrl.remove(tabId)
            factoryInitiatedLoad.remove(tabId)
            frameExporter?.cancel(tabIdOnly = tabId)
            pageHosts.remove(tabId)
            pageUrls.remove(tabId)
            pendingLocalHtml.remove(tabId)
            localProjects.remove(tabId)
            pendingLocalProjectUrl.remove(tabId)
            webViews.remove(tabId)?.let { wv ->
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.stopLoading()
                wv.clearHistory()
                wv.clearCache(true)
                wv.clearFormData()
                wv.clearSslPreferences()
                wv.loadUrl("about:blank")
                wv.destroy()
            }
        }
        CookieManager.getInstance().apply {
            removeAllCookies(null)
            flush()
        }
        WebStorage.getInstance().deleteAllData()
        runCatching {
            val db = WebViewDatabase.getInstance(context)
            db.clearHttpAuthUsernamePassword()
            @Suppress("DEPRECATION")
            db.clearFormData()
        }
    }

    fun destroyAll() {
        val ids = webViews.keys.toList()
        ids.forEach { destroyTab(it) }
    }
}

@Composable
fun BrowserWebViewSurface(
    tab: BrowserTab,
    pool: WebViewPool,
    modifier: Modifier = Modifier
) {
    key(tab.id) {
        AndroidView(
            factory = {
                val wv = pool.getOrCreate(tab)
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.tag = tab.id
                pool.prepareSurfaceForTab(tab, wv)
                wv.onResume()
                wv
            },
            update = { view ->
                if (view.tag != tab.id) {
                    view.tag = tab.id
                }
            },
            onRelease = { view ->
                (view.parent as? ViewGroup)?.removeView(view)
            },
            modifier = modifier.fillMaxSize()
        )
    }
}

private const val MENU_ID_SEARCH_SELECTED = 9001

@SuppressLint("ViewConstructor")
private class PerisaiWebView(
    context: Context,
    private val onSearchSelectedText: (String) -> Unit
) : WebView(context) {

    override fun startActionMode(callback: ActionMode.Callback, type: Int): ActionMode? {
        return super.startActionMode(wrapCallback(callback), type)
    }

    override fun startActionMode(callback: ActionMode.Callback): ActionMode? {
        return super.startActionMode(wrapCallback(callback))
    }

    private fun wrapCallback(original: ActionMode.Callback): ActionMode.Callback {
        val handleClick: (ActionMode?, MenuItem?) -> Boolean = { mode, item ->
            if (item?.itemId == MENU_ID_SEARCH_SELECTED) {
                evaluateJavascript("window.getSelection ? window.getSelection().toString() : ''") { raw ->
                    val decoded = runCatching {
                        if (raw.isNullOrBlank() || raw == "null") ""
                        else JSONTokener(raw).nextValue()?.toString().orEmpty()
                    }.getOrDefault("")
                    if (decoded.isNotBlank()) {
                        onSearchSelectedText(decoded)
                    }
                }
                mode?.finish()
                true
            } else {
                original.onActionItemClicked(mode, item)
            }
        }

        return if (original is ActionMode.Callback2) {
            object : ActionMode.Callback2() {
                override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                    val created = original.onCreateActionMode(mode, menu)
                    menu?.add(Menu.NONE, MENU_ID_SEARCH_SELECTED, Menu.FIRST, "Cari di Perisai")
                    return created
                }

                override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                    return original.onPrepareActionMode(mode, menu)
                }

                override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
                    return handleClick(mode, item)
                }

                override fun onDestroyActionMode(mode: ActionMode?) {
                    original.onDestroyActionMode(mode)
                }

                override fun onGetContentRect(mode: ActionMode?, view: View?, outRect: Rect?) {
                    original.onGetContentRect(mode, view, outRect)
                }
            }
        } else {
            object : ActionMode.Callback {
                override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                    val created = original.onCreateActionMode(mode, menu)
                    menu?.add(Menu.NONE, MENU_ID_SEARCH_SELECTED, Menu.FIRST, "Cari di Perisai")
                    return created
                }

                override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                    return original.onPrepareActionMode(mode, menu)
                }

                override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
                    return handleClick(mode, item)
                }

                override fun onDestroyActionMode(mode: ActionMode?) {
                    original.onDestroyActionMode(mode)
                }
            }
        }
    }
}
