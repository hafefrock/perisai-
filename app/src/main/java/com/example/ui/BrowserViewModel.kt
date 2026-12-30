package com.example.ui

import android.webkit.URLUtil
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BrowserRepository
import com.example.data.local.BookmarkEntry
import com.example.data.local.DownloadEntry
import com.example.data.local.AccentColor
import com.example.data.local.RecordResolution
import com.example.data.local.SearchEngine
import com.example.data.local.ThemeMode
import com.example.data.local.UserAgentPreset
import com.example.data.local.UserScriptEntry
import com.example.engine.AdBlockEngine
import com.example.engine.BlockCategory
import com.example.engine.LOCAL_HTML_BASE_URL
import com.example.engine.LocalProjectBundle
import com.example.engine.PERISAI_NEWTAB_URL
import com.example.engine.ResolvedNavigation
import com.example.engine.UrlSafety
import com.example.engine.UserScriptEngine
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import org.json.JSONObject
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BrowserViewModel(
    private val repository: BrowserRepository,
    val adBlockEngine: AdBlockEngine = AdBlockEngine()
) : ViewModel() {

    private val initialTab = BrowserTab()
    private val _uiState = MutableStateFlow(
        BrowserUiState(
            tabs = listOf(initialTab),
            activeTabId = initialTab.id
        )
    )
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<BrowserEffect>(extraBufferCapacity = 32)
    val effects: SharedFlow<BrowserEffect> = _effects.asSharedFlow()

    private var lastRecordedHistoryUrl: String = ""
    private var lastRecordedHistoryTime: Long = 0L
    private val incognitoSessionDownloads = MutableStateFlow<List<SessionDownloadItem>>(emptyList())
    private val downloadSavedUris = MutableStateFlow<Map<Long, String>>(emptyMap())
    private var nextIncognitoDownloadId = -1L
    private var lastClosedNormalTabs: List<BrowserTab> = emptyList()
    private var lastClosedNormalActiveId: String = ""
    private val nextConsoleLogId = AtomicLong(1L)
    private val nextNetworkLogId = AtomicLong(1L)

    // ---- Buffered logging & stats ----
    // Hot WebView callbacks (one per network request / console message / blocked resource) must not
    // each emit a full BrowserUiState. Logs live in plain buffers and are only published to the UI
    // state while the DevTools sheet is open (throttled); ad-block counters are batched.
    private val logLock = Any()
    private val consoleBuffers = HashMap<String, ArrayDeque<ConsoleLogItem>>()
    private val networkBuffers = HashMap<String, ArrayDeque<NetworkLogItem>>()
    private var devToolsPublishJob: Job? = null

    private class PendingBlocked {
        var ads = 0
        var trackers = 0
        val items = ArrayList<BlockedLogItem>()
    }

    private val pendingLock = Any()
    private val pendingBlocked = HashMap<String, PendingBlocked>()
    private var blockedFlushJob: Job? = null

    init {
        viewModelScope.launch {
            repository.history.collect { list ->
                _uiState.update { it.copy(history = list) }
            }
        }
        viewModelScope.launch {
            repository.bookmarks.collect { list ->
                _uiState.update { it.copy(bookmarks = list) }
            }
        }
        viewModelScope.launch {
            repository.filterRules.collect { rules ->
                val blocked = rules.filter { !it.isAllowlist }.map { it.domain }.toSet()
                val allowed = rules.filter { it.isAllowlist }.map { it.domain }.toSet()
                adBlockEngine.updateCustomRules(blocked, allowed)
                _uiState.update { it.copy(filterRules = rules) }
            }
        }
        viewModelScope.launch {
            repository.adBlockStats.collect { stats ->
                _uiState.update { it.copy(stats = stats) }
            }
        }
        viewModelScope.launch {
            repository.privacySettings.collect { settings ->
                adBlockEngine.setCommunityFiltersEnabled(settings.communityFiltersEnabled)
                _uiState.update { it.copy(privacySettings = settings) }
            }
        }
        viewModelScope.launch {
            repository.sitePermissions.collect { perms ->
                _uiState.update { it.copy(sitePermissions = perms) }
            }
        }
        viewModelScope.launch {
            repository.userScripts.collect { scripts ->
                _uiState.update { it.copy(userScripts = scripts) }
            }
        }
        viewModelScope.launch {
            combine(
                repository.downloads,
                incognitoSessionDownloads,
                downloadSavedUris
            ) { persisted, inc, uris ->
                val normalItems = persisted.map {
                    SessionDownloadItem(
                        id = it.id,
                        systemDownloadId = it.systemDownloadId,
                        fileName = it.fileName,
                        host = it.host,
                        url = it.url,
                        mimeType = it.mimeType,
                        sizeBytes = it.sizeBytes,
                        status = it.status,
                        isIncognito = false,
                        savedUriString = uris[it.id],
                        createdAt = it.createdAt
                    )
                }
                val incItems = inc.map { item ->
                    item.copy(savedUriString = uris[item.id] ?: item.savedUriString)
                }
                (incItems + normalItems).sortedByDescending { it.createdAt }
            }.collect { combined ->
                _uiState.update { it.copy(downloads = combined) }
            }
        }
    }

    fun openOmniboxEditor() {
        val current = _uiState.value.activeTab
        _uiState.update {
            it.copy(
                isOmniboxEditing = true,
                omniboxInput = if (current.isNewTab || current.isLocalFile) "" else current.url
            )
        }
    }

    fun updateOmniboxInput(value: String) {
        _uiState.update { it.copy(omniboxInput = value) }
    }

    fun closeOmniboxEditor() {
        _uiState.update { it.copy(isOmniboxEditing = false) }
    }

    fun submitOmnibox(rawInput: String = _uiState.value.omniboxInput) {
        val state = _uiState.value
        when (
            val resolved = UrlSafety.resolveUserInput(
                rawInput = rawInput,
                searchEngine = state.privacySettings.searchEngine,
                httpsOnly = state.privacySettings.httpsOnlyEnabled
            )
        ) {
            is ResolvedNavigation.BlockedScheme -> {
                _effects.tryEmit(
                    BrowserEffect.ShowMessage("Skema '${resolved.scheme}:' diblokir demi keamanan.")
                )
            }
            is ResolvedNavigation.AllowedUrl -> {
                navigateActiveTab(resolved.url)
            }
        }
    }

    fun navigateActiveTab(url: String) {
        navigateTab(_uiState.value.activeTab.id, url)
    }

    fun navigateTab(tabId: String, url: String) {
        if (!UrlSafety.isSafeWebUrl(url)) {
            _effects.tryEmit(BrowserEffect.ShowMessage("Alamat situs tidak aman diblokir."))
            return
        }
        val targetId = tabId.takeIf { id -> _uiState.value.tabs.any { it.id == id } } ?: return
        clearPendingBlocked(targetId)
        val settings = _uiState.value.privacySettings
        val nextHost = UrlSafety.extractHost(url)
        _uiState.update { state ->
            state.copy(
                activeSheet = ActiveSheet.NONE,
                isOmniboxEditing = false,
                tabs = state.tabs.map { tab ->
                    if (tab.id == targetId) {
                        val autoDesktop = !tab.isIncognito &&
                            url != PERISAI_NEWTAB_URL &&
                            nextHost in settings.desktopHosts
                        tab.copy(
                            url = url,
                            title = if (url == PERISAI_NEWTAB_URL) "Tab Baru" else nextHost.ifBlank { "Memuat…" },
                            isLoading = url != PERISAI_NEWTAB_URL,
                            progress = if (url == PERISAI_NEWTAB_URL) 0 else 10,
                            isDesktopMode = if (url == PERISAI_NEWTAB_URL) false else (autoDesktop || (tab.isDesktopMode && UrlSafety.extractHost(tab.url) == nextHost)),
                            adsBlocked = 0,
                            trackersBlocked = 0,
                            recentBlockedHosts = emptyList(),
                            loadRequestVersion = tab.loadRequestVersion + 1,
                            localHtmlUri = null,
                            localHtmlTitle = null,
                            localProjectTreeUri = null
                        )
                    } else tab
                }
            )
        }
        if (url != PERISAI_NEWTAB_URL) {
            _effects.tryEmit(BrowserEffect.WebLoadUrl(targetId, url))
        } else {
            _effects.tryEmit(BrowserEffect.WebStop(targetId))
        }
    }

    fun openLocalHtmlPicker() {
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE, isOmniboxEditing = false) }
        _effects.tryEmit(BrowserEffect.OpenLocalHtmlPicker)
    }

    fun onLocalHtmlLoaded(targetTabId: String?, uriString: String, fileName: String, html: String) {
        val tabId = targetTabId?.takeIf { id -> _uiState.value.tabs.any { it.id == id } }
            ?: _uiState.value.activeTab.id
        val cleanTitle = fileName.trim().ifBlank { "index.html" }
        _uiState.update { state ->
            state.copy(
                activeSheet = ActiveSheet.NONE,
                isOmniboxEditing = false,
                isReaderModeOpen = false,
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            url = LOCAL_HTML_BASE_URL,
                            title = cleanTitle,
                            isLoading = true,
                            progress = 20,
                            adsBlocked = 0,
                            trackersBlocked = 0,
                            recentBlockedHosts = emptyList(),
                            loadRequestVersion = tab.loadRequestVersion + 1,
                            localHtmlUri = uriString,
                            localHtmlTitle = cleanTitle,
                            localProjectTreeUri = null
                        )
                    } else tab
                }
            )
        }
        _effects.tryEmit(BrowserEffect.LoadLocalHtmlContent(tabId, html, LOCAL_HTML_BASE_URL))
    }

    fun openLocalFolderPicker() {
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE, isOmniboxEditing = false) }
        _effects.tryEmit(BrowserEffect.OpenLocalFolderPicker)
    }

    fun onLocalProjectLoaded(targetTabId: String?, bundle: LocalProjectBundle, targetUrl: String?) {
        val tabId = targetTabId?.takeIf { id -> _uiState.value.tabs.any { it.id == id } }
            ?: _uiState.value.activeTab.id
        val encodedEntry = bundle.entryPath.split('/').joinToString("/") { android.net.Uri.encode(it) }
        val entryUrl = targetUrl?.takeIf { UrlSafety.isLocalHtmlUri(it) }
            ?: (LOCAL_HTML_BASE_URL + encodedEntry)
        val cleanTitle = bundle.folderName.ifBlank { bundle.entryPath }
        _uiState.update { state ->
            state.copy(
                activeSheet = ActiveSheet.NONE,
                isOmniboxEditing = false,
                isReaderModeOpen = false,
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            url = entryUrl,
                            title = cleanTitle,
                            isLoading = true,
                            progress = 20,
                            adsBlocked = 0,
                            trackersBlocked = 0,
                            recentBlockedHosts = emptyList(),
                            loadRequestVersion = tab.loadRequestVersion + 1,
                            localHtmlUri = null,
                            localHtmlTitle = cleanTitle,
                            localProjectTreeUri = bundle.treeUri.toString()
                        )
                    } else tab
                }
            )
        }
        _effects.tryEmit(BrowserEffect.LoadLocalProject(tabId, bundle, entryUrl))
    }

    fun goHome() {
        navigateActiveTab(PERISAI_NEWTAB_URL)
    }

    fun goBack() {
        val active = _uiState.value.activeTab
        if (active.canGoBack) {
            _effects.tryEmit(BrowserEffect.WebGoBack(active.id))
        } else if (!active.isNewTab) {
            goHome()
        }
    }

    fun goForward() {
        val active = _uiState.value.activeTab
        if (active.canGoForward) {
            _effects.tryEmit(BrowserEffect.WebGoForward(active.id))
        }
    }

    fun reloadOrStop() {
        val active = _uiState.value.activeTab
        if (active.isNewTab) return
        if (active.isLoading) {
            _effects.tryEmit(BrowserEffect.WebStop(active.id))
        } else if (active.localProjectTreeUri != null) {
            _effects.tryEmit(
                BrowserEffect.ReloadLocalProjectTree(active.id, active.localProjectTreeUri, active.url)
            )
        } else if (active.localHtmlUri != null) {
            _effects.tryEmit(BrowserEffect.ReloadLocalHtmlUri(active.id, active.localHtmlUri))
        } else {
            _effects.tryEmit(BrowserEffect.WebReload(active.id))
        }
    }

    fun createNewTab(
        isIncognito: Boolean,
        initialUrl: String = PERISAI_NEWTAB_URL,
        groupName: String = "Umum"
    ) {
        val safeUrl = if (initialUrl != PERISAI_NEWTAB_URL && !UrlSafety.isSafeWebUrl(initialUrl)) {
            PERISAI_NEWTAB_URL
        } else {
            initialUrl
        }
        val validGroup = if (!isIncognito && groupName in TAB_WORKSPACES) groupName else "Umum"
        val newTab = BrowserTab(
            url = safeUrl,
            title = when {
                safeUrl != PERISAI_NEWTAB_URL -> UrlSafety.extractHost(safeUrl).ifBlank { "Memuat…" }
                isIncognito -> "Tab Incognito"
                else -> "Tab Baru"
            },
            isIncognito = isIncognito,
            isLoading = safeUrl != PERISAI_NEWTAB_URL,
            progress = if (safeUrl != PERISAI_NEWTAB_URL) 10 else 0,
            groupName = validGroup
        )
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs + newTab,
                activeTabId = newTab.id,
                activeSheet = ActiveSheet.NONE,
                isOmniboxEditing = false,
                isReaderModeOpen = false,
                longPressContext = null
            )
        }
        if (isIncognito) {
            _effects.tryEmit(
                BrowserEffect.ShowMessage("Mode Incognito aktif.")
            )
        }
    }

    fun setTabGroup(tabId: String, groupName: String) {
        if (groupName !in TAB_WORKSPACES) return
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId && !tab.isIncognito) tab.copy(groupName = groupName) else tab
                }
            )
        }
    }

    fun openExternalUrl(rawUrl: String) {
        if (!UrlSafety.isSafeWebUrl(rawUrl) || rawUrl == PERISAI_NEWTAB_URL) return
        val state = _uiState.value
        val active = state.activeTab
        // If user is currently on an empty normal StartPage, reuse it; otherwise open a fresh normal tab
        if (!active.isIncognito && active.isNewTab) {
            navigateActiveTab(rawUrl)
        } else {
            createNewTab(isIncognito = false, initialUrl = rawUrl)
        }
    }

    fun selectTab(tabId: String) {
        if (_uiState.value.tabs.none { it.id == tabId }) return
        _uiState.update { state ->
            val clearSplit = state.splitPartnerTabId == tabId
            val nextFloating = if (state.floatingTabId == tabId) null else state.floatingTabId
            state.copy(
                activeTabId = tabId,
                splitPartnerTabId = if (clearSplit) state.activeTabId.takeIf { it != tabId } else state.splitPartnerTabId,
                floatingTabId = nextFloating,
                activeSheet = ActiveSheet.NONE,
                isOmniboxEditing = false
            )
        }
    }

    fun closeTab(tabId: String) {
        val state = _uiState.value
        val target = state.tabs.firstOrNull { it.id == tabId } ?: return
        clearTabLogs(tabId)
        val remaining = state.tabs.filterNot { it.id == tabId }

        val wasLastIncognito = target.isIncognito && remaining.none { it.isIncognito }

        if (remaining.isEmpty()) {
            val replacement = BrowserTab(isIncognito = false)
            _uiState.update {
                it.copy(
                    tabs = listOf(replacement),
                    activeTabId = replacement.id,
                    incognitoAdsBlockedSession = if (wasLastIncognito) 0 else it.incognitoAdsBlockedSession,
                    incognitoTrackersBlockedSession = if (wasLastIncognito) 0 else it.incognitoTrackersBlockedSession
                )
            }
        } else {
            val nextActive = if (state.activeTabId == tabId) {
                remaining.last().id
            } else {
                state.activeTabId
            }
            _uiState.update {
                it.copy(
                    tabs = remaining,
                    activeTabId = nextActive,
                    splitPartnerTabId = it.splitPartnerTabId?.takeIf { id -> id != tabId && id != nextActive && remaining.any { t -> t.id == id } },
                    floatingTabId = it.floatingTabId?.takeIf { id -> id != tabId && remaining.any { t -> t.id == id } },
                    incognitoAdsBlockedSession = if (wasLastIncognito) 0 else it.incognitoAdsBlockedSession,
                    incognitoTrackersBlockedSession = if (wasLastIncognito) 0 else it.incognitoTrackersBlockedSession
                )
            }
        }

        if (wasLastIncognito) {
            clearIncognitoDownloads()
            _effects.tryEmit(BrowserEffect.WipeIncognitoStorage(listOf(tabId)))
            _effects.tryEmit(BrowserEffect.ShowMessage("Sesi Incognito telah dihapus."))
        } else {
            _effects.tryEmit(BrowserEffect.DestroyWebView(tabId))
            if (!target.isIncognito && !target.isNewTab) {
                lastClosedNormalTabs = listOf(target.copy(isLoading = false, progress = 0))
                lastClosedNormalActiveId = target.id
                _effects.tryEmit(BrowserEffect.ShowUndoCloseTab(1))
            }
        }
    }

    fun closeAllNormalTabs() {
        val state = _uiState.value
        val normalTabs = state.normalTabs
        if (normalTabs.isEmpty()) return
        normalTabs.forEach { clearTabLogs(it.id) }

        val restorable = normalTabs.filterNot { it.isNewTab }.map { it.copy(isLoading = false, progress = 0) }
        if (restorable.isNotEmpty()) {
            lastClosedNormalTabs = restorable
            lastClosedNormalActiveId = state.activeTabId.takeIf { id -> restorable.any { it.id == id } }
                ?: restorable.last().id
        }

        val incognitoRemaining = state.incognitoTabs
        val finalTabs = incognitoRemaining.ifEmpty { listOf(BrowserTab(isIncognito = false)) }
        val nextActiveId = if (finalTabs.any { it.id == state.activeTabId }) {
            state.activeTabId
        } else {
            finalTabs.last().id
        }

        _uiState.update {
            it.copy(
                tabs = finalTabs,
                activeTabId = nextActiveId,
                splitPartnerTabId = it.splitPartnerTabId?.takeIf { id -> id != nextActiveId && finalTabs.any { t -> t.id == id } },
                floatingTabId = it.floatingTabId?.takeIf { id -> finalTabs.any { t -> t.id == id } },
                activeSheet = ActiveSheet.NONE,
                isReaderModeOpen = false
            )
        }
        normalTabs.forEach { _effects.tryEmit(BrowserEffect.DestroyWebView(it.id)) }
        if (restorable.isNotEmpty()) {
            _effects.tryEmit(BrowserEffect.ShowUndoCloseTab(restorable.size))
        }
    }

    fun undoCloseTab() {
        val toRestore = lastClosedNormalTabs
        if (toRestore.isEmpty()) return
        val preferredActive = lastClosedNormalActiveId
        lastClosedNormalTabs = emptyList()
        lastClosedNormalActiveId = ""

        _uiState.update { state ->
            // Replace a single empty default StartPage tab if it was just created as a placeholder
            val baseTabs = if (state.tabs.size == 1 && !state.tabs.first().isIncognito && state.tabs.first().isNewTab) {
                emptyList()
            } else {
                state.tabs
            }
            val merged = baseTabs + toRestore.filterNot { r -> baseTabs.any { it.id == r.id } }
            val nextActive = merged.firstOrNull { it.id == preferredActive }?.id ?: toRestore.last().id
            state.copy(
                tabs = merged,
                activeTabId = nextActive,
                activeSheet = ActiveSheet.NONE,
                isOmniboxEditing = false
            )
        }
    }

    fun wipeAllIncognitoTabs(reasonMessage: String = "Semua tab, cookie, & cache Incognito berhasil dihapus.") {
        val state = _uiState.value
        val incognitoIds = state.tabs.filter { it.isIncognito }.map { it.id }
        if (incognitoIds.isEmpty()) return
        incognitoIds.forEach { clearTabLogs(it) }

        val normalRemaining = state.tabs.filterNot { it.isIncognito }
        val finalTabs = normalRemaining.ifEmpty { listOf(BrowserTab(isIncognito = false)) }
        val nextActiveId = if (finalTabs.any { it.id == state.activeTabId }) {
            state.activeTabId
        } else {
            finalTabs.last().id
        }

        _uiState.update {
            it.copy(
                tabs = finalTabs,
                activeTabId = nextActiveId,
                splitPartnerTabId = it.splitPartnerTabId?.takeIf { id -> id != nextActiveId && finalTabs.any { t -> t.id == id } },
                floatingTabId = it.floatingTabId?.takeIf { id -> finalTabs.any { t -> t.id == id } },
                activeSheet = if (it.activeSheet == ActiveSheet.TABS) ActiveSheet.TABS else ActiveSheet.NONE,
                incognitoAdsBlockedSession = 0,
                incognitoTrackersBlockedSession = 0
            )
        }
        clearIncognitoDownloads()
        _effects.tryEmit(BrowserEffect.WipeIncognitoStorage(incognitoIds))
        _effects.tryEmit(BrowserEffect.ShowMessage(reasonMessage))
    }

    fun onAppBackgrounded(skipFullWipe: Boolean = false, keepAliveActive: Boolean = false) {
        // Persist any batched ad-block counters before the app goes to background
        flushBlocked()
        if (keepAliveActive) return
        val state = _uiState.value
        if (state.privacySettings.autoWipeOnExit && !skipFullWipe) {
            val allTabIds = state.tabs.map { it.id }
            allTabIds.forEach { clearTabLogs(it) }
            val freshTab = BrowserTab(isIncognito = false)
            lastClosedNormalTabs = emptyList()
            lastClosedNormalActiveId = ""
            incognitoSessionDownloads.value = emptyList()
            _uiState.update {
                it.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.id,
                    splitPartnerTabId = null,
                    floatingTabId = null,
                    isFloatingMinimized = false,
                    activeSheet = ActiveSheet.NONE,
                    isOmniboxEditing = false,
                    isReaderModeOpen = false,
                    readerArticle = null,
                    incognitoAdsBlockedSession = 0,
                    incognitoTrackersBlockedSession = 0
                )
            }
            viewModelScope.launch {
                repository.clearAllHistory()
                repository.clearAllDownloads()
            }
            _effects.tryEmit(BrowserEffect.WipeAllBrowserData(allTabIds))
        } else if (state.privacySettings.autoWipeIncognitoOnExit && state.incognitoTabs.isNotEmpty() && !skipFullWipe) {
            wipeAllIncognitoTabs("Incognito otomatis dibersihkan saat keluar aplikasi.")
        }
    }

    fun onLongPress(context: LongPressContext) {
        val safeLink = context.linkUrl?.takeIf { UrlSafety.isSafeWebUrl(it) }
        val safeImage = context.imageUrl?.takeIf { UrlSafety.isSafeWebUrl(it) }
        if (safeLink == null && safeImage == null) return
        _uiState.update {
            it.copy(
                longPressContext = LongPressContext(
                    linkUrl = safeLink,
                    imageUrl = safeImage,
                    isIncognito = context.isIncognito
                ),
                activeSheet = ActiveSheet.LONG_PRESS
            )
        }
    }

    fun openLongPressInNewTab(url: String, incognito: Boolean) {
        if (!UrlSafety.isSafeWebUrl(url)) return
        createNewTab(isIncognito = incognito, initialUrl = url)
    }

    // ---- In-App Split View ----

    fun toggleSplitView() {
        val state = _uiState.value
        if (state.isSplitViewActive) {
            closeSplitView()
            return
        }
        val active = state.activeTab
        val existingOther = state.tabs.firstOrNull {
            it.id != active.id && it.id != state.floatingTabId && !it.isNewTab
        } ?: state.tabs.firstOrNull { it.id != active.id && it.id != state.floatingTabId }

        if (existingOther != null) {
            _uiState.update {
                it.copy(
                    splitPartnerTabId = existingOther.id,
                    splitPrimaryIsFirst = true,
                    activeSheet = ActiveSheet.NONE,
                    isOmniboxEditing = false
                )
            }
        } else {
            val newPartner = BrowserTab(
                isIncognito = active.isIncognito,
                title = if (active.isIncognito) "Tab Incognito" else "Tab Baru",
                groupName = active.groupName
            )
            _uiState.update {
                it.copy(
                    tabs = it.tabs + newPartner,
                    splitPartnerTabId = newPartner.id,
                    splitPrimaryIsFirst = true,
                    activeSheet = ActiveSheet.NONE,
                    isOmniboxEditing = false
                )
            }
        }
    }

    fun openTabInSplitView(tabId: String) {
        val state = _uiState.value
        val target = state.tabs.firstOrNull { it.id == tabId } ?: return
        if (target.id == state.activeTab.id) {
            toggleSplitView()
            return
        }
        _uiState.update {
            it.copy(
                splitPartnerTabId = target.id,
                floatingTabId = if (it.floatingTabId == target.id) null else it.floatingTabId,
                splitPrimaryIsFirst = true,
                activeSheet = ActiveSheet.NONE,
                isOmniboxEditing = false
            )
        }
    }

    fun openUrlInSplitView(url: String, isIncognito: Boolean) {
        if (!UrlSafety.isSafeWebUrl(url)) return
        val newTab = BrowserTab(
            url = url,
            title = UrlSafety.extractHost(url).ifBlank { "Memuat…" },
            isIncognito = isIncognito,
            isLoading = true,
            progress = 10
        )
        _uiState.update {
            it.copy(
                tabs = it.tabs + newTab,
                splitPartnerTabId = newTab.id,
                splitPrimaryIsFirst = true,
                activeSheet = ActiveSheet.NONE,
                longPressContext = null,
                isOmniboxEditing = false
            )
        }
        _effects.tryEmit(BrowserEffect.ShowMessage("Dibuka di Split View."))
    }

    fun focusSplitTab(tabId: String) {
        val state = _uiState.value
        val partnerId = state.splitPartnerTabId ?: return
        if (tabId == state.activeTabId || tabId != partnerId) return
        _uiState.update {
            it.copy(
                activeTabId = partnerId,
                splitPartnerTabId = state.activeTabId,
                splitPrimaryIsFirst = !state.splitPrimaryIsFirst
            )
        }
    }

    fun swapSplitPanes() {
        _uiState.update { state ->
            if (!state.isSplitViewActive) state
            else state.copy(splitPrimaryIsFirst = !state.splitPrimaryIsFirst)
        }
    }

    fun setSplitRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0.25f, 0.75f)
        _uiState.update { it.copy(splitRatio = clamped) }
    }

    fun cycleSplitOrientation() {
        _uiState.update { state ->
            val next = when (state.splitOrientation) {
                SplitOrientation.AUTO -> SplitOrientation.VERTICAL
                SplitOrientation.VERTICAL -> SplitOrientation.HORIZONTAL
                SplitOrientation.HORIZONTAL -> SplitOrientation.AUTO
            }
            state.copy(splitOrientation = next)
        }
    }

    fun closeSplitView() {
        _uiState.update { it.copy(splitPartnerTabId = null, splitPrimaryIsFirst = true) }
    }

    // ---- In-App Floating Mini-Browser Window ----

    fun toggleFloatingWindow() {
        val state = _uiState.value
        if (state.floatingTab != null) {
            closeFloatingWindow()
            return
        }
        val active = state.activeTab
        val existingOther = state.tabs.firstOrNull {
            it.id != active.id && it.id != state.splitPartnerTabId
        }
        if (existingOther != null && !active.isNewTab) {
            openTabInFloatingWindow(existingOther.id)
        } else {
            val floatTab = BrowserTab(
                url = if (active.isNewTab) PERISAI_NEWTAB_URL else active.url,
                title = if (active.isNewTab) "Jendela Mini" else active.title,
                isIncognito = active.isIncognito,
                isLoading = !active.isNewTab,
                progress = if (active.isNewTab) 0 else 10,
                groupName = active.groupName
            )
            _uiState.update {
                it.copy(
                    tabs = it.tabs + floatTab,
                    floatingTabId = floatTab.id,
                    isFloatingMinimized = false,
                    activeSheet = ActiveSheet.NONE,
                    isOmniboxEditing = false
                )
            }
        }
    }

    fun openTabInFloatingWindow(tabId: String) {
        val state = _uiState.value
        if (state.tabs.none { it.id == tabId }) return
        _uiState.update { current ->
            val nextActive = if (current.activeTabId == tabId) {
                current.tabs.firstOrNull { it.id != tabId }?.id ?: current.activeTabId
            } else {
                current.activeTabId
            }
            val shouldClose = nextActive == tabId
            if (shouldClose) {
                val bgTab = BrowserTab(isIncognito = current.activeTab.isIncognito)
                current.copy(
                    tabs = current.tabs + bgTab,
                    activeTabId = bgTab.id,
                    floatingTabId = tabId,
                    splitPartnerTabId = current.splitPartnerTabId?.takeIf { id -> id != tabId && id != bgTab.id },
                    isFloatingMinimized = false,
                    activeSheet = ActiveSheet.NONE,
                    isOmniboxEditing = false
                )
            } else {
                current.copy(
                    activeTabId = nextActive,
                    floatingTabId = tabId,
                    splitPartnerTabId = current.splitPartnerTabId?.takeIf { id -> id != tabId && id != nextActive },
                    isFloatingMinimized = false,
                    activeSheet = ActiveSheet.NONE,
                    isOmniboxEditing = false
                )
            }
        }
    }

    fun openUrlInFloatingWindow(url: String, isIncognito: Boolean) {
        if (!UrlSafety.isSafeWebUrl(url)) return
        val newTab = BrowserTab(
            url = url,
            title = UrlSafety.extractHost(url).ifBlank { "Memuat…" },
            isIncognito = isIncognito,
            isLoading = true,
            progress = 10
        )
        _uiState.update {
            it.copy(
                tabs = it.tabs + newTab,
                floatingTabId = newTab.id,
                isFloatingMinimized = false,
                activeSheet = ActiveSheet.NONE,
                longPressContext = null,
                isOmniboxEditing = false
            )
        }
        _effects.tryEmit(BrowserEffect.ShowMessage("Dibuka di jendela mengambang."))
    }

    fun setFloatingMinimized(minimized: Boolean) {
        _uiState.update { it.copy(isFloatingMinimized = minimized) }
    }

    fun maximizeFloatingWindow() {
        val floatId = _uiState.value.floatingTabId ?: return
        _uiState.update { state ->
            if (state.tabs.none { it.id == floatId }) {
                state.copy(floatingTabId = null, isFloatingMinimized = false)
            } else {
                state.copy(
                    activeTabId = floatId,
                    floatingTabId = null,
                    isFloatingMinimized = false,
                    splitPartnerTabId = state.splitPartnerTabId?.takeIf { it != floatId }
                )
            }
        }
    }

    fun closeFloatingWindow() {
        _uiState.update { it.copy(floatingTabId = null, isFloatingMinimized = false) }
    }

    fun updateFloatingBounds(
        widthDp: Float? = null,
        heightDp: Float? = null,
        offsetXDp: Float? = null,
        offsetYDp: Float? = null
    ) {
        _uiState.update { state ->
            state.copy(
                floatingWidthDp = widthDp ?: state.floatingWidthDp,
                floatingHeightDp = heightDp ?: state.floatingHeightDp,
                floatingOffsetXDp = offsetXDp ?: state.floatingOffsetXDp,
                floatingOffsetYDp = offsetYDp ?: state.floatingOffsetYDp
            )
        }
    }

    fun launchSystemFloatingWindow() {
        val active = _uiState.value.activeTab
        val url = if (active.isNewTab || active.isLocalFile) {
            _uiState.value.privacySettings.searchEngine.homeUrl
        } else active.url
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
        _effects.tryEmit(
            BrowserEffect.LaunchSystemFloatingWindow(
                url = url,
                title = active.title,
                isIncognito = active.isIncognito
            )
        )
    }

    fun requestPipMode() {
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
        _effects.tryEmit(BrowserEffect.EnterPipMode)
    }

    fun copyLongPressUrl(url: String) {
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE, longPressContext = null) }
        _effects.tryEmit(BrowserEffect.CopyToClipboard(url))
        _effects.tryEmit(BrowserEffect.ShowMessage("Tautan disalin."))
    }

    fun downloadLongPressImage(url: String, isIncognito: Boolean) {
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE, longPressContext = null) }
        onDownloadRequested(
            DownloadRequestPayload(
                url = url,
                userAgent = "",
                contentDisposition = "",
                mimeType = "image/*",
                contentLength = 0L,
                isIncognito = isIncognito
            )
        )
    }

    fun openSheet(sheet: ActiveSheet) {
        _uiState.update { it.copy(activeSheet = sheet, isOmniboxEditing = false) }
        // DevTools shows buffered logs: publish the current snapshot as soon as the sheet opens
        if (sheet == ActiveSheet.DEVTOOLS) publishDevToolsLogs()
    }

    fun closeSheet() {
        val active = _uiState.value.activeTab
        if (_uiState.value.activeSheet == ActiveSheet.FIND_IN_PAGE) {
            _effects.tryEmit(BrowserEffect.WebClearFind(active.id))
        }
        _uiState.update {
            it.copy(
                activeSheet = ActiveSheet.NONE,
                findQuery = "",
                longPressContext = null,
                editingBookmark = null
            )
        }
    }

    fun toggleDesktopMode() {
        val active = _uiState.value.activeTab
        val host = UrlSafety.extractHost(active.url)
        val nextDesktop = !active.isDesktopMode
        _uiState.update { state ->
            state.copy(
                activeSheet = ActiveSheet.NONE,
                tabs = state.tabs.map { tab ->
                    if (tab.id == active.id) tab.copy(isDesktopMode = nextDesktop) else tab
                }
            )
        }
        // Persist per-site desktop preference for normal tabs only (zero writes for Incognito)
        if (!active.isIncognito && !active.isNewTab && host.isNotBlank()) {
            viewModelScope.launch {
                repository.setDesktopHost(host, nextDesktop)
            }
        }
        if (!active.isNewTab) {
            _effects.tryEmit(BrowserEffect.WebReload(active.id))
        }
        _effects.tryEmit(
            BrowserEffect.ShowMessage(if (nextDesktop) "Mode Situs Desktop aktif" else "Mode Situs Mobile aktif")
        )
    }

    fun clearActiveSiteData() {
        val active = _uiState.value.activeTab
        if (active.isNewTab) return
        val host = UrlSafety.extractHost(active.url)
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
        _effects.tryEmit(BrowserEffect.WebClearSiteData(active.id, active.url))
        _effects.tryEmit(BrowserEffect.ShowMessage("Data situs $host dihapus."))
    }

    fun searchSelectedText(selectedText: String, isIncognito: Boolean) {
        val cleaned = selectedText.trim()
        if (cleaned.isEmpty()) return
        val engine = _uiState.value.privacySettings.searchEngine
        val searchUrl = engine.queryPrefix + android.net.Uri.encode(cleaned.take(200))
        createNewTab(isIncognito = isIncognito, initialUrl = searchUrl)
    }

    fun updateFindQuery(query: String) {
        val active = _uiState.value.activeTab
        _uiState.update { it.copy(findQuery = query) }
        if (query.isBlank()) {
            _effects.tryEmit(BrowserEffect.WebClearFind(active.id))
        } else {
            _effects.tryEmit(BrowserEffect.WebFindAll(active.id, query))
        }
    }

    fun findNext(forward: Boolean) {
        _effects.tryEmit(BrowserEffect.WebFindNext(_uiState.value.activeTab.id, forward))
    }

    fun shareActiveTab() {
        val active = _uiState.value.activeTab
        if (active.isNewTab) return
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
        _effects.tryEmit(BrowserEffect.ShareUrl(active.url, active.title))
    }

    fun copyActiveUrl() {
        val active = _uiState.value.activeTab
        if (active.isNewTab) return
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
        _effects.tryEmit(BrowserEffect.CopyToClipboard(active.url))
        _effects.tryEmit(BrowserEffect.ShowMessage("Tautan disalin ke papan klip."))
    }

    fun onPageStarted(tabId: String, url: String, canGoBack: Boolean, canGoForward: Boolean) {
        val currentTab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        // Ignore late callbacks from the previous page if the user already navigated to Home
        if (currentTab.isNewTab && url != PERISAI_NEWTAB_URL) return
        // New page: drop the previous page's network log and any not-yet-flushed block counters
        synchronized(logLock) { networkBuffers.remove(tabId) }
        clearPendingBlocked(tabId)
        val desktopHosts = _uiState.value.privacySettings.desktopHosts
        val isLocal = UrlSafety.isLocalHtmlUri(url)
        val nextHost = UrlSafety.extractHost(url)
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId && !(tab.isNewTab && url != PERISAI_NEWTAB_URL)) {
                        val isSavedDesktop = !tab.isIncognito && !isLocal && nextHost in desktopHosts
                        tab.copy(
                            url = url,
                            isLoading = true,
                            progress = 15,
                            canGoBack = canGoBack,
                            canGoForward = canGoForward,
                            isDesktopMode = isSavedDesktop || (tab.isDesktopMode && !isLocal && UrlSafety.extractHost(tab.url) == nextHost),
                            adsBlocked = 0,
                            trackersBlocked = 0,
                            recentBlockedHosts = emptyList(),
                            localHtmlUri = if (isLocal) tab.localHtmlUri else null,
                            localHtmlTitle = if (isLocal) tab.localHtmlTitle else null,
                            localProjectTreeUri = if (isLocal) tab.localProjectTreeUri else null
                        )
                    } else tab
                },
                networkLogsByTab = state.networkLogsByTab - tabId
            )
        }
    }

    fun onPageFinished(tabId: String, url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) {
        val currentTab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        // Ignore late finish callbacks from the previous page if the user already navigated to Home
        if (currentTab.isNewTab && url != PERISAI_NEWTAB_URL) return
        val isLocal = UrlSafety.isLocalHtmlUri(url)
        val existingLocalTitle = currentTab.localHtmlTitle
        val cleanTitle = title?.takeIf { it.isNotBlank() && it != LOCAL_HTML_BASE_URL && !it.startsWith(LOCAL_HTML_BASE_URL) }
            ?: existingLocalTitle?.takeIf { isLocal }
            ?: UrlSafety.extractHost(url).ifBlank { if (isLocal) "File Lokal" else url }
        var isIncognitoTab = false
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId && !(tab.isNewTab && url != PERISAI_NEWTAB_URL)) {
                        isIncognitoTab = tab.isIncognito
                        tab.copy(
                            url = url,
                            title = cleanTitle,
                            isLoading = false,
                            progress = 100,
                            canGoBack = canGoBack,
                            canGoForward = canGoForward,
                            localHtmlUri = if (isLocal) tab.localHtmlUri else null,
                            localHtmlTitle = if (isLocal) tab.localHtmlTitle else null,
                            localProjectTreeUri = if (isLocal) tab.localProjectTreeUri else null
                        )
                    } else tab
                }
            )
        }

        // Page is done: show the final ad-block counters right away instead of waiting for the timer
        flushBlocked()

        // Strict Incognito privacy rule: NEVER persist incognito visits or local HTML previews to Room history!
        if (!isIncognitoTab && !isLocal && UrlSafety.isSafeWebUrl(url) && url != PERISAI_NEWTAB_URL) {
            val now = System.currentTimeMillis()
            if (url != lastRecordedHistoryUrl || now - lastRecordedHistoryTime > 5_000L) {
                lastRecordedHistoryUrl = url
                lastRecordedHistoryTime = now
                viewModelScope.launch {
                    repository.recordVisit(cleanTitle, url, UrlSafety.extractHost(url))
                }
            }
        }
    }

    fun onPageProgress(tabId: String, progress: Int) {
        val current = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        val loading = progress < 100
        // Skip no-op and tiny progress ticks: each one would otherwise rebuild the whole UI state
        if (current.progress == progress && current.isLoading == loading) return
        if (loading && current.isLoading && abs(progress - current.progress) < 4) return
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) tab.copy(progress = progress, isLoading = progress < 100) else tab
                }
            )
        }
    }

    fun onTitleReceived(tabId: String, title: String) {
        if (title.isBlank()) return
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) tab.copy(title = title) else tab
                }
            )
        }
    }

    fun onResourceBlocked(tabId: String, host: String, category: BlockCategory) {
        if (category == BlockCategory.ALLOWED) return
        // Only count in memory here; the UI state and Room are updated once per batch (see flushBlocked)
        synchronized(pendingLock) {
            val pending = pendingBlocked.getOrPut(tabId) { PendingBlocked() }
            if (category == BlockCategory.AD) pending.ads++ else pending.trackers++
            pending.items.add(BlockedLogItem(host, category))
            if (pending.items.size > 50) pending.items.removeAt(0)
        }
        scheduleBlockedFlush()
    }

    private fun scheduleBlockedFlush() {
        if (blockedFlushJob?.isActive == true) return
        blockedFlushJob = viewModelScope.launch {
            delay(400L)
            flushBlocked()
        }
    }

    private fun clearPendingBlocked(tabId: String) {
        synchronized(pendingLock) { pendingBlocked.remove(tabId) }
    }

    private fun clearTabLogs(tabId: String) {
        synchronized(logLock) {
            consoleBuffers.remove(tabId)
            networkBuffers.remove(tabId)
        }
        clearPendingBlocked(tabId)
    }

    /**
     * Applies all pending ad-block counters in a single UI-state update and a single Room write.
     * Incognito tabs only touch the in-memory session counters (zero DB writes).
     */
    private fun flushBlocked() {
        val snapshot: Map<String, PendingBlocked> = synchronized(pendingLock) {
            if (pendingBlocked.isEmpty()) return
            val copy = HashMap(pendingBlocked)
            pendingBlocked.clear()
            copy
        }
        var persistAds = 0L
        var persistTrackers = 0L
        _uiState.update { state ->
            // The update lambda can be retried, so recompute the totals from scratch each time
            persistAds = 0L
            persistTrackers = 0L
            var incognitoAds = 0
            var incognitoTrackers = 0
            val updatedTabs = state.tabs.map { tab ->
                val pending = snapshot[tab.id] ?: return@map tab
                if (tab.isIncognito) {
                    incognitoAds += pending.ads
                    incognitoTrackers += pending.trackers
                } else {
                    persistAds += pending.ads
                    persistTrackers += pending.trackers
                }
                val mergedLog = (pending.items.asReversed() + tab.recentBlockedHosts)
                    .distinctBy { it.host }
                    .take(25)
                tab.copy(
                    adsBlocked = tab.adsBlocked + pending.ads,
                    trackersBlocked = tab.trackersBlocked + pending.trackers,
                    recentBlockedHosts = if (tab.isIncognito) emptyList() else mergedLog
                )
            }
            state.copy(
                tabs = updatedTabs,
                incognitoAdsBlockedSession = state.incognitoAdsBlockedSession + incognitoAds,
                incognitoTrackersBlockedSession = state.incognitoTrackersBlockedSession + incognitoTrackers
            )
        }
        if (persistAds > 0L || persistTrackers > 0L) {
            val ads = persistAds
            val trackers = persistTrackers
            viewModelScope.launch {
                repository.incrementStats(adsDelta = ads, trackersDelta = trackers)
            }
        }
    }

    fun toggleCurrentSiteAllowlist() {
        val active = _uiState.value.activeTab
        val host = UrlSafety.extractHost(active.url)
        if (host.isBlank()) return
        val currentlyAllowed = adBlockEngine.isSiteAllowlisted(host)
        viewModelScope.launch {
            if (currentlyAllowed) {
                repository.deleteFilterRule(host)
                _effects.tryEmit(BrowserEffect.ShowMessage("Perisai diaktifkan kembali untuk $host"))
            } else {
                repository.addFilterRule(host, isAllowlist = true)
                _effects.tryEmit(BrowserEffect.ShowMessage("Perisai dijeda sementara di $host"))
            }
            _effects.tryEmit(BrowserEffect.WebReload(active.id))
        }
    }

    fun addCustomFilterRule(domain: String, isAllowlist: Boolean) {
        if (!domain.contains(".")) {
            _effects.tryEmit(BrowserEffect.ShowMessage("Masukkan domain valid, contoh: ads.contoh.com"))
            return
        }
        viewModelScope.launch {
            repository.addFilterRule(domain, isAllowlist)
            _effects.tryEmit(
                BrowserEffect.ShowMessage(
                    if (isAllowlist) "Domain ditambahkan ke daftar pengecualian." else "Domain ditambahkan ke daftar blokir."
                )
            )
        }
    }

    fun deleteFilterRule(id: Long) {
        viewModelScope.launch { repository.deleteFilterRuleById(id) }
    }

    fun toggleBookmarkActiveTab() {
        val state = _uiState.value
        val active = state.activeTab
        if (active.isNewTab || active.isLocalFile) return
        val currentlySaved = state.isCurrentBookmarked
        viewModelScope.launch {
            repository.toggleBookmark(
                title = active.title,
                url = active.url,
                host = UrlSafety.extractHost(active.url),
                isCurrentlyBookmarked = currentlySaved
            )
            _effects.tryEmit(
                BrowserEffect.ShowMessage(if (currentlySaved) "Markah dihapus." else "Disimpan ke markah.")
            )
        }
    }

    fun addManualBookmark(title: String, rawUrl: String) {
        val resolved = UrlSafety.resolveUserInput(
            rawInput = rawUrl,
            searchEngine = _uiState.value.privacySettings.searchEngine,
            httpsOnly = true
        )
        if (resolved is ResolvedNavigation.AllowedUrl && resolved.url != PERISAI_NEWTAB_URL) {
            val host = UrlSafety.extractHost(resolved.url)
            viewModelScope.launch {
                repository.addBookmark(title.ifBlank { host }, resolved.url, host)
                _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
                _effects.tryEmit(BrowserEffect.ShowMessage("Pintasan ditambahkan ke layar awal."))
            }
        } else {
            _effects.tryEmit(BrowserEffect.ShowMessage("Masukkan URL situs yang valid."))
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteBookmarkById(id) }
    }

    fun startEditBookmark(bookmark: BookmarkEntry) {
        _uiState.update {
            it.copy(
                editingBookmark = bookmark,
                activeSheet = ActiveSheet.EDIT_BOOKMARK
            )
        }
    }

    fun saveEditedBookmark(id: Long, title: String, rawUrl: String) {
        val resolved = UrlSafety.resolveUserInput(
            rawInput = rawUrl,
            searchEngine = _uiState.value.privacySettings.searchEngine,
            httpsOnly = false
        )
        if (resolved is ResolvedNavigation.AllowedUrl && resolved.url != PERISAI_NEWTAB_URL) {
            val host = UrlSafety.extractHost(resolved.url)
            viewModelScope.launch {
                repository.updateBookmark(id, title.ifBlank { host }, resolved.url, host)
                _uiState.update { it.copy(activeSheet = ActiveSheet.NONE, editingBookmark = null) }
                _effects.tryEmit(BrowserEffect.ShowMessage("Pintasan diperbarui."))
            }
        } else {
            _effects.tryEmit(BrowserEffect.ShowMessage("Masukkan URL situs yang valid."))
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            _effects.tryEmit(BrowserEffect.ShowMessage("Seluruh riwayat penjelajahan telah dihapus."))
        }
    }

    fun resetAdBlockStats() {
        viewModelScope.launch {
            repository.resetStats()
            _effects.tryEmit(BrowserEffect.ShowMessage("Statistik pemblokir iklan direset."))
        }
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAdBlockEnabled(enabled)
            val active = _uiState.value.activeTab
            if (!active.isNewTab) _effects.tryEmit(BrowserEffect.WebReload(active.id))
        }
    }

    fun setCosmeticFilterEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setCosmeticFilterEnabled(enabled) }
    }

    fun setHttpsOnlyEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHttpsOnlyEnabled(enabled) }
    }

    fun setBlockPopupsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockPopupsEnabled(enabled) }
    }

    fun setBlockThirdPartyCookies(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockThirdPartyCookies(enabled) }
    }

    fun setGpcEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setGpcEnabled(enabled)
            val active = _uiState.value.activeTab
            if (!active.isNewTab) _effects.tryEmit(BrowserEffect.WebReload(active.id))
        }
    }

    fun setAutoWipeIncognitoOnExit(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoWipeIncognitoOnExit(enabled) }
    }

    fun setBlockSitePermissionsInIncognito(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockSitePermissionsInIncognito(enabled) }
    }

    fun getSavedSitePermission(host: String, type: SitePermissionType): Boolean? {
        val normalized = host.trim().lowercase().removePrefix("www.")
        return _uiState.value.sitePermissions
            .firstOrNull { it.host == normalized && it.permissionType == type.name }
            ?.allowed
    }

    fun saveSitePermissions(host: String, types: List<SitePermissionType>, allowed: Boolean, isIncognito: Boolean) {
        // Never persist permission choices made during Incognito browsing
        if (isIncognito || host.isBlank()) return
        viewModelScope.launch {
            types.forEach { type ->
                repository.setSitePermission(host, type.name, allowed)
            }
        }
    }

    fun toggleSitePermission(host: String, permissionType: String, allowed: Boolean) {
        viewModelScope.launch {
            repository.setSitePermission(host, permissionType, allowed)
        }
    }

    fun deleteSitePermission(host: String, permissionType: String) {
        viewModelScope.launch {
            repository.deleteSitePermission(host, permissionType)
        }
    }

    fun clearAllSitePermissions() {
        viewModelScope.launch {
            repository.clearAllSitePermissions()
            _effects.tryEmit(BrowserEffect.ShowMessage("Semua izin situs dihapus."))
        }
    }

    fun setAutoWipeOnExit(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoWipeOnExit(enabled) }
    }

    fun setBlockScreenshotsInIncognito(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockScreenshotsInIncognito(enabled) }
    }

    fun setAutoHideToolbarOnScroll(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoHideToolbarOnScroll(enabled) }
    }

    fun setToolbarAtTop(atTop: Boolean) {
        viewModelScope.launch { repository.setToolbarAtTop(atTop) }
    }

    fun setForceDarkWeb(enabled: Boolean) {
        viewModelScope.launch {
            repository.setForceDarkWeb(enabled)
            _effects.tryEmit(BrowserEffect.WebApplyForceDark(enabled))
        }
    }

    fun setPageZoomPercent(percent: Int) {
        val clamped = ((percent + 5) / 10 * 10).coerceIn(50, 200)
        viewModelScope.launch {
            repository.setPageZoomPercent(clamped)
            _effects.tryEmit(BrowserEffect.WebApplyPageZoom(clamped))
        }
    }

    fun setUserAgentPreset(preset: UserAgentPreset) {
        viewModelScope.launch {
            repository.setUserAgentPreset(preset)
            val active = _uiState.value.activeTab
            if (!active.isNewTab) _effects.tryEmit(BrowserEffect.WebReload(active.id))
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setAccentColor(accent: AccentColor) {
        viewModelScope.launch { repository.setAccentColor(accent) }
    }

    fun setSearchEngine(engine: SearchEngine) {
        viewModelScope.launch { repository.setSearchEngine(engine) }
    }

    fun setRecordResolution(resolution: RecordResolution) {
        viewModelScope.launch { repository.setRecordResolution(resolution) }
    }

    fun setRecordFps(fps: Int) {
        viewModelScope.launch { repository.setRecordFps(fps) }
    }

    fun setRecordMicAudio(enabled: Boolean) {
        viewModelScope.launch { repository.setRecordMicAudio(enabled) }
    }

    fun setCommunityFiltersEnabled(enabled: Boolean) {
        adBlockEngine.setCommunityFiltersEnabled(enabled)
        viewModelScope.launch {
            repository.setCommunityFiltersEnabled(enabled)
            val active = _uiState.value.activeTab
            if (!active.isNewTab) _effects.tryEmit(BrowserEffect.WebReload(active.id))
        }
    }

    fun setHideCookieBanners(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHideCookieBanners(enabled)
            val active = _uiState.value.activeTab
            if (!active.isNewTab) _effects.tryEmit(BrowserEffect.WebReload(active.id))
        }
    }

    fun saveUserScript(
        id: Long,
        name: String,
        hostPattern: String,
        scriptType: String,
        code: String,
        enabled: Boolean
    ) {
        val cleanCode = code.trim()
        if (cleanCode.isEmpty()) {
            _effects.tryEmit(BrowserEffect.ShowMessage("Kode skrip tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            repository.upsertUserScript(
                UserScriptEntry(
                    id = id,
                    name = name.trim().ifBlank { "Skrip Baru" },
                    hostPattern = hostPattern.trim().ifBlank { "*" },
                    scriptType = if (scriptType.equals("CSS", ignoreCase = true)) "CSS" else "JS",
                    code = cleanCode,
                    enabled = enabled
                )
            )
            _uiState.update { it.copy(editingUserScript = null) }
            _effects.tryEmit(BrowserEffect.ShowMessage("Userscript disimpan. Muat ulang halaman untuk menerapkan."))
        }
    }

    fun toggleUserScriptEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { repository.setUserScriptEnabled(id, enabled) }
    }

    fun deleteUserScript(id: Long) {
        viewModelScope.launch {
            repository.deleteUserScript(id)
            _effects.tryEmit(BrowserEffect.ShowMessage("Userscript dihapus."))
        }
    }

    fun importUserScriptsJson(rawJson: String) {
        UserScriptEngine.importFromJson(rawJson)
            .onSuccess { list ->
                if (list.isEmpty()) {
                    _effects.tryEmit(BrowserEffect.ShowMessage("File JSON tidak berisi skrip valid."))
                } else {
                    viewModelScope.launch {
                        repository.importUserScripts(list)
                        _effects.tryEmit(BrowserEffect.ShowMessage("${list.size} userscript berhasil diimpor."))
                    }
                }
            }
            .onFailure {
                _effects.tryEmit(BrowserEffect.ShowMessage("Gagal membaca file JSON userscript."))
            }
    }

    fun exportUserScriptsJson(): String = UserScriptEngine.exportToJson(_uiState.value.userScripts)

    fun onConsoleMessage(tabId: String, level: String, message: String, source: String) {
        val trimmed = message.take(1500)
        val item = ConsoleLogItem(
            id = nextConsoleLogId.getAndIncrement(),
            level = level,
            message = trimmed,
            source = source.take(120)
        )
        // Buffer only; the UI state is updated while DevTools is open (see scheduleDevToolsPublish)
        synchronized(logLock) {
            val buffer = consoleBuffers.getOrPut(tabId) { ArrayDeque() }
            buffer.addLast(item)
            while (buffer.size > 150) buffer.removeFirst()
        }
        scheduleDevToolsPublish()
    }

    fun clearConsoleLogs(tabId: String) {
        synchronized(logLock) { consoleBuffers.remove(tabId) }
        _uiState.update { state ->
            state.copy(consoleLogsByTab = state.consoleLogsByTab - tabId)
        }
    }

    fun onNetworkRequest(tabId: String, url: String, status: String) {
        if (url.isBlank() || url.startsWith("data:")) return
        val uri = runCatching { android.net.Uri.parse(url) }.getOrNull()
        val host = uri?.host.orEmpty().removePrefix("www.").ifBlank { "lokal" }
        val path = buildString {
            append(uri?.encodedPath?.ifBlank { "/" } ?: "/")
            val q = uri?.encodedQuery
            if (!q.isNullOrBlank()) append("?").append(q.take(60))
        }
        val item = NetworkLogItem(
            id = nextNetworkLogId.getAndIncrement(),
            url = url,
            host = host,
            path = path,
            status = status
        )
        // Buffer only; newest first, capped at 120 entries per tab
        synchronized(logLock) {
            val buffer = networkBuffers.getOrPut(tabId) { ArrayDeque() }
            buffer.addFirst(item)
            while (buffer.size > 120) buffer.removeLast()
        }
        scheduleDevToolsPublish()
    }

    fun clearNetworkLogs(tabId: String) {
        synchronized(logLock) { networkBuffers.remove(tabId) }
        _uiState.update { state ->
            state.copy(networkLogsByTab = state.networkLogsByTab - tabId)
        }
    }

    /** Throttled: publishes buffered logs to the UI state only while the DevTools sheet is open. */
    private fun scheduleDevToolsPublish() {
        if (_uiState.value.activeSheet != ActiveSheet.DEVTOOLS) return
        if (devToolsPublishJob?.isActive == true) return
        devToolsPublishJob = viewModelScope.launch {
            delay(300L)
            if (_uiState.value.activeSheet == ActiveSheet.DEVTOOLS) {
                publishDevToolsLogs()
            }
        }
    }

    private fun publishDevToolsLogs() {
        val (consoleSnapshot, networkSnapshot) = synchronized(logLock) {
            Pair(
                consoleBuffers.mapValues { it.value.toList() },
                networkBuffers.mapValues { it.value.toList() }
            )
        }
        _uiState.update {
            it.copy(
                consoleLogsByTab = consoleSnapshot,
                networkLogsByTab = networkSnapshot
            )
        }
    }

    fun evaluateDevToolsJs(code: String) {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return
        val active = _uiState.value.activeTab
        if (active.isNewTab) {
            _effects.tryEmit(BrowserEffect.ShowMessage("Buka halaman web atau file lokal terlebih dahulu."))
            return
        }
        onConsoleMessage(active.id, "CMD", "> $trimmed", "DevTools")
        _effects.tryEmit(BrowserEffect.WebEvaluateJs(active.id, trimmed))
    }

    fun switchAdjacentTab(next: Boolean) {
        val state = _uiState.value
        val active = state.activeTab
        val group = if (active.isIncognito) state.incognitoTabs else state.normalTabs
        if (group.size <= 1) return
        val currentIndex = group.indexOfFirst { it.id == active.id }
        if (currentIndex < 0) return
        val targetIndex = if (next) {
            (currentIndex + 1) % group.size
        } else {
            (currentIndex - 1 + group.size) % group.size
        }
        val targetTab = group[targetIndex]
        _uiState.update {
            it.copy(
                activeTabId = targetTab.id,
                isReaderModeOpen = false,
                readerArticle = null
            )
        }
    }

    fun openReaderMode() {
        val active = _uiState.value.activeTab
        if (active.isNewTab) return
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
        _effects.tryEmit(BrowserEffect.WebExtractReader(active.id))
    }

    fun onReaderExtracted(rawJson: String?) {
        if (rawJson.isNullOrBlank() || rawJson == "null") {
            _effects.tryEmit(BrowserEffect.ShowMessage("Artikel tidak ditemukan."))
            return
        }
        runCatching {
            val obj = JSONObject(rawJson)
            val title = obj.optString("title").trim()
            val byline = obj.optString("byline").trim()
            val readingMinutes = obj.optInt("readingMinutes", 1).coerceAtLeast(1)
            val blocksJson = obj.optJSONArray("blocks")
            val blocks = mutableListOf<ReaderBlock>()
            if (blocksJson != null) {
                for (i in 0 until blocksJson.length()) {
                    val b = blocksJson.optJSONObject(i) ?: continue
                    val type = b.optString("type", "p")
                    val text = b.optString("text").trim()
                    when (type) {
                        "img" -> {
                            val imgUrl = b.optString("imageUrl").trim()
                            if (imgUrl.startsWith("http://") || imgUrl.startsWith("https://")) {
                                blocks.add(ReaderBlock(type = "img", text = text, imageUrl = imgUrl))
                            }
                        }
                        "table" -> {
                            val rowsJson = b.optJSONArray("rows")
                            val rows = mutableListOf<List<String>>()
                            if (rowsJson != null) {
                                for (r in 0 until rowsJson.length()) {
                                    val rowArr = rowsJson.optJSONArray(r) ?: continue
                                    val row = mutableListOf<String>()
                                    for (c in 0 until rowArr.length()) {
                                        row.add(rowArr.optString(c).trim())
                                    }
                                    if (row.isNotEmpty()) rows.add(row)
                                }
                            }
                            if (rows.size >= 2) {
                                blocks.add(ReaderBlock(type = "table", text = "", rows = rows))
                            }
                        }
                        else -> {
                            if (text.isNotEmpty()) {
                                blocks.add(ReaderBlock(type = type, text = text))
                            }
                        }
                    }
                }
            }
            if (blocks.isEmpty()) {
                _effects.tryEmit(BrowserEffect.ShowMessage("Konten artikel tidak tersedia."))
                return
            }
            _uiState.update {
                it.copy(
                    isReaderModeOpen = true,
                    readerArticle = ReaderArticle(
                        title = title.ifBlank { it.activeTab.title },
                        byline = byline,
                        host = UrlSafety.extractHost(it.activeTab.url),
                        blocks = blocks,
                        readingMinutes = readingMinutes
                    )
                )
            }
        }.onFailure {
            _effects.tryEmit(BrowserEffect.ShowMessage("Gagal membuka mode baca."))
        }
    }

    fun closeReaderMode() {
        _uiState.update { it.copy(isReaderModeOpen = false) }
    }

    fun adjustReaderFontSize(delta: Float) {
        _uiState.update {
            it.copy(readerFontSizeSp = (it.readerFontSizeSp + delta).coerceIn(14f, 24f))
        }
    }

    fun setReaderTheme(theme: ReaderTheme) {
        _uiState.update { it.copy(readerTheme = theme) }
    }

    fun onDownloadRequested(payload: DownloadRequestPayload) {
        if (!UrlSafety.isSafeWebUrl(payload.url)) {
            _effects.tryEmit(BrowserEffect.ShowMessage("Tautan unduhan tidak aman."))
            return
        }
        val guessed = runCatching {
            URLUtil.guessFileName(payload.url, payload.contentDisposition, payload.mimeType)
        }.getOrDefault("unduhan_perisai")
        val sanitized = guessed
            .replace(Regex("[/\\\\:*?\"<>|\\p{Cntrl}]"), "_")
            .replace("..", "_")
            .trim()
            .trimStart('.')
            .take(120)
            .ifBlank { "unduhan_perisai" }
        val host = UrlSafety.extractHost(payload.url)

        if (payload.isIncognito) {
            val id = nextIncognitoDownloadId--
            incognitoSessionDownloads.update { list ->
                listOf(
                    SessionDownloadItem(
                        id = id,
                        systemDownloadId = -1L,
                        fileName = sanitized,
                        host = host,
                        url = payload.url,
                        mimeType = payload.mimeType,
                        sizeBytes = payload.contentLength.coerceAtLeast(0L),
                        status = "DOWNLOADING",
                        isIncognito = true
                    )
                ) + list
            }
            _effects.tryEmit(
                BrowserEffect.StartOkHttpDownload(
                    id = id,
                    url = payload.url,
                    fileName = sanitized,
                    mimeType = payload.mimeType,
                    userAgent = payload.userAgent,
                    isIncognito = true
                )
            )
            _effects.tryEmit(BrowserEffect.ShowMessage("Mengunduh $sanitized"))
        } else {
            viewModelScope.launch {
                val id = repository.recordDownload(
                    DownloadEntry(
                        systemDownloadId = -1L,
                        fileName = sanitized,
                        url = payload.url,
                        host = host,
                        mimeType = payload.mimeType,
                        sizeBytes = payload.contentLength.coerceAtLeast(0L),
                        status = "DOWNLOADING"
                    )
                )
                _effects.tryEmit(
                    BrowserEffect.StartOkHttpDownload(
                        id = id,
                        url = payload.url,
                        fileName = sanitized,
                        mimeType = payload.mimeType,
                        userAgent = payload.userAgent,
                        isIncognito = false
                    )
                )
                _effects.tryEmit(BrowserEffect.ShowMessage("Mengunduh $sanitized"))
            }
        }
    }

    fun onOkHttpDownloadStatus(
        id: Long,
        status: String,
        savedUriString: String?,
        totalBytes: Long
    ) {
        if (!savedUriString.isNullOrBlank()) {
            downloadSavedUris.update { it + (id to savedUriString) }
        }
        if (id < 0L) {
            incognitoSessionDownloads.update { list ->
                list.map { item ->
                    if (item.id == id) {
                        item.copy(
                            status = status,
                            sizeBytes = if (totalBytes > 0L) totalBytes else item.sizeBytes,
                            savedUriString = savedUriString ?: item.savedUriString
                        )
                    } else item
                }
            }
        } else {
            viewModelScope.launch {
                repository.updateDownloadStatus(id, status)
            }
        }
    }

    fun pauseDownload(item: SessionDownloadItem) {
        _effects.tryEmit(BrowserEffect.PauseOkHttpDownload(item.id))
    }

    fun resumeDownload(item: SessionDownloadItem) {
        if (!UrlSafety.isSafeWebUrl(item.url)) {
            _effects.tryEmit(BrowserEffect.ShowMessage("Tautan unduhan tidak aman."))
            return
        }
        onOkHttpDownloadStatus(item.id, "DOWNLOADING", null, item.sizeBytes)
        _effects.tryEmit(
            BrowserEffect.StartOkHttpDownload(
                id = item.id,
                url = item.url,
                fileName = item.fileName,
                mimeType = item.mimeType,
                userAgent = "",
                isIncognito = item.isIncognito
            )
        )
    }

    fun recordEnqueuedDownload(
        systemDownloadId: Long,
        fileName: String,
        url: String,
        mimeType: String,
        sizeBytes: Long,
        isIncognito: Boolean
    ) {
        val host = UrlSafety.extractHost(url)
        if (isIncognito) {
            val id = nextIncognitoDownloadId--
            incognitoSessionDownloads.update { list ->
                listOf(
                    SessionDownloadItem(
                        id = id,
                        systemDownloadId = systemDownloadId,
                        fileName = fileName,
                        host = host,
                        url = url,
                        mimeType = mimeType,
                        sizeBytes = sizeBytes,
                        status = "DOWNLOADING",
                        isIncognito = true
                    )
                ) + list
            }
        } else {
            viewModelScope.launch {
                repository.recordDownload(
                    DownloadEntry(
                        systemDownloadId = systemDownloadId,
                        fileName = fileName,
                        url = url,
                        host = host,
                        mimeType = mimeType,
                        sizeBytes = sizeBytes,
                        status = "DOWNLOADING"
                    )
                )
            }
        }
        _effects.tryEmit(BrowserEffect.ShowMessage("Mengunduh $fileName"))
    }

    fun onSystemDownloadCompleted(systemDownloadId: Long, success: Boolean) {
        val status = if (success) "COMPLETED" else "FAILED"
        incognitoSessionDownloads.update { list ->
            list.map { if (it.systemDownloadId == systemDownloadId) it.copy(status = status) else it }
        }
        viewModelScope.launch {
            repository.updateDownloadStatusBySystemId(systemDownloadId, status)
        }
    }

    fun clearIncognitoDownloads() {
        incognitoSessionDownloads.value.forEach { item ->
            _effects.tryEmit(BrowserEffect.CancelOkHttpDownload(item.id))
        }
        incognitoSessionDownloads.value = emptyList()
    }

    fun deleteDownload(item: SessionDownloadItem) {
        _effects.tryEmit(BrowserEffect.CancelOkHttpDownload(item.id))
        downloadSavedUris.update { it - item.id }
        if (item.isIncognito) {
            incognitoSessionDownloads.update { list -> list.filterNot { it.id == item.id } }
        } else {
            viewModelScope.launch { repository.deleteDownloadById(item.id) }
        }
    }

    fun clearAllDownloads() {
        _uiState.value.downloads.forEach { item ->
            _effects.tryEmit(BrowserEffect.CancelOkHttpDownload(item.id))
        }
        downloadSavedUris.value = emptyMap()
        incognitoSessionDownloads.value = emptyList()
        viewModelScope.launch {
            repository.clearAllDownloads()
            _effects.tryEmit(BrowserEffect.ShowMessage("Daftar unduhan dibersihkan."))
        }
    }

    fun openDownloadedFile(item: SessionDownloadItem) {
        if (item.status != "COMPLETED") return
        val uriStr = item.savedUriString
        if (!uriStr.isNullOrBlank()) {
            _effects.tryEmit(BrowserEffect.OpenUriSafely(uriStr, item.mimeType.ifBlank { "*/*" }))
        } else if (item.systemDownloadId >= 0L) {
            _effects.tryEmit(BrowserEffect.OpenDownloadedFile(item.systemDownloadId, item.mimeType))
        } else {
            _effects.tryEmit(BrowserEffect.OpenSystemDownloads())
        }
    }

    fun retryDownload(item: SessionDownloadItem) {
        resumeDownload(item)
    }

    fun openSystemDownloads() {
        _effects.tryEmit(BrowserEffect.OpenSystemDownloads())
    }

    fun setKeepAlive(enabled: Boolean) {
        _effects.tryEmit(BrowserEffect.SetKeepAlive(enabled))
    }

    fun setWakeLock(acquire: Boolean) {
        _effects.tryEmit(BrowserEffect.SetWakeLock(acquire))
    }

    fun openBatterySettings() {
        _effects.tryEmit(BrowserEffect.OpenBatterySettings())
    }

    fun pinActiveSiteToHome(customTitle: String) {
        val active = _uiState.value.activeTab
        if (active.isNewTab || active.isLocalFile || !UrlSafety.isSafeWebUrl(active.url)) {
            _effects.tryEmit(BrowserEffect.ShowMessage("Tautan tidak dapat ditambahkan."))
            return
        }
        val label = customTitle.trim().ifBlank { UrlSafety.extractHost(active.url) }.take(30)
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
        _effects.tryEmit(BrowserEffect.PinToHomeScreen(url = active.url, title = label))
    }

    class Factory(private val repository: BrowserRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BrowserViewModel(repository) as T
        }
    }
}
