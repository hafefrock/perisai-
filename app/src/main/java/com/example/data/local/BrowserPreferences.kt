package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.perisaiDataStore: DataStore<Preferences> by preferencesDataStore(name = "perisai_prefs")

enum class SearchEngine(
    val id: String,
    val label: String,
    val queryPrefix: String,
    val homeUrl: String
) {
    GOOGLE("google", "Google", "https://www.google.com/search?q=", "https://www.google.com"),
    DUCKDUCKGO("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=", "https://duckduckgo.com"),
    BRAVE("brave", "Brave Search", "https://search.brave.com/search?q=", "https://search.brave.com"),
    STARTPAGE("startpage", "Startpage", "https://www.startpage.com/sp/search?query=", "https://www.startpage.com");

    companion object {
        fun fromId(id: String?): SearchEngine = entries.firstOrNull { it.id == id } ?: GOOGLE
    }
}

enum class UserAgentPreset(
    val id: String,
    val label: String,
    val userAgent: String?,
    val isDesktop: Boolean = false
) {
    DEFAULT("default", "Android", null, false),
    DESKTOP_LINUX(
        "desktop_linux",
        "Linux",
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36",
        true
    ),
    DESKTOP_WINDOWS(
        "desktop_windows",
        "Windows",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36",
        true
    ),
    FIREFOX_MOBILE(
        "firefox_mobile",
        "Firefox",
        "Mozilla/5.0 (Android 14; Mobile; rv:130.0) Gecko/130.0 Firefox/130.0",
        false
    );

    companion object {
        fun fromId(id: String?): UserAgentPreset = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "Sistem"),
    LIGHT("light", "Terang"),
    DARK("dark", "Gelap");

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class AccentColor(val id: String, val label: String) {
    BLUE("blue", "Biru"),
    TEAL("teal", "Teal"),
    PURPLE("purple", "Ungu"),
    GREEN("green", "Hijau");

    companion object {
        fun fromId(id: String?): AccentColor = entries.firstOrNull { it.id == id } ?: BLUE
    }
}

enum class RecordResolution(
    val id: String,
    val label: String,
    val shortCap: Float,
    val longCap: Float
) {
    HD_720("720p", "720p", 720f, 1280f),
    FHD_1080("1080p", "1080p", 1080f, 1920f);

    companion object {
        fun fromId(id: String?): RecordResolution = entries.firstOrNull { it.id == id } ?: HD_720
    }
}

data class PrivacySettings(
    val adBlockEnabled: Boolean = true,
    val cosmeticFilterEnabled: Boolean = true,
    val httpsOnlyEnabled: Boolean = true,
    val blockPopupsEnabled: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val gpcEnabled: Boolean = true,
    val autoWipeIncognitoOnExit: Boolean = true,
    val autoWipeOnExit: Boolean = false,
    val blockScreenshotsInIncognito: Boolean = true,
    val autoHideToolbarOnScroll: Boolean = true,
    val toolbarAtTop: Boolean = false,
    val forceDarkWeb: Boolean = false,
    val desktopHosts: Set<String> = emptySet(),
    val blockSitePermissionsInIncognito: Boolean = true,
    val userAgentPreset: UserAgentPreset = UserAgentPreset.DEFAULT,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.BLUE,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val recordResolution: RecordResolution = RecordResolution.HD_720,
    val recordFps: Int = 30,
    val recordMicAudio: Boolean = false,
    val communityFiltersEnabled: Boolean = true,
    val hideCookieBanners: Boolean = true,
    val pageZoomPercent: Int = 100
)

class BrowserPreferences(private val context: Context) {

    private object Keys {
        val AD_BLOCK = booleanPreferencesKey("ad_block_enabled")
        val COSMETIC_FILTER = booleanPreferencesKey("cosmetic_filter_enabled")
        val HTTPS_ONLY = booleanPreferencesKey("https_only_enabled")
        val BLOCK_POPUPS = booleanPreferencesKey("block_popups_enabled")
        val BLOCK_3P_COOKIES = booleanPreferencesKey("block_3p_cookies")
        val GPC_ENABLED = booleanPreferencesKey("gpc_enabled")
        val AUTO_WIPE_INCOGNITO = booleanPreferencesKey("auto_wipe_incognito_on_exit")
        val AUTO_WIPE_ON_EXIT = booleanPreferencesKey("auto_wipe_on_exit")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots_incognito")
        val AUTO_HIDE_TOOLBAR = booleanPreferencesKey("auto_hide_toolbar_on_scroll")
        val TOOLBAR_AT_TOP = booleanPreferencesKey("toolbar_at_top")
        val FORCE_DARK_WEB = booleanPreferencesKey("force_dark_web")
        val DESKTOP_HOSTS = stringSetPreferencesKey("desktop_hosts")
        val BLOCK_PERMS_INCOGNITO = booleanPreferencesKey("block_site_perms_incognito")
        val USER_AGENT_PRESET = stringPreferencesKey("user_agent_preset")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine_id")
        val RECORD_RESOLUTION = stringPreferencesKey("record_resolution")
        val RECORD_FPS = intPreferencesKey("record_fps")
        val RECORD_MIC_AUDIO = booleanPreferencesKey("record_mic_audio")
        val COMMUNITY_FILTERS_ENABLED = booleanPreferencesKey("community_filters_enabled")
        val HIDE_COOKIE_BANNERS = booleanPreferencesKey("hide_cookie_banners")
        val PAGE_ZOOM_PERCENT = intPreferencesKey("page_zoom_percent")
    }

    val settingsFlow: Flow<PrivacySettings> = context.perisaiDataStore.data.map { prefs ->
        PrivacySettings(
            adBlockEnabled = prefs[Keys.AD_BLOCK] ?: true,
            cosmeticFilterEnabled = prefs[Keys.COSMETIC_FILTER] ?: true,
            httpsOnlyEnabled = prefs[Keys.HTTPS_ONLY] ?: true,
            blockPopupsEnabled = prefs[Keys.BLOCK_POPUPS] ?: true,
            blockThirdPartyCookies = prefs[Keys.BLOCK_3P_COOKIES] ?: true,
            gpcEnabled = prefs[Keys.GPC_ENABLED] ?: true,
            autoWipeIncognitoOnExit = prefs[Keys.AUTO_WIPE_INCOGNITO] ?: true,
            autoWipeOnExit = prefs[Keys.AUTO_WIPE_ON_EXIT] ?: false,
            blockScreenshotsInIncognito = prefs[Keys.BLOCK_SCREENSHOTS] ?: true,
            autoHideToolbarOnScroll = prefs[Keys.AUTO_HIDE_TOOLBAR] ?: true,
            toolbarAtTop = prefs[Keys.TOOLBAR_AT_TOP] ?: false,
            forceDarkWeb = prefs[Keys.FORCE_DARK_WEB] ?: false,
            desktopHosts = prefs[Keys.DESKTOP_HOSTS] ?: emptySet(),
            blockSitePermissionsInIncognito = prefs[Keys.BLOCK_PERMS_INCOGNITO] ?: true,
            userAgentPreset = UserAgentPreset.fromId(prefs[Keys.USER_AGENT_PRESET]),
            themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
            accentColor = AccentColor.fromId(prefs[Keys.ACCENT_COLOR]),
            searchEngine = SearchEngine.fromId(prefs[Keys.SEARCH_ENGINE]),
            recordResolution = RecordResolution.fromId(prefs[Keys.RECORD_RESOLUTION]),
            recordFps = (prefs[Keys.RECORD_FPS] ?: 30).let { if (it in listOf(15, 24, 30, 60)) it else 30 },
            recordMicAudio = prefs[Keys.RECORD_MIC_AUDIO] ?: false,
            communityFiltersEnabled = prefs[Keys.COMMUNITY_FILTERS_ENABLED] ?: true,
            hideCookieBanners = prefs[Keys.HIDE_COOKIE_BANNERS] ?: true,
            pageZoomPercent = (prefs[Keys.PAGE_ZOOM_PERCENT] ?: 100).coerceIn(50, 200)
        )
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.AD_BLOCK] = enabled }
    }

    suspend fun setCosmeticFilterEnabled(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.COSMETIC_FILTER] = enabled }
    }

    suspend fun setHttpsOnlyEnabled(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.HTTPS_ONLY] = enabled }
    }

    suspend fun setBlockPopupsEnabled(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.BLOCK_POPUPS] = enabled }
    }

    suspend fun setBlockThirdPartyCookies(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.BLOCK_3P_COOKIES] = enabled }
    }

    suspend fun setGpcEnabled(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.GPC_ENABLED] = enabled }
    }

    suspend fun setAutoWipeIncognitoOnExit(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.AUTO_WIPE_INCOGNITO] = enabled }
    }

    suspend fun setAutoWipeOnExit(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.AUTO_WIPE_ON_EXIT] = enabled }
    }

    suspend fun setBlockScreenshotsInIncognito(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.BLOCK_SCREENSHOTS] = enabled }
    }

    suspend fun setAutoHideToolbarOnScroll(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.AUTO_HIDE_TOOLBAR] = enabled }
    }

    suspend fun setToolbarAtTop(atTop: Boolean) {
        context.perisaiDataStore.edit { it[Keys.TOOLBAR_AT_TOP] = atTop }
    }

    suspend fun setForceDarkWeb(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.FORCE_DARK_WEB] = enabled }
    }

    suspend fun setDesktopHost(host: String, desktop: Boolean) {
        val normalized = host.trim().lowercase().removePrefix("www.")
        if (normalized.isBlank()) return
        context.perisaiDataStore.edit { prefs ->
            val current = prefs[Keys.DESKTOP_HOSTS]?.toMutableSet() ?: mutableSetOf()
            if (desktop) current.add(normalized) else current.remove(normalized)
            prefs[Keys.DESKTOP_HOSTS] = current
        }
    }

    suspend fun setBlockSitePermissionsInIncognito(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.BLOCK_PERMS_INCOGNITO] = enabled }
    }

    suspend fun setUserAgentPreset(preset: UserAgentPreset) {
        context.perisaiDataStore.edit { it[Keys.USER_AGENT_PRESET] = preset.id }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.perisaiDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setAccentColor(accent: AccentColor) {
        context.perisaiDataStore.edit { it[Keys.ACCENT_COLOR] = accent.id }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.perisaiDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.id }
    }

    suspend fun setRecordResolution(resolution: RecordResolution) {
        context.perisaiDataStore.edit { it[Keys.RECORD_RESOLUTION] = resolution.id }
    }

    suspend fun setRecordFps(fps: Int) {
        val clamped = if (fps in listOf(15, 24, 30, 60)) fps else 30
        context.perisaiDataStore.edit { it[Keys.RECORD_FPS] = clamped }
    }

    suspend fun setRecordMicAudio(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.RECORD_MIC_AUDIO] = enabled }
    }

    suspend fun setCommunityFiltersEnabled(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.COMMUNITY_FILTERS_ENABLED] = enabled }
    }

    suspend fun setHideCookieBanners(enabled: Boolean) {
        context.perisaiDataStore.edit { it[Keys.HIDE_COOKIE_BANNERS] = enabled }
    }

    suspend fun setPageZoomPercent(percent: Int) {
        val clamped = percent.coerceIn(50, 200)
        context.perisaiDataStore.edit { it[Keys.PAGE_ZOOM_PERCENT] = clamped }
    }
}
