package com.example

import android.Manifest
import android.app.Activity
import android.app.DownloadManager
import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.util.Rational
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.engine.CommunityFilterManager
import com.example.engine.FrameByFrameVideoExporter
import com.example.engine.FrameExportResult
import com.example.engine.JsxPreviewRunner
import com.example.engine.LocalProjectServer
import com.example.engine.OkHttpDownloadManager
import com.example.engine.TabRecordConfig
import com.example.engine.TabRecordingResult
import com.example.engine.TabScreenRecorder
import com.example.engine.UrlSafety
import com.example.service.FloatingWindowService
import com.example.service.KeepAliveService
import com.example.ui.ActiveSheet
import com.example.ui.BrowserEffect
import com.example.ui.BrowserTab
import com.example.ui.BrowserViewModel
import com.example.ui.SitePermissionType
import com.example.ui.components.AdBlockShieldSheet
import com.example.ui.components.AddBookmarkDialog
import com.example.ui.components.BookmarksSheet
import com.example.ui.components.BrowserWebViewSurface
import com.example.ui.components.DevToolsSheet
import com.example.ui.components.DownloadsSheet
import com.example.ui.components.FindInPageBar
import com.example.ui.components.FloatingBrowserWindow
import com.example.ui.components.HistorySheet
import com.example.ui.components.InAppVideoPlayerOverlay
import com.example.ui.components.LongPressContextSheet
import com.example.ui.components.OmniboxBottomBar
import com.example.ui.components.OmniboxEditorOverlay
import com.example.ui.components.OverflowMenuSheet
import com.example.ui.components.FloatingRecorderPopup
import com.example.ui.components.PinToHomeDialog
import com.example.ui.components.RecordedVideoItem
import com.example.ui.components.RecorderPillPhase
import com.example.ui.components.RecordingsSheet
import com.example.ui.components.RestoreToolbarPill
import com.example.ui.components.SettingsSheet
import com.example.ui.components.SitePermissionPromptDialog
import com.example.ui.components.SitePermissionsSheet
import com.example.ui.components.SplitViewContainer
import com.example.ui.components.PERISAI_EXPORT_DEMO_HTML
import com.example.ui.components.PERISAI_EXPORT_JS_SNIPPET
import com.example.ui.components.TabsSwitcherSheet
import com.example.ui.components.UserScriptsSheet
import com.example.ui.components.VideoExportGuideDialog
import com.example.ui.components.WebViewPool
import com.example.ui.components.deletePerisaiRecording
import com.example.ui.components.loadPerisaiRecordings
import com.example.ui.components.sharePerisaiRecording
import com.example.ui.screens.ReaderModeOverlay
import com.example.ui.screens.StartPage
import com.example.ui.theme.PerisaiTheme
import com.example.widget.PerisaiWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
            userScriptDao = db.userScriptDao(),
            preferences = prefs
        )
        BrowserViewModel.Factory(repo)
    }

    private var isFullscreenVideoActive: Boolean = false
    private val _isInPipMode = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleIncomingViewIntent(intent)
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val activeTab = state.activeTab
            val isInPipMode by _isInPipMode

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
                    isInPipMode = isInPipMode,
                    onFullscreenVideoChanged = { isFullscreenVideoActive = it },
                    onEnterPip = ::tryEnterPipMode,
                    onExitApp = { finish() }
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        _isInPipMode.value = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isFullscreenVideoActive) {
            tryEnterPipMode()
        }
    }

    private fun tryEnterPipMode(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(if (isFullscreenVideoActive) Rational(16, 9) else Rational(9, 14))
            .build()
        return runCatching { enterPictureInPictureMode(params) }.getOrDefault(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingViewIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        PerisaiWidgetUpdater.refreshAll(applicationContext)
    }

    private fun handleIncomingViewIntent(incoming: Intent?) {
        val action = incoming?.action ?: return
        when (action) {
            ACTION_SHORTCUT_QUICK_SEARCH -> {
                viewModel.openOmniboxEditor()
                return
            }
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
            ACTION_SHORTCUT_OPEN_SHIELD -> {
                viewModel.openSheet(ActiveSheet.SHIELD)
                return
            }
            ACTION_SHORTCUT_OPEN_SPLIT_VIEW -> {
                if (!viewModel.uiState.value.isSplitViewActive) {
                    viewModel.toggleSplitView()
                }
                return
            }
            ACTION_SHORTCUT_OPEN_LOCAL_HTML -> {
                viewModel.openLocalHtmlPicker()
                return
            }
            ACTION_SHORTCUT_OPEN_FLOATING_OVERLAY -> {
                viewModel.launchSystemFloatingWindow()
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
        private const val ACTION_SHORTCUT_QUICK_SEARCH = PerisaiWidgetUpdater.ACTION_QUICK_SEARCH
        private const val ACTION_SHORTCUT_NEW_INCOGNITO = PerisaiWidgetUpdater.ACTION_NEW_INCOGNITO
        private const val ACTION_SHORTCUT_NEW_TAB = "com.perisaibrowser.action.NEW_TAB"
        private const val ACTION_SHORTCUT_OPEN_DOWNLOADS = "com.perisaibrowser.action.OPEN_DOWNLOADS"
        private const val ACTION_SHORTCUT_OPEN_SHIELD = PerisaiWidgetUpdater.ACTION_OPEN_SHIELD
        private const val ACTION_SHORTCUT_OPEN_SPLIT_VIEW = PerisaiWidgetUpdater.ACTION_OPEN_SPLIT_VIEW
        private const val ACTION_SHORTCUT_OPEN_LOCAL_HTML = PerisaiWidgetUpdater.ACTION_OPEN_LOCAL_HTML
        private const val ACTION_SHORTCUT_OPEN_FLOATING_OVERLAY = PerisaiWidgetUpdater.ACTION_OPEN_FLOATING_OVERLAY
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PerisaiBrowserApp(
    viewModel: BrowserViewModel,
    isInPipMode: Boolean,
    onFullscreenVideoChanged: (Boolean) -> Unit,
    onEnterPip: () -> Boolean,
    onExitApp: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeTab = state.activeTab
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }
    var isToolbarCollapsed by remember { mutableStateOf(false) }
    val lastToolbarToggleMs = remember { longArrayOf(0L) }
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
    val isSystemFloatingActive by FloatingWindowService.isRunning.collectAsStateWithLifecycle()
    var pendingSystemFloating by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    LaunchedEffect(customVideoView) {
        onFullscreenVideoChanged(customVideoView != null)
    }
    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isExternalIntentActive = false
        val pending = pendingSystemFloating
        pendingSystemFloating = null
        if (pending != null && Settings.canDrawOverlays(context)) {
            FloatingWindowService.start(context, pending.first, pending.second)
        } else if (pending != null) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Izin 'Tampil di atas aplikasi lain' diperlukan untuk jendela mengambang luar aplikasi.")
            }
        }
    }
    val tabRecorder = remember(context) { TabScreenRecorder(context.applicationContext) }
    val recordingState by tabRecorder.state.collectAsStateWithLifecycle()
    val okHttpDownloads = remember(context) {
        OkHttpDownloadManager(context.applicationContext) { id, status, savedUri, totalBytes ->
            viewModel.onOkHttpDownloadStatus(id, status, savedUri?.toString(), totalBytes)
        }
    }
    val downloadProgressMap by okHttpDownloads.progress.collectAsStateWithLifecycle()
    DisposableEffect(okHttpDownloads) {
        onDispose { okHttpDownloads.release() }
    }
    var recordingsList by remember { mutableStateOf<List<RecordedVideoItem>>(emptyList()) }
    var activePlayingVideo by remember { mutableStateOf<RecordedVideoItem?>(null) }
    val communityFilterManager = remember(context) { CommunityFilterManager(context.applicationContext) }
    val communityFilterStatus by communityFilterManager.status.collectAsStateWithLifecycle()
    LaunchedEffect(communityFilterManager) {
        val (cachedAds, cachedTrackers) = communityFilterManager.loadCachedRules()
        viewModel.adBlockEngine.updateCommunityRules(cachedAds, cachedTrackers)
        if (viewModel.uiState.value.privacySettings.communityFiltersEnabled &&
            communityFilterManager.isStale()
        ) {
            communityFilterManager.refreshFromNetwork().onSuccess { (ads, trackers) ->
                viewModel.adBlockEngine.updateCommunityRules(ads, trackers)
            }
        }
    }
    var showRecorderOverlay by remember { mutableStateOf(false) }
    var recorderCountdown by remember { mutableStateOf<Int?>(null) }
    var countdownJob by remember { mutableStateOf<Job?>(null) }
    var showVideoExportGuide by remember { mutableStateOf(false) }
    var pendingExportEventTarget by remember { mutableStateOf<((String?, Boolean, String, Int, String?) -> Unit)?>(null) }
    val frameExporter = remember(context) {
        FrameByFrameVideoExporter(context.applicationContext) { result ->
            coroutineScope.launch {
                when (result) {
                    is FrameExportResult.Success -> {
                        pendingExportEventTarget?.invoke(result.tabId, true, result.fileName, result.framesWritten, null)
                        val audioTag = if (result.hasAudio) " + audio" else ""
                        val msg = if (result.savedInGallery) {
                            "Ekspor selesai: ${result.framesWritten} frame$audioTag disimpan ke Galeri"
                        } else {
                            "Ekspor selesai: ${result.fileName} (${result.framesWritten} frame$audioTag)"
                        }
                        val canPlay = result.savedInGallery && result.uri != null
                        val action = snackbarHostState.showSnackbar(
                            message = msg,
                            actionLabel = if (canPlay) "Putar" else null,
                            duration = SnackbarDuration.Long
                        )
                        if (action == SnackbarResult.ActionPerformed && result.uri != null) {
                            isExternalIntentActive = true
                            val opened = runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(result.uri, "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                )
                            }.isSuccess
                            if (!opened) {
                                isExternalIntentActive = false
                                snackbarHostState.showSnackbar("Tidak ada pemutar video tersedia.")
                            }
                        }
                    }
                    is FrameExportResult.Cancelled -> {
                        pendingExportEventTarget?.invoke(result.tabId, false, result.fileName, 0, "cancelled")
                        snackbarHostState.showSnackbar("Ekspor video dibatalkan.")
                    }
                    is FrameExportResult.Failure -> {
                        pendingExportEventTarget?.invoke(result.tabId, false, "", 0, result.message)
                        snackbarHostState.showSnackbar(result.message)
                    }
                }
            }
        }
    }
    val exportState by frameExporter.state.collectAsStateWithLifecycle()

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

    val localHtmlPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        isExternalIntentActive = false
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val loaded = readLocalHtmlSafely(context, uri)
            if (loaded != null) {
                val (fileName, content) = loaded
                if (!JsxPreviewRunner.isSupportedLocalFile(fileName)) {
                    snackbarHostState.showSnackbar("Pilih file .html, .htm, .jsx, atau .tsx.")
                    return@launch
                }
                val finalHtml = if (JsxPreviewRunner.isJsxOrTsxFile(fileName)) {
                    JsxPreviewRunner.buildPreviewHtml(fileName, content)
                } else {
                    content
                }
                viewModel.onLocalHtmlLoaded(
                    targetTabId = null,
                    uriString = uri.toString(),
                    fileName = fileName,
                    html = finalHtml
                )
            } else {
                snackbarHostState.showSnackbar("Gagal membaca file lokal.")
            }
        }
    }

    val saveDemoHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        isExternalIntentActive = false
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(PERISAI_EXPORT_DEMO_HTML.toByteArray(Charsets.UTF_8))
                    } != null
                }.getOrDefault(false)
            }
            snackbarHostState.showSnackbar(
                if (saved) "File demo disimpan: perisai_export_demo.html" else "Gagal menyimpan file demo."
            )
        }
    }

    val localFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        isExternalIntentActive = false
        if (treeUri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        coroutineScope.launch {
            val bundle = LocalProjectServer.scanFolder(context, treeUri)
            if (bundle != null) {
                viewModel.onLocalProjectLoaded(
                    targetTabId = null,
                    bundle = bundle,
                    targetUrl = null
                )
            } else {
                snackbarHostState.showSnackbar("File index.html / .jsx / .tsx tidak ditemukan di folder ini.")
            }
        }
    }

    val importUserScriptsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        isExternalIntentActive = false
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val loaded = readLocalHtmlSafely(context, uri)
            if (loaded != null) {
                viewModel.importUserScriptsJson(loaded.second)
            } else {
                snackbarHostState.showSnackbar("Gagal membaca file JSON userscript.")
            }
        }
    }

    val exportUserScriptsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        isExternalIntentActive = false
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val json = viewModel.exportUserScriptsJson()
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } != null
                }.getOrDefault(false)
            }
            snackbarHostState.showSnackbar(
                if (saved) "Userscript diekspor ke JSON." else "Gagal mengekspor userscript."
            )
        }
    }

    val pickExportAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        isExternalIntentActive = false
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val displayName = withContext(Dispatchers.IO) {
                var name = "audio.m4a"
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
                        }
                    }
                }
                name
            }
            val (ok, err) = frameExporter.setAudioTrack(uri, displayName)
            snackbarHostState.showSnackbar(
                if (ok) "Audio dipilih: $displayName" else (err ?: "File audio tidak valid.")
            )
        }
    }

    var pendingStartRecordingAction by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        isExternalIntentActive = false
        val action = pendingStartRecordingAction
        pendingStartRecordingAction = null
        if (!granted) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Izin mikrofon ditolak. Merekam video tanpa suara.")
            }
        }
        action?.invoke(granted)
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
    val showToolbar = !isInPipMode && !state.isOmniboxEditing && (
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
                if (tabId == current.activeTab.id &&
                    !current.activeTab.isNewTab &&
                    current.splitPartnerTabId == null &&
                    current.privacySettings.autoHideToolbarOnScroll
                ) {
                    val target = if (atTop) false else scrollingDown
                    if (target != isToolbarCollapsed) {
                        val now = android.os.SystemClock.uptimeMillis()
                        if (atTop || now - lastToolbarToggleMs[0] >= 550L) {
                            lastToolbarToggleMs[0] = now
                            isToolbarCollapsed = target
                        }
                    }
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
                val current = viewModel.uiState.value
                pullProgress = if (current.splitPartnerTabId == null && current.floatingTabId == null) {
                    progress
                } else {
                    0f
                }
            },
            onPullRefresh = { _ ->
                val current = viewModel.uiState.value
                pullProgress = 0f
                if (current.splitPartnerTabId == null &&
                    current.floatingTabId == null &&
                    !current.activeTab.isLoading
                ) {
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
            },
            onConsoleMessage = { tabId, level, message, source ->
                viewModel.onConsoleMessage(tabId, level, message, source)
            },
            onNetworkRequest = { tabId, url, status ->
                viewModel.onNetworkRequest(tabId, url, status)
            },
            frameExporter = frameExporter
        )
    }

    LaunchedEffect(state.userScripts) {
        webViewPool.updateUserScripts(state.userScripts)
    }

    LaunchedEffect(webViewPool) {
        pendingExportEventTarget = { tabId, ok, fileName, frames, err ->
            if (tabId != null) {
                webViewPool.dispatchVideoExportEvent(tabId, ok, fileName, frames, err)
            }
        }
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

    fun cancelRecorderCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        recorderCountdown = null
    }

    fun startTabRecordingNow(includeMicAudio: Boolean) {
        val current = viewModel.uiState.value
        val tab = current.activeTab
        if (tab.isNewTab) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Buka halaman web dulu untuk merekam.")
            }
            return
        }
        if (tab.isIncognito && current.privacySettings.blockScreenshotsInIncognito) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Matikan 'Kunci Screenshot Incognito' di Pengaturan untuk merekam tab ini.")
            }
            return
        }
        val win = activity?.window
        val wv = webViewPool.getWebView(tab.id)
        if (win == null || wv == null) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Tampilan tab belum siap direkam.")
            }
            return
        }
        val res = current.privacySettings.recordResolution
        val config = TabRecordConfig(
            shortCap = res.shortCap,
            longCap = res.longCap,
            fps = current.privacySettings.recordFps,
            recordMicAudio = includeMicAudio
        )
        tabRecorder.start(tabId = tab.id, window = win, webView = wv, config = config) { result ->
            coroutineScope.launch {
                when (result) {
                    is TabRecordingResult.Success -> {
                        val audioTag = if (result.hasAudio) " + audio" else ""
                        val msg = if (result.savedInGallery) {
                            "Rekaman disimpan ke Galeri (${result.durationSeconds} dtk$audioTag)"
                        } else {
                            "Rekaman disimpan: ${result.fileName}$audioTag"
                        }
                        val canPlay = result.savedInGallery && result.uri != null
                        val action = snackbarHostState.showSnackbar(
                            message = msg,
                            actionLabel = if (canPlay) "Putar" else null,
                            duration = SnackbarDuration.Long
                        )
                        if (action == SnackbarResult.ActionPerformed && result.uri != null) {
                            isExternalIntentActive = true
                            val opened = runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(result.uri, "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                )
                            }.isSuccess
                            if (!opened) {
                                isExternalIntentActive = false
                                snackbarHostState.showSnackbar("Tidak ada pemutar video tersedia.")
                            }
                        }
                    }
                    is TabRecordingResult.Failure -> {
                        snackbarHostState.showSnackbar(result.message)
                    }
                }
            }
        }
    }

    fun startRecordingWithCountdown() {
        if (recordingState.isRecording || countdownJob != null) return
        val current = viewModel.uiState.value
        val tab = current.activeTab
        if (tab.isNewTab) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Buka halaman web dulu untuk merekam.")
            }
            return
        }
        if (tab.isIncognito && current.privacySettings.blockScreenshotsInIncognito) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Matikan 'Kunci Screenshot Incognito' di Pengaturan untuk merekam tab ini.")
            }
            return
        }
        val launchCountdown: (Boolean) -> Unit = { useMic ->
            countdownJob = coroutineScope.launch {
                for (sec in 3 downTo 1) {
                    recorderCountdown = sec
                    delay(1000L)
                }
                recorderCountdown = null
                countdownJob = null
                startTabRecordingNow(includeMicAudio = useMic)
            }
        }
        if (current.privacySettings.recordMicAudio) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                launchCountdown(true)
            } else {
                pendingStartRecordingAction = launchCountdown
                isExternalIntentActive = true
                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            launchCountdown(false)
        }
    }

    fun toggleRecorderOverlayFromMenu() {
        viewModel.closeSheet()
        when {
            recordingState.isRecording -> tabRecorder.stop()
            showRecorderOverlay -> {
                cancelRecorderCountdown()
                showRecorderOverlay = false
            }
            activeTab.isNewTab -> {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Buka halaman web dulu untuk merekam.")
                }
            }
            else -> showRecorderOverlay = true
        }
    }

    LaunchedEffect(state.tabs, recordingState.recordingTabId) {
        val recTabId = recordingState.recordingTabId
        if (recTabId != null && state.tabs.none { it.id == recTabId }) {
            tabRecorder.stop()
        }
    }

    // Auto-wipe Incognito (and optional full exit wipe) when app leaves foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val inPip = activity?.isInPictureInPictureMode == true
                    if (!inPip) {
                        cancelRecorderCountdown()
                        tabRecorder.stop()
                        viewModel.onAppBackgrounded(
                            skipFullWipe = isExternalIntentActive,
                            keepAliveActive = KeepAliveService.isRunning.value
                        )
                    }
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
            cancelRecorderCountdown()
            tabRecorder.release()
            frameExporter.release()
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
                is BrowserEffect.WebApplyPageZoom -> webViewPool.applyPageZoom(effect.percent)
                is BrowserEffect.EnqueueDownload -> {
                    viewModel.onDownloadRequested(effect.request)
                }
                is BrowserEffect.StartOkHttpDownload -> {
                    okHttpDownloads.startOrResume(
                        id = effect.id,
                        url = effect.url,
                        fileName = effect.fileName,
                        mimeType = effect.mimeType,
                        userAgent = effect.userAgent,
                        isIncognito = effect.isIncognito
                    )
                }
                is BrowserEffect.PauseOkHttpDownload -> {
                    okHttpDownloads.pause(effect.id)
                }
                is BrowserEffect.CancelOkHttpDownload -> {
                    okHttpDownloads.cancelAndClean(effect.id)
                }
                is BrowserEffect.OpenUriSafely -> {
                    val uri = runCatching { Uri.parse(effect.uriString) }.getOrNull()
                    if (uri != null) {
                        isExternalIntentActive = true
                        val opened = runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, effect.mimeType.ifBlank { "*/*" })
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                            )
                        }.isSuccess
                        if (!opened) {
                            isExternalIntentActive = false
                            snackbarHostState.showSnackbar("Tidak ada aplikasi untuk membuka file ini.")
                        }
                    } else {
                        snackbarHostState.showSnackbar("File tidak ditemukan.")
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
                is BrowserEffect.OpenLocalHtmlPicker -> {
                    isExternalIntentActive = true
                    val launched = runCatching {
                        localHtmlPickerLauncher.launch(arrayOf("*/*"))
                    }.isSuccess
                    if (!launched) {
                        isExternalIntentActive = false
                        snackbarHostState.showSnackbar("Pemilih file tidak tersedia.")
                    }
                }
                is BrowserEffect.LoadLocalHtmlContent -> {
                    webViewPool.loadLocalHtml(effect.tabId, effect.html, effect.baseUrl)
                }
                is BrowserEffect.ReloadLocalHtmlUri -> {
                    val uri = runCatching { Uri.parse(effect.uriString) }.getOrNull()
                    if (uri != null) {
                        val loaded = readLocalHtmlSafely(context, uri)
                        if (loaded != null) {
                            val (fileName, content) = loaded
                            val finalHtml = if (JsxPreviewRunner.isJsxOrTsxFile(fileName)) {
                                JsxPreviewRunner.buildPreviewHtml(fileName, content)
                            } else {
                                content
                            }
                            viewModel.onLocalHtmlLoaded(
                                targetTabId = effect.tabId,
                                uriString = effect.uriString,
                                fileName = fileName,
                                html = finalHtml
                            )
                        } else {
                            snackbarHostState.showSnackbar("File lokal tidak bisa dimuat ulang. Pilih ulang dari menu.")
                        }
                    }
                }
                is BrowserEffect.OpenLocalFolderPicker -> {
                    isExternalIntentActive = true
                    val launched = runCatching {
                        localFolderPickerLauncher.launch(null)
                    }.isSuccess
                    if (!launched) {
                        isExternalIntentActive = false
                        snackbarHostState.showSnackbar("Pemilih folder tidak tersedia.")
                    }
                }
                is BrowserEffect.LoadLocalProject -> {
                    webViewPool.loadLocalProject(effect.tabId, effect.bundle, effect.entryUrl)
                }
                is BrowserEffect.ReloadLocalProjectTree -> {
                    val treeUri = runCatching { Uri.parse(effect.treeUriString) }.getOrNull()
                    if (treeUri != null) {
                        val bundle = LocalProjectServer.scanFolder(context, treeUri)
                        if (bundle != null) {
                            viewModel.onLocalProjectLoaded(
                                targetTabId = effect.tabId,
                                bundle = bundle,
                                targetUrl = effect.currentUrl
                            )
                        } else {
                            snackbarHostState.showSnackbar("Folder proyek tidak bisa dimuat ulang. Pilih ulang dari menu.")
                        }
                    }
                }
                is BrowserEffect.WebEvaluateJs -> {
                    webViewPool.evaluateJs(effect.tabId, effect.script)
                }
                is BrowserEffect.LaunchSystemFloatingWindow -> {
                    if (Settings.canDrawOverlays(context)) {
                        FloatingWindowService.start(context, effect.url, effect.isIncognito)
                    } else {
                        pendingSystemFloating = effect.url to effect.isIncognito
                        isExternalIntentActive = true
                        val opened = runCatching {
                            overlayPermissionLauncher.launch(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }.isSuccess
                        if (!opened) {
                            isExternalIntentActive = false
                            pendingSystemFloating = null
                            snackbarHostState.showSnackbar("Pengaturan izin overlay tidak tersedia di perangkat ini.")
                        } else {
                            snackbarHostState.showSnackbar("Aktifkan izin 'Tampil di atas aplikasi lain' lalu kembali ke Perisai.")
                        }
                    }
                }
                is BrowserEffect.EnterPipMode -> {
                    val entered = onEnterPip()
                    if (!entered) {
                        snackbarHostState.showSnackbar("Mode Picture-in-Picture tidak tersedia di perangkat ini.")
                    }
                }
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
            state.floatingTab != null && !state.isFloatingMinimized -> viewModel.closeFloatingWindow()
            state.isSplitViewActive -> viewModel.closeSplitView()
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

                // Active page content: single tab vs resizable in-app Split View
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    @Composable
                    fun renderTabContent(targetTab: BrowserTab) {
                        if (targetTab.isNewTab) {
                            StartPage(
                                isIncognito = targetTab.isIncognito,
                                adBlockEnabled = state.privacySettings.adBlockEnabled,
                                adsBlockedCount = if (targetTab.isIncognito) {
                                    state.incognitoAdsBlockedSession.toLong()
                                } else {
                                    state.stats.totalAdsBlocked
                                },
                                trackersBlockedCount = if (targetTab.isIncognito) {
                                    state.incognitoTrackersBlockedSession.toLong()
                                } else {
                                    state.stats.totalTrackersBlocked
                                },
                                searchEngine = state.privacySettings.searchEngine,
                                bookmarks = state.bookmarks,
                                hasIncognitoTabs = state.incognitoTabs.isNotEmpty(),
                                onToggleAdBlock = viewModel::setAdBlockEnabled,
                                onOpenShield = { viewModel.openSheet(ActiveSheet.SHIELD) },
                                onOpenOmnibox = {
                                    viewModel.focusSplitTab(targetTab.id)
                                    viewModel.openOmniboxEditor()
                                },
                                onOpenUrl = { url ->
                                    viewModel.focusSplitTab(targetTab.id)
                                    viewModel.navigateActiveTab(url)
                                },
                                onOpenNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
                                onWipeIncognito = { viewModel.wipeAllIncognitoTabs() },
                                onOpenBookmarks = { viewModel.openSheet(ActiveSheet.BOOKMARKS) },
                                onOpenHistory = { viewModel.openSheet(ActiveSheet.HISTORY) },
                                onOpenAddBookmark = { viewModel.openSheet(ActiveSheet.ADD_BOOKMARK) },
                                onEditBookmark = viewModel::startEditBookmark
                            )
                        } else {
                            BrowserWebViewSurface(
                                tab = targetTab,
                                pool = webViewPool
                            )
                        }
                    }

                    val partnerTab = state.splitPartnerTab
                    if (partnerTab != null && !isInPipMode) {
                        SplitViewContainer(
                            activeTab = activeTab,
                            partnerTab = partnerTab,
                            primaryIsFirst = state.splitPrimaryIsFirst,
                            splitRatio = state.splitRatio,
                            orientation = state.splitOrientation,
                            onRatioChange = viewModel::setSplitRatio,
                            onFocusTab = viewModel::focusSplitTab,
                            onSwapPanes = viewModel::swapSplitPanes,
                            onCycleOrientation = viewModel::cycleSplitOrientation,
                            onReloadTab = { tabId -> webViewPool.reload(tabId) },
                            onCloseSplit = viewModel::closeSplitView
                        ) { paneTab, _ ->
                            renderTabContent(paneTab)
                        }
                    } else {
                        renderTabContent(activeTab)
                        if (!activeTab.isNewTab && pullProgress > 0.05f && !isInPipMode) {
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

                    // Draggable & resizable in-app floating mini-browser window
                    val floatTab = state.floatingTab
                    if (floatTab != null && !isInPipMode && !state.isOmniboxEditing && customVideoView == null) {
                        FloatingBrowserWindow(
                            tab = floatTab,
                            isMinimized = state.isFloatingMinimized,
                            widthDp = state.floatingWidthDp,
                            heightDp = state.floatingHeightDp,
                            offsetXDp = state.floatingOffsetXDp,
                            offsetYDp = state.floatingOffsetYDp,
                            onBoundsChange = viewModel::updateFloatingBounds,
                            onToggleMinimize = viewModel::setFloatingMinimized,
                            onMaximize = viewModel::maximizeFloatingWindow,
                            onBack = { webViewPool.goBack(floatTab.id) },
                            onReload = { webViewPool.reload(floatTab.id) },
                            onClose = viewModel::closeFloatingWindow
                        ) {
                            if (floatTab.isNewTab) {
                                StartPage(
                                    isIncognito = floatTab.isIncognito,
                                    adBlockEnabled = state.privacySettings.adBlockEnabled,
                                    adsBlockedCount = state.stats.totalAdsBlocked,
                                    trackersBlockedCount = state.stats.totalTrackersBlocked,
                                    searchEngine = state.privacySettings.searchEngine,
                                    bookmarks = state.bookmarks,
                                    hasIncognitoTabs = state.incognitoTabs.isNotEmpty(),
                                    onToggleAdBlock = viewModel::setAdBlockEnabled,
                                    onOpenShield = { viewModel.openSheet(ActiveSheet.SHIELD) },
                                    onOpenOmnibox = {
                                        viewModel.maximizeFloatingWindow()
                                        viewModel.openOmniboxEditor()
                                    },
                                    onOpenUrl = { url -> viewModel.navigateTab(floatTab.id, url) },
                                    onOpenNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
                                    onWipeIncognito = { viewModel.wipeAllIncognitoTabs() },
                                    onOpenBookmarks = { viewModel.openSheet(ActiveSheet.BOOKMARKS) },
                                    onOpenHistory = { viewModel.openSheet(ActiveSheet.HISTORY) },
                                    onOpenAddBookmark = { viewModel.openSheet(ActiveSheet.ADD_BOOKMARK) },
                                    onEditBookmark = viewModel::startEditBookmark
                                )
                            } else {
                                BrowserWebViewSurface(
                                    tab = floatTab,
                                    pool = webViewPool
                                )
                            }
                        }
                    }

                    // Compact progress pill while a local project exports video frame-by-frame to MP4
                    androidx.compose.animation.AnimatedVisibility(
                        visible = exportState.isExporting,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 4.dp,
                            modifier = Modifier.testTag("frame_export_progress_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Ekspor MP4 • ${exportState.framesAdded} frame",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = { frameExporter.cancel() },
                                    modifier = Modifier.testTag("frame_export_cancel_button")
                                ) {
                                    Text("Batal")
                                }
                            }
                        }
                    }

                    // Separate-window floating tab recording pill (excluded from PixelCopy MP4 capture)
                    val pillPhase = when {
                        recordingState.isRecording && recordingState.isPaused -> RecorderPillPhase.PAUSED
                        recordingState.isRecording -> RecorderPillPhase.RECORDING
                        recorderCountdown != null -> RecorderPillPhase.COUNTDOWN
                        else -> RecorderPillPhase.READY
                    }
                    FloatingRecorderPopup(
                        visible = (showRecorderOverlay || recordingState.isRecording) &&
                            state.activeSheet == ActiveSheet.NONE &&
                            !state.isOmniboxEditing,
                        phase = pillPhase,
                        countdownSeconds = recorderCountdown ?: 0,
                        elapsedSeconds = recordingState.elapsedSeconds,
                        isIncognito = activeTab.isIncognito,
                        themeMode = state.privacySettings.themeMode,
                        accentColor = state.privacySettings.accentColor,
                        onStart = ::startRecordingWithCountdown,
                        onCancelCountdown = ::cancelRecorderCountdown,
                        onTogglePause = tabRecorder::togglePause,
                        onStop = tabRecorder::stop,
                        onClose = {
                            cancelRecorderCountdown()
                            showRecorderOverlay = false
                        }
                    )

                    // Discreet floating pill when toolbar auto-hides during reading
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isInPipMode && !state.isOmniboxEditing && !activeTab.isNewTab && !showToolbar,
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

            // Full-screen built-in player for Perisai recordings & MP4 exports
            val playingVideo = activePlayingVideo
            if (playingVideo != null) {
                InAppVideoPlayerOverlay(
                    video = playingVideo,
                    onShare = {
                        isExternalIntentActive = true
                        sharePerisaiRecording(context, playingVideo)
                    },
                    onClose = { activePlayingVideo = null }
                )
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

    if (showVideoExportGuide) {
        VideoExportGuideDialog(
            selectedAudioName = exportState.selectedAudioName,
            onPickAudioTrack = {
                isExternalIntentActive = true
                val launched = runCatching {
                    pickExportAudioLauncher.launch(arrayOf("audio/*"))
                }.isSuccess
                if (!launched) {
                    isExternalIntentActive = false
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Pemilih audio tidak tersedia.")
                    }
                }
            },
            onClearAudioTrack = { frameExporter.clearAudioTrack() },
            onCopySnippet = {
                copyLink(context, PERISAI_EXPORT_JS_SNIPPET)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Kode ekspor MP4 disalin.")
                }
            },
            onSaveDemoHtml = {
                showVideoExportGuide = false
                isExternalIntentActive = true
                val launched = runCatching {
                    saveDemoHtmlLauncher.launch("perisai_export_demo.html")
                }.isSuccess
                if (!launched) {
                    isExternalIntentActive = false
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Pemilih lokasi simpan tidak tersedia.")
                    }
                }
            },
            onDismiss = { showVideoExportGuide = false }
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
        ActiveSheet.SETTINGS,
        ActiveSheet.USERSCRIPTS,
        ActiveSheet.DEVTOOLS,
        ActiveSheet.RECORDINGS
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
            when (state.activeSheet) {
                ActiveSheet.TABS -> TabsSwitcherSheet(
                    tabs = state.tabs,
                    activeTabId = state.activeTabId,
                    onSelectTab = viewModel::selectTab,
                    onCloseTab = viewModel::closeTab,
                    onNewNormalTab = { viewModel.createNewTab(isIncognito = false) },
                    onNewNormalTabInGroup = { groupName ->
                        viewModel.createNewTab(isIncognito = false, groupName = groupName)
                    },
                    onSetTabGroup = viewModel::setTabGroup,
                    onNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
                    onCloseAllNormal = viewModel::closeAllNormalTabs,
                    onWipeAllIncognito = { viewModel.wipeAllIncognitoTabs() },
                    onOpenInSplitView = viewModel::openTabInSplitView,
                    onOpenInFloatingWindow = viewModel::openTabInFloatingWindow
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
                    communityFilterStatus = communityFilterStatus,
                    communityFiltersEnabled = state.privacySettings.communityFiltersEnabled,
                    hideCookieBanners = state.privacySettings.hideCookieBanners,
                    onToggleGlobalAdBlock = viewModel::setAdBlockEnabled,
                    onToggleSiteAllowlist = viewModel::toggleCurrentSiteAllowlist,
                    onToggleCommunityFilters = viewModel::setCommunityFiltersEnabled,
                    onToggleHideCookieBanners = viewModel::setHideCookieBanners,
                    onRefreshCommunityFilters = {
                        coroutineScope.launch {
                            communityFilterManager.refreshFromNetwork()
                                .onSuccess { (ads, trackers) ->
                                    viewModel.adBlockEngine.updateCommunityRules(ads, trackers)
                                    snackbarHostState.showSnackbar(
                                        "Filter diperbarui: ${ads.size + trackers.size} domain aktif."
                                    )
                                }
                                .onFailure { err ->
                                    snackbarHostState.showSnackbar(
                                        "Gagal memperbarui filter: ${err.localizedMessage ?: "cek koneksi internet"}"
                                    )
                                }
                        }
                    },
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
                    progressMap = downloadProgressMap,
                    onOpenFolder = viewModel::openSystemDownloads,
                    onOpenFile = viewModel::openDownloadedFile,
                    onPause = viewModel::pauseDownload,
                    onResume = viewModel::resumeDownload,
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
                            onSaveImage = viewModel::downloadLongPressImage,
                            onOpenInSplitView = viewModel::openUrlInSplitView,
                            onOpenInFloatingWindow = viewModel::openUrlInFloatingWindow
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
                    onOpenLocalHtml = viewModel::openLocalHtmlPicker,
                    onOpenLocalFolder = viewModel::openLocalFolderPicker,
                    isRecordingTab = recordingState.isRecording,
                    isRecorderOpen = showRecorderOverlay,
                    onToggleRecordTab = ::toggleRecorderOverlayFromMenu,
                    onOpenRecordings = {
                        coroutineScope.launch {
                            recordingsList = loadPerisaiRecordings(context)
                        }
                        viewModel.openSheet(ActiveSheet.RECORDINGS)
                    },
                    onOpenVideoExportGuide = {
                        viewModel.closeSheet()
                        showVideoExportGuide = true
                    },
                    onOpenUserScripts = { viewModel.openSheet(ActiveSheet.USERSCRIPTS) },
                    onOpenDevTools = { viewModel.openSheet(ActiveSheet.DEVTOOLS) },
                    onOpenSettings = { viewModel.openSheet(ActiveSheet.SETTINGS) },
                    isSplitViewActive = state.isSplitViewActive,
                    isFloatingWindowActive = state.floatingTab != null,
                    isSystemFloatingActive = isSystemFloatingActive,
                    onToggleSplitView = viewModel::toggleSplitView,
                    onToggleFloatingWindow = viewModel::toggleFloatingWindow,
                    onToggleSystemFloatingWindow = {
                        if (isSystemFloatingActive) {
                            viewModel.closeSheet()
                            FloatingWindowService.stop(context)
                        } else {
                            viewModel.launchSystemFloatingWindow()
                        }
                    },
                    onEnterPipMode = viewModel::requestPipMode,
                    pageZoomPercent = state.privacySettings.pageZoomPercent,
                    onPageZoomChange = viewModel::setPageZoomPercent
                )

                ActiveSheet.USERSCRIPTS -> UserScriptsSheet(
                    scripts = state.userScripts,
                    currentUrl = activeTab.url,
                    onToggleEnabled = viewModel::toggleUserScriptEnabled,
                    onSave = viewModel::saveUserScript,
                    onDelete = viewModel::deleteUserScript,
                    onImportJson = {
                        isExternalIntentActive = true
                        val launched = runCatching {
                            importUserScriptsLauncher.launch(arrayOf("application/json", "text/plain"))
                        }.isSuccess
                        if (!launched) {
                            isExternalIntentActive = false
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Pemilih file tidak tersedia.")
                            }
                        }
                    },
                    onExportJson = {
                        isExternalIntentActive = true
                        val launched = runCatching {
                            exportUserScriptsLauncher.launch("perisai_userscripts.json")
                        }.isSuccess
                        if (!launched) {
                            isExternalIntentActive = false
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Pemilih lokasi simpan tidak tersedia.")
                            }
                        }
                    }
                )

                ActiveSheet.DEVTOOLS -> DevToolsSheet(
                    tab = activeTab,
                    consoleLogs = state.consoleLogsByTab[activeTab.id].orEmpty(),
                    networkLogs = state.networkLogsByTab[activeTab.id].orEmpty(),
                    userScripts = state.userScripts,
                    onEvaluateJs = viewModel::evaluateDevToolsJs,
                    onClearConsole = { viewModel.clearConsoleLogs(activeTab.id) },
                    onClearNetwork = { viewModel.clearNetworkLogs(activeTab.id) },
                    onReloadTab = viewModel::reloadOrStop
                )

                ActiveSheet.RECORDINGS -> RecordingsSheet(
                    recordings = recordingsList,
                    onRefresh = {
                        coroutineScope.launch {
                            recordingsList = loadPerisaiRecordings(context)
                        }
                    },
                    onPlay = { video ->
                        viewModel.closeSheet()
                        activePlayingVideo = video
                    },
                    onShare = { video ->
                        isExternalIntentActive = true
                        sharePerisaiRecording(context, video)
                    },
                    onDelete = { video ->
                        coroutineScope.launch {
                            val deleted = deletePerisaiRecording(context, video)
                            if (deleted) {
                                recordingsList = loadPerisaiRecordings(context)
                                snackbarHostState.showSnackbar("Video dihapus.")
                            } else {
                                snackbarHostState.showSnackbar("Gagal menghapus video.")
                            }
                        }
                    },
                    onOpenExportGuide = {
                        viewModel.closeSheet()
                        showVideoExportGuide = true
                    }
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
                    onCommunityFiltersChange = viewModel::setCommunityFiltersEnabled,
                    onHideCookieBannersChange = viewModel::setHideCookieBanners,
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
                    onPageZoomChange = viewModel::setPageZoomPercent,
                    onBlockSitePermissionsIncognitoChange = viewModel::setBlockSitePermissionsInIncognito,
                    onRecordResolutionChange = viewModel::setRecordResolution,
                    onRecordFpsChange = viewModel::setRecordFps,
                    onRecordMicAudioChange = viewModel::setRecordMicAudio,
                    isKeepAliveActive = isKeepAliveActive,
                    isWakeLockHeld = isWakeLockHeld,
                    onSetKeepAlive = viewModel::setKeepAlive,
                    onSetWakeLock = viewModel::setWakeLock,
                    onOpenBatterySettings = viewModel::openBatterySettings,
                    onOpenSitePermissions = { viewModel.openSheet(ActiveSheet.SITE_PERMISSIONS) },
                    onResetStats = viewModel::resetAdBlockStats,
                    onOpenExternalSettings = { isExternalIntentActive = true },
                    onMessage = { msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                    canClearSiteData = !activeTab.isNewTab && !activeTab.isLocalFile,
                    onClearSiteData = viewModel::clearActiveSiteData,
                    onPinCommandDeckWidget = {
                        val pinned = PerisaiWidgetUpdater.requestPinCommandDeck(context)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                if (pinned) "Permintaan pasang Command Deck dikirim."
                                else "Tambahkan widget lewat tekan-lama layar utama HP → Widget → Perisai."
                            )
                        }
                    },
                    onPinQuickDockWidget = {
                        val pinned = PerisaiWidgetUpdater.requestPinQuickDock(context)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                if (pinned) "Permintaan pasang Quick Dock dikirim."
                                else "Tambahkan widget lewat tekan-lama layar utama HP → Widget → Perisai."
                            )
                        }
                    }
                )

                else -> Unit
            }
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

private const val MAX_LOCAL_HTML_BYTES = 10 * 1024 * 1024

private suspend fun readLocalHtmlSafely(context: Context, uri: Uri): Pair<String, String>? =
    withContext(Dispatchers.IO) {
        runCatching {
            var displayName = "index.html"
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        val candidate = cursor.getString(nameIdx)
                        if (!candidate.isNullOrBlank()) displayName = candidate
                    }
                }
            }
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_LOCAL_HTML_BYTES) return@withContext null
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext null
            displayName to String(bytes, Charsets.UTF_8)
        }.getOrNull()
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
