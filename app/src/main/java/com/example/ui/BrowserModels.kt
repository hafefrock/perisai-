package com.example.ui

import com.example.data.local.AdBlockStats
import com.example.data.local.BookmarkEntry
import com.example.data.local.CustomFilterRule
import com.example.data.local.HistoryEntry
import com.example.data.local.PrivacySettings
import com.example.data.local.SitePermissionEntry
import com.example.data.local.UserScriptEntry
import com.example.engine.BlockCategory
import com.example.engine.LocalProjectBundle
import com.example.engine.PERISAI_NEWTAB_URL
import java.util.UUID

data class BlockedLogItem(
    val host: String,
    val category: BlockCategory,
    val timestamp: Long = System.currentTimeMillis()
)

data class ConsoleLogItem(
    val id: Long,
    val level: String, // "LOG", "INFO", "WARN", "ERR", "RES", "CMD"
    val message: String,
    val source: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class NetworkLogItem(
    val id: Long,
    val url: String,
    val host: String,
    val path: String,
    val status: String, // "OK", "BLOKIR", "LOKAL"
    val timestamp: Long = System.currentTimeMillis()
)

val TAB_WORKSPACES: List<String> = listOf("Umum", "Harian", "Proyek Dev", "Referensi")

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = PERISAI_NEWTAB_URL,
    val title: String = "Tab Baru",
    val isIncognito: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isDesktopMode: Boolean = false,
    val adsBlocked: Int = 0,
    val trackersBlocked: Int = 0,
    val recentBlockedHosts: List<BlockedLogItem> = emptyList(),
    val loadRequestVersion: Long = 0L,
    val localHtmlUri: String? = null,
    val localHtmlTitle: String? = null,
    val localProjectTreeUri: String? = null,
    val groupName: String = "Umum"
) {
    val isNewTab: Boolean get() = url == PERISAI_NEWTAB_URL
    val isLocalFile: Boolean get() = localHtmlUri != null || localProjectTreeUri != null
    val totalBlocked: Int get() = adsBlocked + trackersBlocked
}

enum class ReaderTheme {
    LIGHT,
    SEPIA,
    DARK
}

data class ReaderBlock(
    val type: String,
    val text: String,
    val rows: List<List<String>> = emptyList(),
    val imageUrl: String? = null
)

data class ReaderArticle(
    val title: String,
    val byline: String,
    val host: String,
    val blocks: List<ReaderBlock>,
    val readingMinutes: Int = 1
)

data class DownloadRequestPayload(
    val url: String,
    val userAgent: String,
    val contentDisposition: String,
    val mimeType: String,
    val contentLength: Long,
    val isIncognito: Boolean
)

data class SessionDownloadItem(
    val id: Long,
    val systemDownloadId: Long = -1L,
    val fileName: String,
    val host: String,
    val url: String,
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: String = "DOWNLOADING",
    val isIncognito: Boolean = false,
    val savedUriString: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class LongPressContext(
    val linkUrl: String? = null,
    val imageUrl: String? = null,
    val isIncognito: Boolean = false
)

enum class SitePermissionType(val label: String) {
    CAMERA("Kamera"),
    MICROPHONE("Mikrofon"),
    LOCATION("Lokasi")
}

enum class ActiveSheet {
    NONE,
    TABS,
    SHIELD,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    LONG_PRESS,
    SITE_PERMISSIONS,
    MENU,
    SETTINGS,
    FIND_IN_PAGE,
    ADD_BOOKMARK,
    EDIT_BOOKMARK,
    PIN_TO_HOME,
    USERSCRIPTS,
    DEVTOOLS,
    RECORDINGS
}

enum class SplitOrientation(val label: String) {
    AUTO("Otomatis"),
    VERTICAL("Atas-Bawah"),
    HORIZONTAL("Kiri-Kanan")
}

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = "",
    val activeSheet: ActiveSheet = ActiveSheet.NONE,
    val isOmniboxEditing: Boolean = false,
    val omniboxInput: String = "",
    val findQuery: String = "",
    val isReaderModeOpen: Boolean = false,
    val readerArticle: ReaderArticle? = null,
    val readerFontSizeSp: Float = 17f,
    val readerTheme: ReaderTheme = ReaderTheme.LIGHT,
    val longPressContext: LongPressContext? = null,
    val editingBookmark: BookmarkEntry? = null,
    val history: List<HistoryEntry> = emptyList(),
    val bookmarks: List<BookmarkEntry> = emptyList(),
    val filterRules: List<CustomFilterRule> = emptyList(),
    val downloads: List<SessionDownloadItem> = emptyList(),
    val sitePermissions: List<SitePermissionEntry> = emptyList(),
    val userScripts: List<UserScriptEntry> = emptyList(),
    val editingUserScript: UserScriptEntry? = null,
    val consoleLogsByTab: Map<String, List<ConsoleLogItem>> = emptyMap(),
    val networkLogsByTab: Map<String, List<NetworkLogItem>> = emptyMap(),
    val stats: AdBlockStats = AdBlockStats(),
    val privacySettings: PrivacySettings = PrivacySettings(),
    val incognitoAdsBlockedSession: Int = 0,
    val incognitoTrackersBlockedSession: Int = 0,
    // In-app resizable split view state (activeTabId is always the focused pane)
    val splitPartnerTabId: String? = null,
    val splitPrimaryIsFirst: Boolean = true,
    val splitRatio: Float = 0.5f,
    val splitOrientation: SplitOrientation = SplitOrientation.AUTO,
    // In-app draggable & resizable floating mini-browser window state
    val floatingTabId: String? = null,
    val isFloatingMinimized: Boolean = false,
    val floatingWidthDp: Float = 290f,
    val floatingHeightDp: Float = 380f,
    val floatingOffsetXDp: Float = 16f,
    val floatingOffsetYDp: Float = 48f
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    val splitPartnerTab: BrowserTab?
        get() = splitPartnerTabId
            ?.takeIf { it != activeTab.id }
            ?.let { partnerId -> tabs.firstOrNull { it.id == partnerId } }

    val isSplitViewActive: Boolean
        get() = splitPartnerTab != null

    val floatingTab: BrowserTab?
        get() = floatingTabId?.let { id -> tabs.firstOrNull { it.id == id } }

    val normalTabs: List<BrowserTab>
        get() = tabs.filter { !it.isIncognito }

    val incognitoTabs: List<BrowserTab>
        get() = tabs.filter { it.isIncognito }

    val isCurrentBookmarked: Boolean
        get() = !activeTab.isNewTab && !activeTab.isLocalFile && bookmarks.any { it.url == activeTab.url }
}

sealed interface BrowserEffect {
    data class ShowMessage(val message: String) : BrowserEffect
    data class ShowUndoCloseTab(val count: Int) : BrowserEffect
    data class WebGoBack(val tabId: String) : BrowserEffect
    data class WebGoForward(val tabId: String) : BrowserEffect
    data class WebReload(val tabId: String) : BrowserEffect
    data class WebStop(val tabId: String) : BrowserEffect
    data class WebLoadUrl(val tabId: String, val url: String) : BrowserEffect
    data class WebFindAll(val tabId: String, val query: String) : BrowserEffect
    data class WebFindNext(val tabId: String, val forward: Boolean) : BrowserEffect
    data class WebClearFind(val tabId: String) : BrowserEffect
    data class WebExtractReader(val tabId: String) : BrowserEffect
    data class WebApplyForceDark(val enabled: Boolean) : BrowserEffect
    data class WebApplyPageZoom(val percent: Int) : BrowserEffect
    data class EnqueueDownload(val request: DownloadRequestPayload) : BrowserEffect
    data class OpenDownloadedFile(val systemDownloadId: Long, val mimeType: String) : BrowserEffect
    data class OpenSystemDownloads(val dummy: Boolean = true) : BrowserEffect
    data class SetKeepAlive(val enabled: Boolean) : BrowserEffect
    data class SetWakeLock(val acquire: Boolean) : BrowserEffect
    data class OpenBatterySettings(val dummy: Boolean = true) : BrowserEffect
    data class PinToHomeScreen(val url: String, val title: String) : BrowserEffect
    data class DestroyWebView(val tabId: String) : BrowserEffect
    data class WipeIncognitoStorage(val tabIdsToDestroy: List<String>) : BrowserEffect
    data class WipeAllBrowserData(val tabIdsToDestroy: List<String>) : BrowserEffect
    data class WebClearSiteData(val tabId: String, val url: String) : BrowserEffect
    data class ShareUrl(val url: String, val title: String) : BrowserEffect
    data class CopyToClipboard(val text: String) : BrowserEffect
    data object OpenLocalHtmlPicker : BrowserEffect
    data class LoadLocalHtmlContent(val tabId: String, val html: String, val baseUrl: String) : BrowserEffect
    data class ReloadLocalHtmlUri(val tabId: String, val uriString: String) : BrowserEffect
    data object OpenLocalFolderPicker : BrowserEffect
    data class LoadLocalProject(val tabId: String, val bundle: LocalProjectBundle, val entryUrl: String) : BrowserEffect
    data class ReloadLocalProjectTree(val tabId: String, val treeUriString: String, val currentUrl: String) : BrowserEffect
    data class WebEvaluateJs(val tabId: String, val script: String) : BrowserEffect
    data class StartOkHttpDownload(
        val id: Long,
        val url: String,
        val fileName: String,
        val mimeType: String,
        val userAgent: String,
        val isIncognito: Boolean
    ) : BrowserEffect
    data class PauseOkHttpDownload(val id: Long) : BrowserEffect
    data class CancelOkHttpDownload(val id: Long) : BrowserEffect
    data class OpenUriSafely(val uriString: String, val mimeType: String) : BrowserEffect
    data class LaunchSystemFloatingWindow(val url: String, val title: String, val isIncognito: Boolean) : BrowserEffect
    data object EnterPipMode : BrowserEffect
}

