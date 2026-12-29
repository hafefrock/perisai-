package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "history",
    indices = [Index(value = ["visitedAt"])]
)
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val host: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["url"], unique = true)]
)
data class BookmarkEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val host: String,
    val accentHex: Long = 0xFF0D6EFD,
    val isPinned: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "filter_rules",
    indices = [Index(value = ["domain"], unique = true)]
)
data class CustomFilterRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    val isAllowlist: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "adblock_stats")
data class AdBlockStats(
    @PrimaryKey val id: Int = 1,
    val totalAdsBlocked: Long = 0,
    val totalTrackersBlocked: Long = 0
)

@Entity(
    tableName = "downloads",
    indices = [Index(value = ["createdAt"])]
)
data class DownloadEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val systemDownloadId: Long = -1L,
    val fileName: String,
    val url: String,
    val host: String,
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val status: String = "DOWNLOADING",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "site_permissions",
    primaryKeys = ["host", "permissionType"]
)
data class SitePermissionEntry(
    val host: String,
    val permissionType: String,
    val allowed: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "user_scripts",
    indices = [Index(value = ["enabled"]), Index(value = ["updatedAt"])]
)
data class UserScriptEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val hostPattern: String = "*",
    val scriptType: String = "JS", // "JS" or "CSS"
    val code: String,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
