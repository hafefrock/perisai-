package com.example

import android.Manifest
import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BrowserRepository
import com.example.data.local.BrowserDatabase
import com.example.data.local.BrowserPreferences
import com.example.engine.UrlSafety
import com.example.service.KeepAliveService
import com.example.ui.ActiveSheet
import com.example.ui.BrowserEffect
import com.example.ui.BrowserViewModel
import com.example.ui.SitePermissionType
import com.example.ui.components.AdBlockShieldSheet
import com.example.ui.components.AddBookmarkDialog
import com.example.ui.components.BookmarksSheet
import com.example.ui.components.BrowserWebViewSurface
import com.example.ui.components.DownloadsSheet
import com.example.ui.components.FindInPageBar
import com.example.ui.components.HistorySheet
import com.example.ui.components.LongPressContextSheet
import com.example.ui.components.OmniboxBottomBar
import com.example.ui.components.OmniboxEditorOverlay
import com.example.ui.components.OverflowMenuSheet
import com.example.ui.components.PinToHomeDialog
import com.example.ui.components.RestoreToolbarPill
import com.example.ui.components.SettingsSheet
import com.example.ui.components.SitePermissionPromptDialog
import com.example.ui.components.SitePermissionsSheet
import com.example.ui.components.TabsSwitcherSheet
import com.example.ui.components.WebViewPool
import com.example.ui.screens.ReaderModeOverlay
import com.example.ui.screens.StartPage
import com.example.ui.theme.PerisaiTheme

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels {
        val db = BrowserDatabase.getInstance(applicationContext)
        val prefs = BrowserPreferences(applicationContext)
        val repo = BrowserRepository(
            historyDao = db.historyDao(),
            bookmarkDao = db.bookmarkDao(),
            filterRuleDao = db.filterRuleDao(),
            statsDao = db.adBlockStatsDao(),
            downloadDao = db.downloadDao(),
            sitePermissionDao = db.sitePermissionDao(),
            preferences = prefs
        )
        BrowserViewModel.Factory(repo)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleIncomingViewIntent(intent)
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val activeTab = state.activeTab

            // Block screenshots & app-switcher previews when inside an Incognito tab
            LaunchedEffect(activeTab.isIncognito, state.privacySettings.blockScreenshotsInIncognito) {
                if (activeTab.isIncognito && state.privacySettings.blockScreenshotsInIncognito) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            PerisaiTheme(
                isIncognito = activeTab.isIncognito,
                themeMode = state.privacySettings.themeMode,
                accentColor = state.privacySettings.accentColor
            ) {
                PerisaiBrowserApp(
                    viewModel = viewModel,
                    onExitApp = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingViewIntent(intent)
    }

    private fun handleIncomingViewIntent(incoming: Intent?) {
        val action = incoming?.action ?: return
        when (action) {
            ACTION_SHORTCUT_NEW_INCOGNITO -> {
                viewModel.createNewTab(isIncognito = true)
                return
            }
            ACTION_SHORTCUT_NEW_TAB -> {
                viewModel.createNewTab(isIncognito = false)
                return
            }
            ACTION_SHORTCUT_OPEN_DOWNLOADS -> {
                viewModel.openSheet(ActiveSheet.DOWNLOADS)
                return
            }
        }
        if (action != Intent.ACTION_VIEW) return
        val uri = incoming.data ?: return
        val scheme = uri.scheme?.lowercase() ?: return
        if (scheme != "http" && scheme != "https") return
        val url = uri.toString()
        if (UrlSafety.isSafeWebUrl(url)) {
            viewModel.openExternalUrl(url)
        }
    }

    companion object {
        private const val ACTION_SHORTCUT_NEW_INCOGNITO = "com.aistudio.perisaibrowser.action.NEW_INCOGNITO_TAB"
        private const val ACTION_SHORTCUT_NEW_TAB = "com.aistudio.perisaibrowser.action.NEW_TAB"
        private const val ACTION_SHORTCUT_OPEN_DOWNLOADS = "com.aistudio.perisaibrowser.action.OPEN_DOWNLOADS"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PerisaiBrowserApp(
    viewModel: BrowserViewModel,
    onExitApp: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeTab = state.activeTab
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val activity = remember(context) { context.findActivity() }
    var isToolbarCollapsed by remember { mutableStateOf(false) }
    var pullProgress by remember { mutableFloatStateOf(0f) }
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var isExternalIntentActive by remember { mutableStateOf(false) }
    var activePermissionPrompt by remember { mutableStateOf<PendingWebPermission?>(null) }
    var awaitingAndroidGrant by remember { mutableStateOf<PendingWebPermission?>(null) }
    var pendingKeepAliveAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val isKeepAliveActive by KeepAliveService.isRunning.collectAsStateWithLifecycle()
    val isWakeLockHeld by KeepAliveService.isWakeLockHeld.collectAsStateWithLifecycle()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        isExternalIntentActive = false
        val action = pendingKeepAliveAction
        pendingKeepAliveAction = null
        action?.invoke()
    }

    fun startWithOptionalNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingKeepAliveAction = action
            isExternalIntentActive = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        isExternalIntentActive = false
        val pending = awaitingAndroidGrant
        awaitingAndroidGrant = null
        if (pending != null) {
            grantPendingWithResults(context, pending, results)
        }
    }

    fun approvePendingPermission(pending: PendingWebPermission) {
        val required = requiredAndroidPermissions(pending.types)
        val missing = required.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            grantPendingWithResults(context, pending, emptyMap())
        } else {
            awaitingAndroidGrant?.let(::denyPendingPermission)
            awaitingAndroidGrant = pending
            isExternalIntentActive = true
            runtimePermissionLauncher.launch(missing.toTypedArray())
        }
    }

    fun handleIncomingSitePermission(pending: PendingWebPermission) {
        val settings = viewModel.uiState.value.privacySettings
        if (pending.isIncognito && settings.blockSitePermissionsInIncognito) {
            denyPendingPermission(pending)
            return
        }
        val decisions = pending.types.map { viewModel.getSavedSitePermission(pending.host, it) }
        when {
            decisions.all { it == false } -> denyPendingPermission(pending)
            decisions.all { it == true } -> approvePendingPermission(pending)
            else -> {
                activePermissionPrompt?.let(::denyPendingPermission)
                activePermissionPrompt = pending
            }
        }
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        callback?.onReceiveValue(uris)
    }

    fun exitFullscreenVideo() {
        val cb = customVideoCallback
        customVideoView = null
        customVideoCallback = null
        activity?.let { act ->
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowInsetsControllerCompat(act.window, act.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
        runCatching { cb?.onCustomViewHidden() }
    }

    // Always restore toolbar when switching tabs, returning to start page, loading, or turning auto-hide off
    LaunchedEffect(
        activeTab.id,
        activeTab.isNewTab,
        activeTab.isLoading,
        state.privacySettings.autoHideToolbarOnScroll,
        state.activeSheet
    ) {
        if (
            activeTab.isNewTab ||
            activeTab.isLoading ||
            !state.privacySettings.autoHideToolbarOnScroll ||
            state.activeSheet != ActiveSheet.NONE
        ) {
            isToolbarCollapsed = false
        }
    }

    val toolbarAtTop = state.privacySettings.toolbarAtTop && !activeTab.isNewTab
    val showToolbar = !state.isOmniboxEditing && (
        activeTab.isNewTab ||
            !state.privacySettings.autoHideToolbarOnScroll ||
            !isToolbarCollapsed ||
            state.activeSheet == ActiveSheet.FIND_IN_PAGE
        )

    val webViewPool = remember(context) {
        WebViewPool(
            context = context,
            adBlockEngine = viewModel.adBlockEngine,
            getSettings = { viewModel.uiState.value.privacySettings },
            onPageStarted = { tabId, url, back, fwd ->
                viewModel.onPageStarted(tabId, url, back, fwd)
            },
            onPageFinished = { tabId, url, title, back, fwd ->
                viewModel.onPageFinished(tabId, url, title, back, fwd)
            },
            onProgress = { tabId, progress ->
                viewModel.onPageProgress(tabId, progress)
            },
            onTitle = { tabId, title ->
                viewModel.onTitleReceived(tabId, title)
            },
            onResourceBlocked = { tabId, host, category ->
                viewModel.onResourceBlocked(tabId, host, category)
            },
            onUnsafeSchemeBlocked = { scheme ->
                viewModel.submitOmnibox("$scheme://blocked")
            },
            onScrollDirection = { tabId, scrollingDown, atTop ->
                val current = viewModel.uiState.value
                if (tabId == current.activeTab.id && !current.activeTab.isNewTab && current.privacySettings.autoHideToolbarOnScroll) {
                    isToolbarCollapsed = if (atTop) false else scrollingDown
                }
            },
            onDownloadRequested = { payload ->
                viewModel.onDownloadRequested(payload)
            },
            onReaderExtracted = { json ->
                viewModel.onReaderExtracted(json)
            },
            onLongPress = { ctx ->
                viewModel.onLongPress(ctx)
            },
            onShowCustomView = { view, callback ->
                customVideoView = view
                customVideoCallback = callback
                activity?.let { act ->
                    act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    WindowInsetsControllerCompat(act.window, act.window.decorView).apply {
                        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        hide(WindowInsetsCompat.Type.systemBars())
                    }
                }
            },
            onHideCustomView = {
                exitFullscreenVideo()
            },
            onShowFileChooser = { callback, params ->
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = callback
                val launched = runCatching {
                    isExternalIntentActive = true
                    fileChooserLauncher.launch(params.createIntent())
                }.isSuccess
                if (!launched) {
                    isExternalIntentActive = false
                    pendingFileCallback = null
                    callback.onReceiveValue(null)
                }
                launched
            },
            onPullProgress = { progress ->
                pullProgress = progress
            },
            onPullRefresh = { _ ->
                pullProgress = 0f
                if (!viewModel.uiState.value.activeTab.isLoading) {
                    viewModel.reloadOrStop()
                }
            },
            onSearchSelectedText = { text, isIncognito ->
                viewModel.searchSelectedText(text, isIncognito)
            },
            onPermissionRequest = { request, isIncognito ->
                val types = buildList {
                    if (request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                        add(SitePermissionType.CAMERA)
                    }
                    if (request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
                        add(SitePermissionType.MICROPHONE)
                    }
                }
                val origin = request.origin?.toString().orEmpty()
                val host = UrlSafety.extractHost(origin)
                handleIncomingSitePermission(
                    PendingWebPermission(
                        host = host,
                        origin = origin,
                        types = types,
                        isIncognito = isIncognito,
                        mediaRequest = request
                    )
                )
            },
            onGeolocationPrompt = { origin, callback, isIncognito ->
                val host = UrlSafety.extractHost(origin)
                handleIncomingSitePermission(
                    PendingWebPermission(
                        host = host,
                        origin = origin,
                        types = listOf(SitePermissionType.LOCATION),
                        isIncognito = isIncognito,
                        geoCallback = callback
                    )
                )
            }
        )
    }

    // Listen for Android DownloadManager completion to update download status
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id < 0L) return
                val dm = ctx?.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
                val query = DownloadManager.Query().setFilterById(id)
                dm.query(query)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val status = if (statusCol >= 0) cursor.getInt(statusCol) else -1
                        if (status == DownloadManager.STATUS_SUCCESSFUL || status == DownloadManager.STATUS_FAILED) {
                            viewModel.onSystemDownloadCompleted(id, status == DownloadManager.STATUS_SUCCESSFUL)
                        }
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // Auto-wipe Incognito (and optional full exit wipe) when app leaves foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackgrounded(
                        skipFullWipe = isExternalIntentActive,
                        keepAliveActive = KeepAliveService.isRunning.value
                    )
                }
                Lifecycle.Event.ON_RESUME -> {
                    isExternalIntentActive = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            activePermissionPrompt?.let(::denyPendingPermission)
            activePermissionPrompt = null
            awaitingAndroidGrant?.let(::denyPendingPermission)
            awaitingAndroidGrant = null
            if (customVideoView != null) {
                exitFullscreenVideo()
            }
            webViewPool.destroyAll()
        }
    }

    // Handle one-shot WebView & platform effects
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is BrowserEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                is BrowserEffect.ShowUndoCloseTab -> {
                    val label = if (effect.count > 1) "${effect.count} tab ditutup" else "Tab ditutup"
                    val res = snackbarHostState.showSnackbar(
                        message = label,
                        actionLabel = "Urungkan",
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undoCloseTab()
                    }
                }
                is BrowserEffect.WebGoBack -> webViewPool.goBack(effect.tabId)
                is BrowserEffect.WebGoForward -> webViewPool.goForward(effect.tabId)
                is BrowserEffect.WebReload -> webViewPool.reload(effect.tabId)
                is BrowserEffect.WebStop -> webViewPool.stop(effect.tabId)
                is BrowserEffect.WebLoadUrl -> webViewPool.loadUrl(effect.tabId, effect.url)
                is BrowserEffect.WebFindAll -> webViewPool.findAll(effect.tabId, effect.query)
                is BrowserEffect.WebFindNext -> webViewPool.findNext(effect.tabId, effect.forward)
                is BrowserEffect.WebClearFind -> webViewPool.clearFind(effect.tabId)
                is BrowserEffect.WebExtractReader -> webViewPool.extractReader(effect.tabId)
                is BrowserEffect.WebApplyForceDark -> webViewPool.applyForceDark(effect.enabled)
                is BrowserEffect.EnqueueDownload -> {
                    val req = effect.request
                    val safeName = enqueueSecureDownload(context, req)
                    if (safeName != null) {
                        viewModel.recordEnqueuedDownload(
                            systemDownloadId = safeName.first,
                            fileName = safeName.second,
                            url = req.url,
                            mimeType = req.mimeType,
                            sizeBytes = req.contentLength,
                            isIncognito = req.isIncognito
                        )
                    } else {
                        snackbarHostState.showSnackbar("Gagal memulai unduhan.")
                    }
                }
                is BrowserEffect.OpenDownloadedFile -> {
                    val opened = openDownloadedFileSafely(context, effect.systemDownloadId)
                    if (opened) {
                        isExternalIntentActive = true
                    } else {
                        val fallbackOpened = runCatching {
                            isExternalIntentActive = true
                            context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
                        }.isSuccess
                        if (!fallbackOpened) {
                            isExternalIntentActive = false
                            snackbarHostState.showSnackbar("File tidak ditemukan.")
                        }
                    }
                }
                is BrowserEffect.OpenSystemDownloads -> {
                    isExternalIntentActive = true
                    runCatching {
                        context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
                    }.onFailure {
                        isExternalIntentActive = false
                        snackbarHostState.showSnackbar("Folder unduhan tidak tersedia.")
                    }
                }
                is BrowserEffect.SetKeepAlive -> {
                    if (effect.enabled) {
                        startWithOptionalNotificationPermission {
                            KeepAliveService.start(context)
                        }
                    } else {
                        KeepAliveService.stop(context)
                    }
                }
                is BrowserEffect.SetWakeLock -> {
                    if (effect.acquire) {
                        startWithOptionalNotificationPermission {
                            KeepAliveService.setWakeLock(context, acquire = true)
                        }
                    } else {
                        KeepAliveService.setWakeLock(context, acquire = false)
                    }
                }
                is BrowserEffect.OpenBatterySettings -> {
                    isExternalIntentActive = true
                    val opened = runCatching {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }.isSuccess
                    if (!opened) {
                        val fallback = runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            )
                        }.isSuccess
                        if (!fallback) {
                            isExternalIntentActive = false
                            snackbarHostState.showSnackbar("Pengaturan baterai tidak tersedia.")
                        }
                    }
                }
                is BrowserEffect.PinToHomeScreen -> {
                    val requested = requestPinWebsiteShortcut(context, effect.url, effect.title)
                    if (!requested) {
                        snackbarHostState.showSnackbar("Peluncur tidak mendukung pintasan layar utama.")
                    }
                }
                is BrowserEffect.DestroyWebView -> webViewPool.destroyTab(effect.tabId)
                is BrowserEffect.WipeIncognitoStorage -> webViewPool.wipeIncognitoData(effect.tabIdsToDestroy)
                is BrowserEffect.WipeAllBrowserData -> webViewPool.wipeIncognitoData(effect.tabIdsToDestroy)
                is BrowserEffect.WebClearSiteData -> webViewPool.clearSiteData(effect.tabId, effect.url)
                is BrowserEffect.ShareUrl -> {
                    isExternalIntentActive = true
                    shareLink(context, effect.url, effect.title)
                }
                is BrowserEffect.CopyToClipboard -> copyLink(context, effect.text)
            }
        }
    }

    // Hardware / gesture back handling
    BackHandler(enabled = true) {
        when {
            customVideoView != null -> exitFullscreenVideo()
            state.isReaderModeOpen -> viewModel.closeReaderMode()
            state.isOmniboxEditing -> viewModel.closeOmniboxEditor()
            state.activeSheet != ActiveSheet.NONE -> viewModel.closeSheet()
            activeTab.canGoBack -> viewModel.goBack()
            !activeTab.isNewTab -> viewModel.goHome()
            else -> onExitApp()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (!toolbarAtTop) Modifier.windowInsetsPadding(WindowInsets.statusBars)
                        else Modifier
                    )
            ) {
                // Optional top toolbar placement when user prefers Chrome-style address bar at top
                if (toolbarAtTop) {
                    AnimatedVisibility(
                        visible = showToolbar,
                        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
                    ) {
                        OmniboxBottomBar(
                            tab = activeTab,
                            tabCount = state.tabs.size,
                            adBlockEnabled = state.privacySettings.adBlockEnabled,
                            searchEngine = state.privacySettings.searchEngine,
                            isAtTop = true,
                            onOmniboxClick = viewModel::openOmniboxEditor,
                            onShieldClick = { viewModel.openSheet(ActiveSheet.SHIELD) },
                            onReloadOrStop = viewModel::reloadOrStop,
                            onBack = viewModel::goBack,
                            onForward = viewModel::goForward,
                            onHome = viewModel::goHome,
                            onTabsClick = { viewModel.openSheet(ActiveSheet.TABS) },
                            onMenuClick = { viewModel.openSheet(ActiveSheet.MENU) },
                            onSwipeTab = viewModel::switchAdjacentTab
                        )
                    }
                    if (!showToolbar) {
                        Box(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars))
                    }
                }

                // Persistent slim stealth header when browsing real sites in Incognito
                AnimatedVisibility(visible = activeTab.isIncognito && !activeTab.isNewTab && showToolbar) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Incognito",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { viewModel.wipeAllIncognitoTabs() },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.testTag("top_wipe_incognito_button")
                            ) {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Hapus", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Active page content: StartPage vs full-screen hardened WebView
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    if (activeTab.isNewTab) {
                        StartPage(
                            isIncognito = activeTab.isIncognito,
                            adBlockEnabled = state.privacySettings.adBlockEnabled,
                            adsBlockedCount = if (activeTab.isIncognito) {
                                state.incognitoAdsBlockedSession.toLong()
                            } else {
                                state.stats.totalAdsBlocked
                            },
                            trackersBlockedCount = if (activeTab.isIncognito) {
                                state.incognitoTrackersBlockedSession.toLong()
                            } else {
                                state.stats.totalTrackersBlocked
                            },
                            searchEngine = state.privacySettings.searchEngine,
                            bookmarks = state.bookmarks,
                            hasIncognitoTabs = state.incognitoTabs.isNotEmpty(),
                            onToggleAdBlock = viewModel::setAdBlockEnabled,
                            onOpenShield = { viewModel.openSheet(ActiveSheet.SHIELD) },
                            onOpenOmnibox = viewModel::openOmniboxEditor,
                            onOpenUrl = viewModel::navigateActiveTab,
                            onOpenNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
                            onWipeIncognito = { viewModel.wipeAllIncognitoTabs() },
                            onOpenBookmarks = { viewModel.openSheet(ActiveSheet.BOOKMARKS) },
                            onOpenHistory = { viewModel.openSheet(ActiveSheet.HISTORY) },
                            onOpenAddBookmark = { viewModel.openSheet(ActiveSheet.ADD_BOOKMARK) },
                            onEditBookmark = viewModel::startEditBookmark
                        )
                    } else {
                        BrowserWebViewSurface(
                            tab = activeTab,
                            pool = webViewPool
                        )
                        if (pullProgress > 0.05f) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = (pullProgress * 44f).dp)
                                    .graphicsLayer {
                                        alpha = pullProgress.coerceIn(0f, 1f)
                                        scaleX = (0.7f + pullProgress * 0.3f).coerceAtMost(1.05f)
                                        scaleY = (0.7f + pullProgress * 0.3f).coerceAtMost(1.05f)
                                    }
                            ) {
                                CircularProgressIndicator(
                                    progress = { pullProgress.coerceIn(0f, 1f) },
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(20.dp)
                                )
                            }
                        }
                    }

                    // Discreet floating pill when toolbar auto-hides during reading
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !state.isOmniboxEditing && !activeTab.isNewTab && !showToolbar,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(if (toolbarAtTop) Alignment.TopCenter else Alignment.BottomCenter)
                            .windowInsetsPadding(
                                if (toolbarAtTop) WindowInsets.statusBars else WindowInsets.navigationBars
                            )
                            .padding(vertical = 8.dp)
                    ) {
                        RestoreToolbarPill(
                            hostLabel = UrlSafety.displayUrl(activeTab.url),
                            isIncognito = activeTab.isIncognito,
                            onClick = { isToolbarCollapsed = false }
                        )
                    }
                }

                // Bottom toolbar placement (default) — auto-hides smoothly on scroll down
                if (!toolbarAtTop || state.activeSheet == ActiveSheet.FIND_IN_PAGE) {
                    AnimatedVisibility(
                        visible = state.activeSheet == ActiveSheet.FIND_IN_PAGE,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        FindInPageBar(
                            query = state.findQuery,
                            onQueryChange = viewModel::updateFindQuery,
                            onFindPrev = { viewModel.findNext(forward = false) },
                            onFindNext = { viewModel.findNext(forward = true) },
                            onClose = viewModel::closeSheet,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        )
                    }
                }

                if (!toolbarAtTop) {
                    AnimatedVisibility(
                        visible = showToolbar,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        OmniboxBottomBar(
                            tab = activeTab,
                            tabCount = state.tabs.size,
                            adBlockEnabled = state.privacySettings.adBlockEnabled,
                            searchEngine = state.privacySettings.searchEngine,
                            isAtTop = false,
                            onOmniboxClick = viewModel::openOmniboxEditor,
                            onShieldClick = { viewModel.openSheet(ActiveSheet.SHIELD) },
                            onReloadOrStop = viewModel::reloadOrStop,
                            onBack = viewModel::goBack,
                            onForward = viewModel::goForward,
                            onHome = viewModel::goHome,
                            onTabsClick = { viewModel.openSheet(ActiveSheet.TABS) },
                            onMenuClick = { viewModel.openSheet(ActiveSheet.MENU) },
                            onSwipeTab = viewModel::switchAdjacentTab
                        )
                    }
                }
            }

            // Full-screen Omnibox search & URL editor overlay
            if (state.isOmniboxEditing) {
                OmniboxEditorOverlay(
                    input = state.omniboxInput,
                    isIncognito = activeTab.isIncognito,
                    searchEngine = state.privacySettings.searchEngine,
                    bookmarks = state.bookmarks,
                    history = state.history,
                    onInputChange = viewModel::updateOmniboxInput,
                    onSubmit = viewModel::submitOmnibox,
                    onDismiss = viewModel::closeOmniboxEditor
                )
            }

            // Full-screen Native Reader Mode overlay (zero raw HTML rendering)
            val article = state.readerArticle
            if (state.isReaderModeOpen && article != null) {
                ReaderModeOverlay(
                    article = article,
                    fontSizeSp = state.readerFontSizeSp,
                    theme = state.readerTheme,
                    onFontSizeChange = viewModel::adjustReaderFontSize,
                    onThemeChange = viewModel::setReaderTheme,
                    onClose = viewModel::closeReaderMode
                )
            }

            // Full-screen HTML5 video container overlay
            val videoView = customVideoView
            if (videoView != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = {
                            (videoView.parent as? ViewGroup)?.removeView(videoView)
                            videoView
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    // Add / Edit Bookmark Dialog
    if (state.activeSheet == ActiveSheet.ADD_BOOKMARK) {
        AddBookmarkDialog(
            initialTitle = if (activeTab.isNewTab) "" else activeTab.title,
            initialUrl = if (activeTab.isNewTab) "" else activeTab.url,
            onDismiss = viewModel::closeSheet,
            onConfirm = viewModel::addManualBookmark
        )
    }

    val editing = state.editingBookmark
    if (state.activeSheet == ActiveSheet.EDIT_BOOKMARK && editing != null) {
        AddBookmarkDialog(
            initialTitle = editing.title,
            initialUrl = editing.url,
            dialogTitle = "Edit Pintasan",
            onDismiss = viewModel::closeSheet,
            onConfirm = { newTitle, newUrl ->
                viewModel.saveEditedBookmark(editing.id, newTitle, newUrl)
            }
        )
    }

    if (state.activeSheet == ActiveSheet.PIN_TO_HOME && !activeTab.isNewTab) {
        PinToHomeDialog(
            initialTitle = activeTab.title.ifBlank { UrlSafety.extractHost(activeTab.url) },
            onDismiss = viewModel::closeSheet,
            onConfirm = viewModel::pinActiveSiteToHome
        )
    }

    // Website Permission Request Dialog (Camera / Microphone / Location)
    val prompt = activePermissionPrompt
    if (prompt != null) {
        SitePermissionPromptDialog(
            host = prompt.host,
            types = prompt.types,
            isIncognito = prompt.isIncognito,
            onAllow = { remember ->
                activePermissionPrompt = null
                if (remember) {
                    viewModel.saveSitePermissions(prompt.host, prompt.types, allowed = true, isIncognito = prompt.isIncognito)
                }
                approvePendingPermission(prompt)
            },
            onDeny = { remember ->
                activePermissionPrompt = null
                if (remember) {
                    viewModel.saveSitePermissions(prompt.host, prompt.types, allowed = false, isIncognito = prompt.isIncognito)
                }
                denyPendingPermission(prompt)
            }
        )
    }

    // Contextual Modal Bottom Sheets
    val showModalSheet = state.activeSheet in setOf(
        ActiveSheet.TABS,
        ActiveSheet.SHIELD,
        ActiveSheet.BOOKMARKS,
        ActiveSheet.HISTORY,
        ActiveSheet.DOWNLOADS,
        ActiveSheet.LONG_PRESS,
        ActiveSheet.SITE_PERMISSIONS,
        ActiveSheet.MENU,
        ActiveSheet.SETTINGS
    )

    if (showModalSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::closeSheet,
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
            tonalElevation = 0.dp,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            when (state.activeSheet) {
                ActiveSheet.TABS -> TabsSwitcherSheet(
                    tabs = state.tabs,
                    activeTabId = state.activeTabId,
                    onSelectTab = viewModel::selectTab,
                    onCloseTab = viewModel::closeTab,
                    onNewNormalTab = { viewModel.createNewTab(isIncognito = false) },
                    onNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
                    onCloseAllNormal = viewModel::closeAllNormalTabs,
                    onWipeAllIncognito = { viewModel.wipeAllIncognitoTabs() }
                )

                ActiveSheet.SHIELD -> AdBlockShieldSheet(
                    tab = activeTab,
                    adBlockEnabled = state.privacySettings.adBlockEnabled,
                    isCurrentSiteAllowlisted = viewModel.adBlockEngine.isSiteAllowlisted(
                        UrlSafety.extractHost(activeTab.url)
                    ),
                    totalAdsAllTime = state.stats.totalAdsBlocked,
                    totalTrackersAllTime = state.stats.totalTrackersBlocked,
                    customRules = state.filterRules,
                    onToggleGlobalAdBlock = viewModel::setAdBlockEnabled,
                    onToggleSiteAllowlist = viewModel::toggleCurrentSiteAllowlist,
                    onAddRule = viewModel::addCustomFilterRule,
                    onDeleteRule = viewModel::deleteFilterRule
                )

                ActiveSheet.BOOKMARKS -> BookmarksSheet(
                    bookmarks = state.bookmarks,
                    onOpenUrl = viewModel::navigateActiveTab,
                    onEdit = viewModel::startEditBookmark,
                    onDelete = viewModel::deleteBookmark,
                    onAddClick = { viewModel.openSheet(ActiveSheet.ADD_BOOKMARK) }
                )

                ActiveSheet.HISTORY -> HistorySheet(
                    history = state.history,
                    onOpenUrl = viewModel::navigateActiveTab,
                    onDelete = viewModel::deleteHistoryItem,
                    onClearAll = viewModel::clearAllHistory
                )

                ActiveSheet.DOWNLOADS -> DownloadsSheet(
                    downloads = state.downloads,
                    onOpenFolder = viewModel::openSystemDownloads,
                    onOpenFile = viewModel::openDownloadedFile,
                    onRetry = viewModel::retryDownload,
                    onDelete = viewModel::deleteDownload,
                    onClearAll = viewModel::clearAllDownloads
                )

                ActiveSheet.LONG_PRESS -> {
                    val lp = state.longPressContext
                    if (lp != null) {
                        LongPressContextSheet(
                            context = lp,
                            onOpenInNewTab = viewModel::openLongPressInNewTab,
                            onCopyUrl = viewModel::copyLongPressUrl,
                            onSaveImage = viewModel::downloadLongPressImage
                        )
                    }
                }

                ActiveSheet.MENU -> OverflowMenuSheet(
                    tab = activeTab,
                    isBookmarked = state.isCurrentBookmarked,
                    hasIncognitoTabs = state.incognitoTabs.isNotEmpty(),
                    isForceDarkWeb = state.privacySettings.forceDarkWeb,
                    isKeepAliveActive = isKeepAliveActive,
                    onToggleKeepAlive = viewModel::setKeepAlive,
                    onNewTab = { viewModel.createNewTab(isIncognito = false) },
                    onNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
                    onToggleBookmark = viewModel::toggleBookmarkActiveTab,
                    onOpenBookmarks = { viewModel.openSheet(ActiveSheet.BOOKMARKS) },
                    onOpenHistory = { viewModel.openSheet(ActiveSheet.HISTORY) },
                    onOpenDownloads = { viewModel.openSheet(ActiveSheet.DOWNLOADS) },
                    onOpenReader = viewModel::openReaderMode,
                    onToggleForceDark = { viewModel.setForceDarkWeb(!state.privacySettings.forceDarkWeb) },
                    onOpenFind = { viewModel.openSheet(ActiveSheet.FIND_IN_PAGE) },
                    onToggleDesktopMode = viewModel::toggleDesktopMode,
                    onShare = viewModel::shareActiveTab,
                    onCopyUrl = viewModel::copyActiveUrl,
                    onClearSiteData = viewModel::clearActiveSiteData,
                    onPinToHome = { viewModel.openSheet(ActiveSheet.PIN_TO_HOME) },
                    onWipeIncognito = { viewModel.wipeAllIncognitoTabs() },
                    onOpenSettings = { viewModel.openSheet(ActiveSheet.SETTINGS) }
                )

                ActiveSheet.SITE_PERMISSIONS -> SitePermissionsSheet(
                    permissions = state.sitePermissions,
                    onToggle = viewModel::toggleSitePermission,
                    onDelete = viewModel::deleteSitePermission,
                    onClearAll = viewModel::clearAllSitePermissions
                )

                ActiveSheet.SETTINGS -> SettingsSheet(
                    settings = state.privacySettings,
                    onThemeModeChange = viewModel::setThemeMode,
                    onAccentColorChange = viewModel::setAccentColor,
                    onSearchEngineChange = viewModel::setSearchEngine,
                    onUserAgentPresetChange = viewModel::setUserAgentPreset,
                    onAdBlockChange = viewModel::setAdBlockEnabled,
                    onCosmeticChange = viewModel::setCosmeticFilterEnabled,
                    onHttpsOnlyChange = viewModel::setHttpsOnlyEnabled,
                    onBlockPopupsChange = viewModel::setBlockPopupsEnabled,
                    onBlock3pCookiesChange = viewModel::setBlockThirdPartyCookies,
                    onGpcEnabledChange = viewModel::setGpcEnabled,
                    onAutoWipeChange = viewModel::setAutoWipeIncognitoOnExit,
                    onAutoWipeOnExitChange = viewModel::setAutoWipeOnExit,
                    onBlockScreenshotsChange = viewModel::setBlockScreenshotsInIncognito,
                    onAutoHideToolbarChange = viewModel::setAutoHideToolbarOnScroll,
                    onToolbarAtTopChange = viewModel::setToolbarAtTop,
                    onForceDarkWebChange = viewModel::setForceDarkWeb,
                    onBlockSitePermissionsIncognitoChange = viewModel::setBlockSitePermissionsInIncognito,
                    isKeepAliveActive = isKeepAliveActive,
                    isWakeLockHeld = isWakeLockHeld,
                    onSetKeepAlive = viewModel::setKeepAlive,
                    onSetWakeLock = viewModel::setWakeLock,
                    onOpenBatterySettings = viewModel::openBatterySettings,
                    onOpenSitePermissions = { viewModel.openSheet(ActiveSheet.SITE_PERMISSIONS) },
                    onResetStats = viewModel::resetAdBlockStats
                )

                else -> Unit
            }
        }
    }
}

private fun shareLink(context: Context, url: String, title: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(intent, "Bagikan tautan"))
}

private fun copyLink(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("URL", text))
}

private fun requestPinWebsiteShortcut(context: Context, url: String, title: String): Boolean {
    if (!UrlSafety.isSafeWebUrl(url)) return false
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false

    val host = UrlSafety.extractHost(url).ifBlank { url }
    val safeLabel = title.trim().ifBlank { host }.take(30)
    val letter = safeLabel.firstOrNull()?.uppercaseChar()?.toString() ?: "W"
    val palette = intArrayOf(
        0xFF0067C0.toInt(),
        0xFF007A8C.toInt(),
        0xFF6B4EFF.toInt(),
        0xFF0F7B0F.toInt(),
        0xFFCA5010.toInt(),
        0xFF8E24AA.toInt()
    )
    val bgColor = palette[(host.hashCode() and 0x7FFFFFFF) % palette.size]

    val size = 192
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    val radius = 36f
    canvas.drawRoundRect(RectF(8f, 8f, size - 8f, size - 8f), radius, radius, bgPaint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 92f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val textY = (size / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
    canvas.drawText(letter, size / 2f, textY, textPaint)

    val launchIntent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = Uri.parse(url)
    }

    val shortcutId = "site_${(url.hashCode() and 0x7FFFFFFF)}"
    val shortcut = ShortcutInfoCompat.Builder(context, shortcutId)
        .setShortLabel(safeLabel)
        .setLongLabel(safeLabel)
        .setIcon(IconCompat.createWithBitmap(bitmap))
        .setIntent(launchIntent)
        .build()

    return runCatching {
        ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }.getOrDefault(false)
}

private fun openDownloadedFileSafely(context: Context, systemDownloadId: Long): Boolean {
    if (systemDownloadId < 0L) return false
    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return false
    val uri = runCatching { dm.getUriForDownloadedFile(systemDownloadId) }.getOrNull() ?: return false
    val mimeType = runCatching { dm.getMimeTypeForDownloadedFile(systemDownloadId) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: "*/*"
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return runCatching {
        context.startActivity(viewIntent)
        true
    }.getOrDefault(false)
}

private fun enqueueSecureDownload(
    context: Context,
    payload: com.example.ui.DownloadRequestPayload
): Pair<Long, String>? {
    if (!UrlSafety.isSafeWebUrl(payload.url)) return null
    val uri = Uri.parse(payload.url)
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "http" && scheme != "https") return null

    val guessed = URLUtil.guessFileName(payload.url, payload.contentDisposition, payload.mimeType)
    val sanitized = guessed
        .replace(Regex("[/\\\\:*?\"<>|\\p{Cntrl}]"), "_")
        .replace("..", "_")
        .trim()
        .trimStart('.')
        .take(120)
        .ifBlank { "unduhan_perisai" }

    return runCatching {
        val request = DownloadManager.Request(uri).apply {
            setTitle(sanitized)
            setMimeType(payload.mimeType.takeIf { it.isNotBlank() })
            if (payload.userAgent.isNotBlank()) {
                addRequestHeader("User-Agent", payload.userAgent)
            }
            if (!payload.isIncognito) {
                CookieManager.getInstance().getCookie(payload.url)?.takeIf { it.isNotBlank() }?.let {
                    addRequestHeader("Cookie", it)
                }
            }
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, sanitized)
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
        val downloadId = dm.enqueue(request)
        downloadId to sanitized
    }.getOrNull()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private data class PendingWebPermission(
    val host: String,
    val origin: String,
    val types: List<SitePermissionType>,
    val isIncognito: Boolean,
    val mediaRequest: PermissionRequest? = null,
    val geoCallback: GeolocationPermissions.Callback? = null
)

private fun requiredAndroidPermissions(types: List<SitePermissionType>): List<String> = buildList {
    if (SitePermissionType.CAMERA in types) add(Manifest.permission.CAMERA)
    if (SitePermissionType.MICROPHONE in types) add(Manifest.permission.RECORD_AUDIO)
    if (SitePermissionType.LOCATION in types) {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}

private fun denyPendingPermission(pending: PendingWebPermission) {
    runCatching { pending.mediaRequest?.deny() }
    runCatching { pending.geoCallback?.invoke(pending.origin, false, false) }
}

private fun grantPendingWithResults(
    context: Context,
    pending: PendingWebPermission,
    results: Map<String, Boolean>
) {
    fun isGranted(perm: String): Boolean =
        results[perm] == true ||
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

    val mediaReq = pending.mediaRequest
    if (mediaReq != null) {
        val grantedResources = buildList {
            if (mediaReq.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE) &&
                isGranted(Manifest.permission.CAMERA)
            ) {
                add(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
            }
            if (mediaReq.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE) &&
                isGranted(Manifest.permission.RECORD_AUDIO)
            ) {
                add(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
            }
        }
        if (grantedResources.isNotEmpty()) {
            runCatching { mediaReq.grant(grantedResources.toTypedArray()) }
        } else {
            runCatching { mediaReq.deny() }
        }
    }

    val geoCb = pending.geoCallback
    if (geoCb != null) {
        val locationGranted = isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        // Always pass retain=false so Perisai DB controls persistence & Incognito never retains grants
        runCatching { geoCb.invoke(pending.origin, locationGranted, false) }
    }
}
