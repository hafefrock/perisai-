package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 200")
    fun observeHistory(): Flow<List<HistoryEntry>>

    @Query("SELECT * FROM history WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' ORDER BY visitedAt DESC LIMIT 50")
    fun searchHistory(query: String): Flow<List<HistoryEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntry)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history")
    suspend fun clearAll()
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY isPinned DESC, createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntry>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)")
    fun observeIsBookmarked(url: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: BookmarkEntry)

    @Query("UPDATE bookmarks SET title = :title, url = :url, host = :host, accentHex = :accentHex WHERE id = :id")
    suspend fun updateById(id: Long, title: String, url: String, host: String, accentHex: Long)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface FilterRuleDao {
    @Query("SELECT * FROM filter_rules ORDER BY createdAt DESC")
    fun observeRules(): Flow<List<CustomFilterRule>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: CustomFilterRule)

    @Query("DELETE FROM filter_rules WHERE domain = :domain")
    suspend fun deleteByDomain(domain: String)

    @Query("DELETE FROM filter_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AdBlockStatsDao {
    @Query("SELECT * FROM adblock_stats WHERE id = 1")
    fun observeStats(): Flow<AdBlockStats?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ensureRow(stats: AdBlockStats = AdBlockStats())

    @Query("UPDATE adblock_stats SET totalAdsBlocked = totalAdsBlocked + :ads, totalTrackersBlocked = totalTrackersBlocked + :trackers WHERE id = 1")
    suspend fun increment(ads: Long, trackers: Long)

    @Query("UPDATE adblock_stats SET totalAdsBlocked = 0, totalTrackersBlocked = 0 WHERE id = 1")
    suspend fun reset()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC LIMIT 100")
    fun observeDownloads(): Flow<List<DownloadEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: DownloadEntry): Long

    @Query("UPDATE downloads SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("UPDATE downloads SET status = :status WHERE systemDownloadId = :systemId")
    suspend fun updateStatusBySystemId(systemId: Long, status: String)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM downloads")
    suspend fun clearAll()
}

@Dao
interface SitePermissionDao {
    @Query("SELECT * FROM site_permissions ORDER BY host ASC, permissionType ASC")
    fun observeAll(): Flow<List<SitePermissionEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SitePermissionEntry)

    @Query("DELETE FROM site_permissions WHERE host = :host AND permissionType = :permissionType")
    suspend fun delete(host: String, permissionType: String)

    @Query("DELETE FROM site_permissions")
    suspend fun clearAll()
}

@Dao
interface UserScriptDao {
    @Query("SELECT * FROM user_scripts ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<UserScriptEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: UserScriptEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<UserScriptEntry>)

    @Query("UPDATE user_scripts SET enabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateEnabled(id: Long, enabled: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM user_scripts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
