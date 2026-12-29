package com.example.data

import com.example.data.local.AdBlockStats
import com.example.data.local.BookmarkDao
import com.example.data.local.BookmarkEntry
import com.example.data.local.BrowserPreferences
import com.example.data.local.CustomFilterRule
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntry
import com.example.data.local.FilterRuleDao
import com.example.data.local.HistoryDao
import com.example.data.local.HistoryEntry
import com.example.data.local.PrivacySettings
import com.example.data.local.RecordResolution
import com.example.data.local.SearchEngine
import com.example.data.local.SitePermissionDao
import com.example.data.local.AccentColor
import com.example.data.local.SitePermissionEntry
import com.example.data.local.ThemeMode
import com.example.data.local.UserAgentPreset
import com.example.data.local.UserScriptDao
import com.example.data.local.UserScriptEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class BrowserRepository(
    private val historyDao: HistoryDao,
    private val bookmarkDao: BookmarkDao,
    private val filterRuleDao: FilterRuleDao,
    private val statsDao: com.example.data.local.AdBlockStatsDao,
    private val downloadDao: DownloadDao,
    private val sitePermissionDao: SitePermissionDao,
    private val userScriptDao: UserScriptDao,
    private val preferences: BrowserPreferences
) {
    val history: Flow<List<HistoryEntry>> = historyDao.observeHistory()
    val bookmarks: Flow<List<BookmarkEntry>> = bookmarkDao.observeBookmarks()
    val filterRules: Flow<List<CustomFilterRule>> = filterRuleDao.observeRules()
    val downloads: Flow<List<DownloadEntry>> = downloadDao.observeDownloads()
    val sitePermissions: Flow<List<SitePermissionEntry>> = sitePermissionDao.observeAll()
    val userScripts: Flow<List<UserScriptEntry>> = userScriptDao.observeAll()
    val adBlockStats: Flow<AdBlockStats> = statsDao.observeStats().map { it ?: AdBlockStats() }
    val privacySettings: Flow<PrivacySettings> = preferences.settingsFlow

    suspend fun recordVisit(title: String, url: String, host: String) {
        historyDao.insert(
            HistoryEntry(
                title = title.ifBlank { host },
                url = url,
                host = host
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)
    suspend fun clearAllHistory() = historyDao.clearAll()

    suspend fun toggleBookmark(title: String, url: String, host: String, isCurrentlyBookmarked: Boolean) {
        if (isCurrentlyBookmarked) {
            bookmarkDao.deleteByUrl(url)
        } else {
            val palette = listOf(0xFF0D6EFD, 0xFF0F9D76, 0xFF7C3AED, 0xFFEA580C, 0xFF0284C7, 0xFFBE123C)
            val color = palette[(host.hashCode() and 0x7FFFFFFF) % palette.size]
            bookmarkDao.upsert(
                BookmarkEntry(
                    title = title.ifBlank { host },
                    url = url,
                    host = host,
                    accentHex = color,
                    isPinned = true
                )
            )
        }
    }

    suspend fun addBookmark(title: String, url: String, host: String) {
        val palette = listOf(0xFF0D6EFD, 0xFF0F9D76, 0xFF7C3AED, 0xFFEA580C, 0xFF0284C7, 0xFFBE123C)
        val color = palette[(host.hashCode() and 0x7FFFFFFF) % palette.size]
        bookmarkDao.upsert(
            BookmarkEntry(
                title = title.ifBlank { host },
                url = url,
                host = host,
                accentHex = color,
                isPinned = true
            )
        )
    }

    suspend fun updateBookmark(id: Long, title: String, url: String, host: String) {
        val palette = listOf(0xFF0D6EFD, 0xFF0F9D76, 0xFF7C3AED, 0xFFEA580C, 0xFF0284C7, 0xFFBE123C)
        val color = palette[(host.hashCode() and 0x7FFFFFFF) % palette.size]
        bookmarkDao.updateById(
            id = id,
            title = title.ifBlank { host },
            url = url,
            host = host,
            accentHex = color
        )
    }

    suspend fun deleteBookmarkById(id: Long) = bookmarkDao.deleteById(id)

    suspend fun addFilterRule(domain: String, isAllowlist: Boolean) {
        val normalized = domain.trim().lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore(":")
        if (normalized.isNotBlank() && normalized.contains(".")) {
            filterRuleDao.upsert(
                CustomFilterRule(
                    domain = normalized,
                    isAllowlist = isAllowlist
                )
            )
        }
    }

    suspend fun deleteFilterRule(domain: String) = filterRuleDao.deleteByDomain(domain)
    suspend fun deleteFilterRuleById(id: Long) = filterRuleDao.deleteById(id)

    suspend fun incrementStats(adsDelta: Long, trackersDelta: Long) {
        statsDao.ensureRow()
        statsDao.increment(adsDelta, trackersDelta)
    }

    suspend fun resetStats() = statsDao.reset()

    suspend fun recordDownload(entry: DownloadEntry): Long = downloadDao.insert(entry)
    suspend fun updateDownloadStatus(id: Long, status: String) =
        downloadDao.updateStatus(id, status)
    suspend fun updateDownloadStatusBySystemId(systemId: Long, status: String) =
        downloadDao.updateStatusBySystemId(systemId, status)
    suspend fun deleteDownloadById(id: Long) = downloadDao.deleteById(id)
    suspend fun clearAllDownloads() = downloadDao.clearAll()

    suspend fun setAdBlockEnabled(enabled: Boolean) = preferences.setAdBlockEnabled(enabled)
    suspend fun setCosmeticFilterEnabled(enabled: Boolean) = preferences.setCosmeticFilterEnabled(enabled)
    suspend fun setHttpsOnlyEnabled(enabled: Boolean) = preferences.setHttpsOnlyEnabled(enabled)
    suspend fun setBlockPopupsEnabled(enabled: Boolean) = preferences.setBlockPopupsEnabled(enabled)
    suspend fun setBlockThirdPartyCookies(enabled: Boolean) = preferences.setBlockThirdPartyCookies(enabled)
    suspend fun setGpcEnabled(enabled: Boolean) = preferences.setGpcEnabled(enabled)
    suspend fun setAutoWipeIncognitoOnExit(enabled: Boolean) = preferences.setAutoWipeIncognitoOnExit(enabled)
    suspend fun setAutoWipeOnExit(enabled: Boolean) = preferences.setAutoWipeOnExit(enabled)
    suspend fun setBlockScreenshotsInIncognito(enabled: Boolean) = preferences.setBlockScreenshotsInIncognito(enabled)
    suspend fun setAutoHideToolbarOnScroll(enabled: Boolean) = preferences.setAutoHideToolbarOnScroll(enabled)
    suspend fun setToolbarAtTop(atTop: Boolean) = preferences.setToolbarAtTop(atTop)
    suspend fun setForceDarkWeb(enabled: Boolean) = preferences.setForceDarkWeb(enabled)
    suspend fun setPageZoomPercent(percent: Int) = preferences.setPageZoomPercent(percent)
    suspend fun setSitePermission(host: String, permissionType: String, allowed: Boolean) {
        val normalized = host.trim().lowercase().removePrefix("www.")
        if (normalized.isBlank()) return
        sitePermissionDao.upsert(
            SitePermissionEntry(
                host = normalized,
                permissionType = permissionType,
                allowed = allowed
            )
        )
    }

    suspend fun deleteSitePermission(host: String, permissionType: String) =
        sitePermissionDao.delete(host, permissionType)

    suspend fun clearAllSitePermissions() = sitePermissionDao.clearAll()

    suspend fun setDesktopHost(host: String, desktop: Boolean) = preferences.setDesktopHost(host, desktop)
    suspend fun setBlockSitePermissionsInIncognito(enabled: Boolean) =
        preferences.setBlockSitePermissionsInIncognito(enabled)
    suspend fun setUserAgentPreset(preset: UserAgentPreset) = preferences.setUserAgentPreset(preset)
    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun setAccentColor(accent: AccentColor) = preferences.setAccentColor(accent)
    suspend fun setSearchEngine(engine: SearchEngine) = preferences.setSearchEngine(engine)

    suspend fun upsertUserScript(entry: UserScriptEntry): Long = userScriptDao.upsert(
        entry.copy(
            name = entry.name.trim().ifBlank { "Skrip Tanpa Nama" },
            hostPattern = entry.hostPattern.trim().ifBlank { "*" },
            scriptType = if (entry.scriptType.equals("CSS", ignoreCase = true)) "CSS" else "JS",
            updatedAt = System.currentTimeMillis()
        )
    )

    suspend fun setUserScriptEnabled(id: Long, enabled: Boolean) =
        userScriptDao.updateEnabled(id, enabled)

    suspend fun deleteUserScript(id: Long) = userScriptDao.deleteById(id)

    suspend fun importUserScripts(entries: List<UserScriptEntry>) {
        if (entries.isEmpty()) return
        val now = System.currentTimeMillis()
        val sanitized = entries.map {
            it.copy(
                id = 0,
                name = it.name.trim().ifBlank { "Skrip Impor" },
                hostPattern = it.hostPattern.trim().ifBlank { "*" },
                scriptType = if (it.scriptType.equals("CSS", ignoreCase = true)) "CSS" else "JS",
                createdAt = now,
                updatedAt = now
            )
        }
        userScriptDao.insertAll(sanitized)
    }

    suspend fun setRecordResolution(resolution: RecordResolution) = preferences.setRecordResolution(resolution)
    suspend fun setRecordFps(fps: Int) = preferences.setRecordFps(fps)
    suspend fun setRecordMicAudio(enabled: Boolean) = preferences.setRecordMicAudio(enabled)
    suspend fun setCommunityFiltersEnabled(enabled: Boolean) = preferences.setCommunityFiltersEnabled(enabled)
    suspend fun setHideCookieBanners(enabled: Boolean) = preferences.setHideCookieBanners(enabled)
}
