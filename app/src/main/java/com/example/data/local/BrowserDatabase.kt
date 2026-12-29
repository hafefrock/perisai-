package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        HistoryEntry::class,
        BookmarkEntry::class,
        CustomFilterRule::class,
        AdBlockStats::class,
        DownloadEntry::class,
        SitePermissionEntry::class
    ],
    version = 3,
    exportSchema = false
)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun filterRuleDao(): FilterRuleDao
    abstract fun adBlockStatsDao(): AdBlockStatsDao
    abstract fun downloadDao(): DownloadDao
    abstract fun sitePermissionDao(): SitePermissionDao

    companion object {
        @Volatile
        private var INSTANCE: BrowserDatabase? = null

        fun getInstance(context: Context): BrowserDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): BrowserDatabase {
            return Room.databaseBuilder(
                context,
                BrowserDatabase::class.java,
                "perisai_browser.db"
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            val instance = getInstance(context)
                            instance.adBlockStatsDao().ensureRow(AdBlockStats())
                            defaultBookmarks().forEach {
                                instance.bookmarkDao().upsert(it)
                            }
                        }
                    }
                })
                .build()
        }

        private fun defaultBookmarks(): List<BookmarkEntry> = listOf(
            BookmarkEntry(
                title = "DuckDuckGo",
                url = "https://duckduckgo.com",
                host = "duckduckgo.com",
                accentHex = 0xFFDE5833,
                isPinned = true
            ),
            BookmarkEntry(
                title = "Wikipedia",
                url = "https://id.wikipedia.org",
                host = "id.wikipedia.org",
                accentHex = 0xFF334155,
                isPinned = true
            ),
            BookmarkEntry(
                title = "Kompas",
                url = "https://www.kompas.com",
                host = "kompas.com",
                accentHex = 0xFF0D6EFD,
                isPinned = true
            ),
            BookmarkEntry(
                title = "Detik",
                url = "https://www.detik.com",
                host = "detik.com",
                accentHex = 0xFF1D4ED8,
                isPinned = true
            ),
            BookmarkEntry(
                title = "GitHub",
                url = "https://github.com",
                host = "github.com",
                accentHex = 0xFF0F172A,
                isPinned = true
            ),
            BookmarkEntry(
                title = "YouTube",
                url = "https://m.youtube.com",
                host = "m.youtube.com",
                accentHex = 0xFFDC2626,
                isPinned = true
            )
        )
    }
}
