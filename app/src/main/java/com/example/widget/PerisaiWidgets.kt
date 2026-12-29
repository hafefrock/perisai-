package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.AdBlockStats
import com.example.data.local.BookmarkEntry
import com.example.data.local.BrowserDatabase
import com.example.data.local.BrowserPreferences
import com.example.data.local.PrivacySettings
import com.example.data.local.SearchEngine
import com.example.engine.UrlSafety
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 4x2 resizable Fluent 2 Privacy Command Deck widget:
 * Live ad/tracker blocking telemetry, engine-aware quick search,
 * pro actions (Incognito, Float Luar, Split View, HTML Lokal), and top pinned sites.
 */
class PerisaiCommandDeckWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending = goAsync()
        PerisaiWidgetUpdater.scope.launch {
            try {
                PerisaiWidgetUpdater.updateDeckWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
            } finally {
                runCatching { pending.finish() }
            }
        }
    }
}

/**
 * 4x1 compact Quick Dock widget:
 * Engine-aware search pill, live blocked badge, Incognito, and Float Luar overlay button.
 */
class PerisaiQuickDockWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending = goAsync()
        PerisaiWidgetUpdater.scope.launch {
            try {
                PerisaiWidgetUpdater.updateDockWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
            } finally {
                runCatching { pending.finish() }
            }
        }
    }
}

object PerisaiWidgetUpdater {
    const val ACTION_QUICK_SEARCH = "com.perisaibrowser.action.QUICK_SEARCH"
    const val ACTION_NEW_INCOGNITO = "com.perisaibrowser.action.NEW_INCOGNITO_TAB"
    const val ACTION_OPEN_FLOATING_OVERLAY = "com.perisaibrowser.action.OPEN_FLOATING_OVERLAY"
    const val ACTION_OPEN_SPLIT_VIEW = "com.perisaibrowser.action.OPEN_SPLIT_VIEW"
    const val ACTION_OPEN_LOCAL_HTML = "com.perisaibrowser.action.OPEN_LOCAL_HTML"
    const val ACTION_OPEN_SHIELD = "com.perisaibrowser.action.OPEN_SHIELD"

    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val BOOKMARK_IDS = intArrayOf(
        R.id.widget_deck_bm_1,
        R.id.widget_deck_bm_2,
        R.id.widget_deck_bm_3,
        R.id.widget_deck_bm_4
    )

    fun refreshAll(context: Context) {
        val appCtx = context.applicationContext
        val manager = AppWidgetManager.getInstance(appCtx) ?: return
        val deckIds = manager.getAppWidgetIds(ComponentName(appCtx, PerisaiCommandDeckWidget::class.java))
        val dockIds = manager.getAppWidgetIds(ComponentName(appCtx, PerisaiQuickDockWidget::class.java))
        if (deckIds.isEmpty() && dockIds.isEmpty()) return

        scope.launch {
            if (deckIds.isNotEmpty()) updateDeckWidgets(appCtx, manager, deckIds)
            if (dockIds.isNotEmpty()) updateDockWidgets(appCtx, manager, dockIds)
        }
    }

    fun requestPinCommandDeck(context: Context): Boolean =
        requestPinWidget(context, PerisaiCommandDeckWidget::class.java)

    fun requestPinQuickDock(context: Context): Boolean =
        requestPinWidget(context, PerisaiQuickDockWidget::class.java)

    private fun requestPinWidget(context: Context, providerClass: Class<out AppWidgetProvider>): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false
        return runCatching {
            manager.requestPinAppWidget(ComponentName(context, providerClass), null, null)
        }.getOrDefault(false)
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val settings = runCatching { BrowserPreferences(context).settingsFlow.first() }
            .getOrDefault(PrivacySettings())
        val db = BrowserDatabase.getInstance(context)
        val stats = runCatching { db.adBlockStatsDao().observeStats().first() ?: AdBlockStats() }
            .getOrDefault(AdBlockStats())
        val bookmarks = runCatching {
            db.bookmarkDao().observeBookmarks().first()
                .filter { UrlSafety.isSafeWebUrl(it.url) }
                .take(4)
        }.getOrDefault(emptyList())
        return WidgetSnapshot(settings = settings, stats = stats, bookmarks = bookmarks)
    }

    internal suspend fun updateDeckWidgets(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {
        val snap = loadSnapshot(context)
        val totalBlocked = snap.stats.totalAdsBlocked + snap.stats.totalTrackersBlocked
        val adBlockOn = snap.settings.adBlockEnabled
        val engine = snap.settings.searchEngine
        val logoRes = engineDrawable(engine)

        ids.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_command_deck)

            views.setTextViewText(R.id.widget_deck_status_badge, if (adBlockOn) "AKTIF" else "JEDA")
            views.setTextColor(
                R.id.widget_deck_status_badge,
                if (adBlockOn) Color.parseColor("#FF34D399") else Color.parseColor("#FFCBD5E1")
            )
            views.setInt(
                R.id.widget_deck_status_badge,
                "setBackgroundResource",
                if (adBlockOn) R.drawable.widget_bg_badge_on else R.drawable.widget_bg_badge_off
            )

            val summary = if (totalBlocked > 0L) {
                "${formatCompact(totalBlocked)} diblokir • ${formatCompact(snap.stats.totalAdsBlocked)} iklan"
            } else {
                "Siap memblokir iklan & pelacak"
            }
            views.setTextViewText(R.id.widget_deck_blocked_summary, summary)
            views.setImageViewResource(R.id.widget_deck_engine_logo, logoRes)
            views.setTextViewText(R.id.widget_deck_search_hint, "Cari di ${engine.label} atau ketik URL…")

            views.setOnClickPendingIntent(
                R.id.widget_deck_shield_row,
                actionIntent(context, ACTION_OPEN_SHIELD, 100 + widgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_deck_search_bar,
                actionIntent(context, ACTION_QUICK_SEARCH, 200 + widgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_deck_action_incognito,
                actionIntent(context, ACTION_NEW_INCOGNITO, 300 + widgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_deck_action_float,
                actionIntent(context, ACTION_OPEN_FLOATING_OVERLAY, 400 + widgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_deck_action_split,
                actionIntent(context, ACTION_OPEN_SPLIT_VIEW, 500 + widgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_deck_action_html,
                actionIntent(context, ACTION_OPEN_LOCAL_HTML, 600 + widgetId)
            )

            BOOKMARK_IDS.forEachIndexed { index, viewId ->
                val bm = snap.bookmarks.getOrNull(index)
                if (bm != null) {
                    views.setViewVisibility(viewId, View.VISIBLE)
                    views.setTextViewText(viewId, bm.title.ifBlank { bm.host })
                    views.setOnClickPendingIntent(
                        viewId,
                        viewUrlIntent(context, bm.url, 700 + widgetId * 10 + index)
                    )
                } else {
                    views.setViewVisibility(viewId, View.INVISIBLE)
                }
            }

            manager.updateAppWidget(widgetId, views)
        }
    }

    internal suspend fun updateDockWidgets(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {
        val snap = loadSnapshot(context)
        val totalBlocked = snap.stats.totalAdsBlocked + snap.stats.totalTrackersBlocked
        val adBlockOn = snap.settings.adBlockEnabled
        val engine = snap.settings.searchEngine

        ids.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_quick_dock)
            views.setImageViewResource(R.id.widget_dock_engine_logo, engineDrawable(engine))
            views.setTextViewText(R.id.widget_dock_search_hint, "Cari di ${engine.label}…")
            views.setTextViewText(R.id.widget_dock_blocked_count, formatCompact(totalBlocked))
            views.setTextColor(
                R.id.widget_dock_blocked_count,
                if (adBlockOn) Color.parseColor("#FF34D399") else Color.parseColor("#FFCBD5E1")
            )
            views.setInt(
                R.id.widget_dock_shield,
                "setBackgroundResource",
                if (adBlockOn) R.drawable.widget_bg_badge_on else R.drawable.widget_bg_badge_off
            )

            views.setOnClickPendingIntent(
                R.id.widget_dock_search,
                actionIntent(context, ACTION_QUICK_SEARCH, 1100 + widgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_dock_shield,
                actionIntent(context, ACTION_OPEN_SHIELD, 1200 + widgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_dock_incognito,
                actionIntent(context, ACTION_NEW_INCOGNITO, 1300 + widgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_dock_float,
                actionIntent(context, ACTION_OPEN_FLOATING_OVERLAY, 1400 + widgetId)
            )

            manager.updateAppWidget(widgetId, views)
        }
    }

    private fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun viewUrlIntent(context: Context, url: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(url)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun engineDrawable(engine: SearchEngine): Int = when (engine) {
        SearchEngine.GOOGLE -> R.drawable.ic_google_logo
        SearchEngine.DUCKDUCKGO -> R.drawable.ic_duckduckgo_logo
        SearchEngine.BRAVE -> R.drawable.ic_brave_logo
        SearchEngine.STARTPAGE -> R.drawable.ic_startpage_logo
    }

    private fun formatCompact(value: Long): String = when {
        value >= 1_000_000L -> String.format("%.1fjt", value / 1_000_000.0).replace(".0", "")
        value >= 1_000L -> String.format("%.1frb", value / 1_000.0).replace(".0", "")
        else -> value.toString()
    }

    private data class WidgetSnapshot(
        val settings: PrivacySettings,
        val stats: AdBlockStats,
        val bookmarks: List<BookmarkEntry>
    )
}
