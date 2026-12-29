package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AccentColor
import com.example.data.local.BookmarkEntry
import com.example.data.local.HistoryEntry
import com.example.data.local.PrivacySettings
import com.example.data.local.RecordResolution
import com.example.data.local.SearchEngine
import com.example.data.local.ThemeMode
import com.example.data.local.UserAgentPreset
import com.example.engine.DownloadTaskProgress
import com.example.ui.BrowserTab
import com.example.ui.LongPressContext
import com.example.ui.SessionDownloadItem
import com.example.ui.theme.LocalPerisaiExtras
import com.example.ui.theme.accentPreviewColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OverflowMenuSheet(
    tab: BrowserTab,
    isBookmarked: Boolean,
    hasIncognitoTabs: Boolean,
    isForceDarkWeb: Boolean,
    isKeepAliveActive: Boolean,
    onToggleKeepAlive: (Boolean) -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenReader: () -> Unit,
    onToggleForceDark: () -> Unit,
    onOpenFind: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onClearSiteData: () -> Unit,
    onPinToHome: () -> Unit,
    onWipeIncognito: () -> Unit,
    onOpenLocalHtml: () -> Unit,
    onOpenLocalFolder: () -> Unit,
    isRecordingTab: Boolean,
    isRecorderOpen: Boolean,
    onToggleRecordTab: () -> Unit,
    onOpenRecordings: () -> Unit = {},
    onOpenVideoExportGuide: () -> Unit,
    onOpenUserScripts: () -> Unit,
    onOpenDevTools: () -> Unit,
    onOpenSettings: () -> Unit,
    isSplitViewActive: Boolean = false,
    isFloatingWindowActive: Boolean = false,
    isSystemFloatingActive: Boolean = false,
    onToggleSplitView: () -> Unit = {},
    onToggleFloatingWindow: () -> Unit = {},
    onToggleSystemFloatingWindow: () -> Unit = {},
    onEnterPipMode: () -> Unit = {},
    pageZoomPercent: Int = 100,
    onPageZoomChange: (Int) -> Unit = {}
) {
    val extras = LocalPerisaiExtras.current
    val isWebPage = !tab.isNewTab && !tab.isLocalFile
    val anyMultitaskingActive = isSplitViewActive || isFloatingWindowActive || isSystemFloatingActive
    var showMultitasking by remember(anyMultitaskingActive) { mutableStateOf(anyMultitaskingActive) }
    var showTools by remember(isRecordingTab, isRecorderOpen) { mutableStateOf(isRecordingTab || isRecorderOpen) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Menu Browser",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        // Contextual primary quick-action grid (zero dead buttons, zero duplicate "Markah")
        if (isWebPage) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MenuTile(Icons.Outlined.Add, "Tab Baru", onNewTab, Modifier.weight(1f))
                MenuTile(Icons.Rounded.VisibilityOff, "Incognito", onNewIncognitoTab, Modifier.weight(1f))
                MenuTile(
                    icon = if (isBookmarked) Icons.Rounded.BookmarkAdded else Icons.Outlined.BookmarkAdd,
                    label = if (isBookmarked) "Tersimpan" else "Simpan",
                    onClick = onToggleBookmark,
                    active = isBookmarked,
                    modifier = Modifier.weight(1f)
                )
                MenuTile(Icons.Outlined.Share, "Bagikan", onShare, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MenuTile(Icons.Outlined.Bookmarks, "Markah", onOpenBookmarks, Modifier.weight(1f))
                MenuTile(Icons.Outlined.History, "Riwayat", onOpenHistory, Modifier.weight(1f))
                MenuTile(Icons.Outlined.Download, "Unduhan", onOpenDownloads, Modifier.weight(1f))
                MenuTile(
                    icon = Icons.Outlined.DesktopWindows,
                    label = if (tab.isDesktopMode) "Mobile" else "Desktop",
                    onClick = onToggleDesktopMode,
                    active = tab.isDesktopMode,
                    modifier = Modifier.weight(1f)
                )
            }
        } else if (tab.isLocalFile) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MenuTile(Icons.Outlined.Add, "Tab Baru", onNewTab, Modifier.weight(1f))
                MenuTile(Icons.Rounded.VisibilityOff, "Incognito", onNewIncognitoTab, Modifier.weight(1f))
                MenuTile(Icons.Outlined.Bookmarks, "Markah", onOpenBookmarks, Modifier.weight(1f))
                MenuTile(Icons.Outlined.History, "Riwayat", onOpenHistory, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MenuTile(Icons.Outlined.Download, "Unduhan", onOpenDownloads, Modifier.weight(1f))
                MenuTile(Icons.Outlined.FindInPage, "Cari", onOpenFind, Modifier.weight(1f))
                MenuTile(Icons.AutoMirrored.Outlined.MenuBook, "Mode Baca", onOpenReader, Modifier.weight(1f))
                MenuTile(
                    icon = Icons.Outlined.DesktopWindows,
                    label = if (tab.isDesktopMode) "Mobile" else "Desktop",
                    onClick = onToggleDesktopMode,
                    active = tab.isDesktopMode,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            // Start Page: show only relevant actions cleanly in one balanced row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MenuTile(Icons.Outlined.Add, "Tab Baru", onNewTab, Modifier.weight(1f))
                MenuTile(Icons.Rounded.VisibilityOff, "Incognito", onNewIncognitoTab, Modifier.weight(1f))
                MenuTile(Icons.Outlined.Bookmarks, "Markah", onOpenBookmarks, Modifier.weight(1f))
                MenuTile(Icons.Outlined.History, "Riwayat", onOpenHistory, Modifier.weight(1f))
            }
        }

        // Chrome-style inline Page Zoom control (50% - 200%, tap % to reset)
        FluentCard {
            val isZoomed = pageZoomPercent != 100
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.ZoomIn,
                    contentDescription = null,
                    tint = if (isZoomed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Zoom",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onPageZoomChange((pageZoomPercent - 10).coerceAtLeast(50)) },
                    enabled = pageZoomPercent > 50,
                    modifier = Modifier.testTag("menu_zoom_out")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = "Perkecil zoom",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPageZoomChange(100) }
                        .testTag("menu_zoom_reset")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (isZoomed) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isZoomed) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                else extras.cardBorder,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "$pageZoomPercent%",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (isZoomed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
                IconButton(
                    onClick = { onPageZoomChange((pageZoomPercent + 10).coerceAtMost(200)) },
                    enabled = pageZoomPercent < 200,
                    modifier = Modifier.testTag("menu_zoom_in")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Perbesar zoom",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Essential contextual page actions + Gelap Web switch
        FluentCard {
            var hasPrior = false
            if (tab.isNewTab) {
                MenuListRow(
                    icon = Icons.Outlined.Download,
                    title = "Unduhan",
                    onClick = onOpenDownloads
                )
                hasPrior = true
            }
            if (isWebPage) {
                MenuListRow(
                    icon = Icons.Outlined.FindInPage,
                    title = "Cari di Halaman",
                    onClick = onOpenFind
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    title = "Mode Baca",
                    onClick = onOpenReader
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.ContentCopy,
                    title = "Salin Tautan",
                    onClick = onCopyUrl
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.AddToHomeScreen,
                    title = "Tambah ke Layar Utama",
                    onClick = onPinToHome
                )
                hasPrior = true
            }
            if (hasPrior) HorizontalDivider(color = extras.dividerSubtle)
            SettingSwitchRow(
                title = "Gelap Web",
                checked = isForceDarkWeb,
                onCheckedChange = { onToggleForceDark() }
            )
            if (hasIncognitoTabs) {
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.DeleteSweep,
                    title = "Hapus Semua Sesi Incognito",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onWipeIncognito
                )
            }
        }

        // Collapsible Multitasking section
        FluentCard {
            ExpandableMenuHeader(
                icon = Icons.Outlined.Splitscreen,
                title = "Multitasking",
                badge = if (anyMultitaskingActive) "Aktif" else null,
                expanded = showMultitasking,
                onClick = { showMultitasking = !showMultitasking },
                modifier = Modifier.testTag("menu_section_multitasking")
            )
            AnimatedVisibility(
                visible = showMultitasking,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    HorizontalDivider(color = extras.dividerSubtle)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MenuTile(
                            icon = Icons.Outlined.Splitscreen,
                            label = if (isSplitViewActive) "Tutup Split" else "Split View",
                            onClick = onToggleSplitView,
                            active = isSplitViewActive,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_tile_split_view")
                        )
                        MenuTile(
                            icon = Icons.Outlined.PictureInPictureAlt,
                            label = if (isFloatingWindowActive) "Tutup Mini" else "Mini Win",
                            onClick = onToggleFloatingWindow,
                            active = isFloatingWindowActive,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_tile_floating_window")
                        )
                        MenuTile(
                            icon = Icons.Outlined.OpenInBrowser,
                            label = if (isSystemFloatingActive) "Tutup Float" else "Float Luar",
                            onClick = onToggleSystemFloatingWindow,
                            active = isSystemFloatingActive,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_tile_system_floating")
                        )
                        MenuTile(
                            icon = Icons.Outlined.PictureInPictureAlt,
                            label = "Mode PiP",
                            onClick = onEnterPipMode,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_tile_pip_mode")
                        )
                    }
                }
            }
        }

        // Collapsible Tools & Developer section
        FluentCard {
            ExpandableMenuHeader(
                icon = Icons.Outlined.Build,
                title = "Alat & Pengembang",
                badge = if (isRecordingTab) "Merekam" else null,
                expanded = showTools,
                onClick = { showTools = !showTools },
                modifier = Modifier.testTag("menu_section_tools")
            )
            AnimatedVisibility(
                visible = showTools,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    HorizontalDivider(color = extras.dividerSubtle)
                    MenuListRow(
                        icon = Icons.Outlined.Code,
                        title = "Buka HTML / JSX / TSX Lokal",
                        onClick = onOpenLocalHtml
                    )
                    HorizontalDivider(color = extras.dividerSubtle)
                    MenuListRow(
                        icon = Icons.Outlined.FolderOpen,
                        title = "Buka Folder Proyek",
                        onClick = onOpenLocalFolder
                    )
                    if (!tab.isNewTab || isRecordingTab || isRecorderOpen) {
                        HorizontalDivider(color = extras.dividerSubtle)
                        MenuListRow(
                            icon = if (isRecordingTab) Icons.Rounded.Stop else Icons.Outlined.Videocam,
                            title = when {
                                isRecordingTab -> "Hentikan Rekaman Tab"
                                isRecorderOpen -> "Tutup Kontrol Rekam"
                                else -> "Rekam Tab"
                            },
                            tint = if (isRecordingTab) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            onClick = onToggleRecordTab
                        )
                    }
                    HorizontalDivider(color = extras.dividerSubtle)
                    MenuListRow(
                        icon = Icons.Outlined.VideoLibrary,
                        title = "Rekaman & Ekspor",
                        onClick = onOpenRecordings
                    )
                    HorizontalDivider(color = extras.dividerSubtle)
                    MenuListRow(
                        icon = Icons.Outlined.Code,
                        title = "Userscript & CSS",
                        onClick = onOpenUserScripts
                    )
                    HorizontalDivider(color = extras.dividerSubtle)
                    MenuListRow(
                        icon = Icons.Outlined.Terminal,
                        title = "DevTools",
                        onClick = onOpenDevTools
                    )
                }
            }
        }

        // Primary Settings entry always visible at the bottom
        FluentCard {
            MenuListRow(
                icon = Icons.Outlined.Settings,
                title = "Pengaturan",
                onClick = onOpenSettings
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ExpandableMenuHeader(
    icon: ImageVector,
    title: String,
    badge: String?,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
            contentDescription = if (expanded) "Tutup $title" else "Buka $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun MenuTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false
) {
    val extras = LocalPerisaiExtras.current
    val bgColor = when {
        active && enabled -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        active && enabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        else -> extras.cardBorder
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        tonalElevation = 0.dp,
        modifier = modifier
            .heightIn(min = 66.dp)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    letterSpacing = (-0.1).sp
                ),
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MenuListRow(
    icon: ImageVector,
    title: String,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = if (enabled) tint else tint.copy(alpha = 0.35f)
        )
    }
}

@Composable
fun BookmarksSheet(
    bookmarks: List<BookmarkEntry>,
    onOpenUrl: (String) -> Unit,
    onEdit: (BookmarkEntry) -> Unit,
    onDelete: (Long) -> Unit,
    onAddClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 280.dp, max = 520.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Markah",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = onAddClick, shape = RoundedCornerShape(6.dp)) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tambah", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (bookmarks.isEmpty()) {
            EmptyStateBlock(
                icon = Icons.Outlined.Bookmarks,
                title = "Belum ada markah"
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(bookmarks, key = { it.id }) { bm ->
                    FluentCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(bm.url) }
                                .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(bm.accentHex)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = bm.title.firstOrNull()?.uppercaseChar()?.toString() ?: "W",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bm.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = bm.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onEdit(bm) }) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Edit pintasan",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { onDelete(bm.id) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus markah",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistorySheet(
    history: List<HistoryEntry>,
    onOpenUrl: (String) -> Unit,
    onDelete: (Long) -> Unit,
    onClearAll: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val timeFormatter = remember { SimpleDateFormat("HH:mm • dd MMM", Locale.forLanguageTag("id-ID")) }
    val filteredHistory = remember(history, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) history
        else history.filter {
            it.title.lowercase().contains(q) ||
                it.url.lowercase().contains(q) ||
                it.host.lowercase().contains(q)
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            shape = RoundedCornerShape(10.dp),
            title = { Text("Hapus semua riwayat?") },
            text = { Text("Seluruh catatan kunjungan dari tab normal akan dihapus permanen dari perangkat.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                    },
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }, shape = RoundedCornerShape(6.dp)) { Text("Batal") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 280.dp, max = 520.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Riwayat Normal",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (history.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { confirmClear = true },
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("clear_all_history_button")
                ) {
                    Text("Hapus Semua", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (history.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari riwayat…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Hapus pencarian",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )
        }

        if (filteredHistory.isEmpty()) {
            EmptyStateBlock(
                icon = Icons.Outlined.History,
                title = if (history.isEmpty()) "Riwayat kosong" else "Tidak ditemukan"
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(filteredHistory, key = { it.id }) { entry ->
                    FluentCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(entry.url) }
                                .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${entry.host} • ${timeFormatter.format(Date(entry.visitedAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDelete(entry.id) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus riwayat",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: PrivacySettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentColorChange: (AccentColor) -> Unit,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onUserAgentPresetChange: (UserAgentPreset) -> Unit,
    onAdBlockChange: (Boolean) -> Unit,
    onCosmeticChange: (Boolean) -> Unit,
    onCommunityFiltersChange: (Boolean) -> Unit,
    onHideCookieBannersChange: (Boolean) -> Unit,
    onHttpsOnlyChange: (Boolean) -> Unit,
    onBlockPopupsChange: (Boolean) -> Unit,
    onBlock3pCookiesChange: (Boolean) -> Unit,
    onGpcEnabledChange: (Boolean) -> Unit,
    onAutoWipeChange: (Boolean) -> Unit,
    onAutoWipeOnExitChange: (Boolean) -> Unit,
    onBlockScreenshotsChange: (Boolean) -> Unit,
    onAutoHideToolbarChange: (Boolean) -> Unit,
    onToolbarAtTopChange: (Boolean) -> Unit,
    onForceDarkWebChange: (Boolean) -> Unit,
    onPageZoomChange: (Int) -> Unit = {},
    onBlockSitePermissionsIncognitoChange: (Boolean) -> Unit,
    onRecordResolutionChange: (RecordResolution) -> Unit,
    onRecordFpsChange: (Int) -> Unit,
    onRecordMicAudioChange: (Boolean) -> Unit,
    isKeepAliveActive: Boolean,
    isWakeLockHeld: Boolean,
    onSetKeepAlive: (Boolean) -> Unit,
    onSetWakeLock: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenSitePermissions: () -> Unit,
    onResetStats: () -> Unit,
    onOpenExternalSettings: () -> Unit = {},
    onMessage: (String) -> Unit = {},
    canClearSiteData: Boolean = false,
    onClearSiteData: () -> Unit = {},
    onPinCommandDeckWidget: () -> Unit = {},
    onPinQuickDockWidget: () -> Unit = {}
) {
    val extras = LocalPerisaiExtras.current
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 580.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Pengaturan", style = MaterialTheme.typography.headlineMedium)
        }

        // Group 1: Tampilan (Windows 11 Theme & Accent)
        item {
            SettingSectionLabel("Tampilan")
            FluentCard {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Tema",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FluentOptionChip(
                                label = mode.label,
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                modifier = Modifier.testTag("theme_mode_${mode.id}")
                            )
                        }
                    }
                    HorizontalDivider(color = extras.dividerSubtle)
                    Text(
                        text = "Warna Aksen",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        AccentColor.entries.forEach { accent ->
                            FluentOptionChip(
                                label = accent.label,
                                selected = settings.accentColor == accent,
                                leadingDotColor = accentPreviewColor(accent, extras.isDark),
                                onClick = { onAccentColorChange(accent) },
                                modifier = Modifier.testTag("accent_color_${accent.id}")
                            )
                        }
                    }
                    HorizontalDivider(color = extras.dividerSubtle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Zoom Layar",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Skala teks & tampilan web (50%–200%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${settings.pageZoomPercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (settings.pageZoomPercent != 100) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Slider(
                        value = settings.pageZoomPercent.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw + 5f) / 10f).toInt() * 10
                            onPageZoomChange(snapped.coerceIn(50, 200))
                        },
                        valueRange = 50f..200f,
                        steps = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_zoom_slider")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(80, 100, 120, 150).forEach { preset ->
                            FluentOptionChip(
                                label = if (preset == 100) "100% (Normal)" else "$preset%",
                                selected = settings.pageZoomPercent == preset,
                                onClick = { onPageZoomChange(preset) },
                                modifier = Modifier.testTag("settings_zoom_$preset")
                            )
                        }
                    }
                }
            }
        }

        // Group 2: Mesin Pencari & User-Agent
        item {
            SettingSectionLabel("Penjelajahan")
            FluentCard {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Mesin Pencari",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        SearchEngine.entries.forEach { engine ->
                            FluentOptionChip(
                                label = engine.label,
                                selected = settings.searchEngine == engine,
                                leadingIconRes = searchEngineLogoRes(engine),
                                onClick = { onSearchEngineChange(engine) }
                            )
                        }
                    }
                    HorizontalDivider(color = extras.dividerSubtle)
                    Text(
                        text = "User-Agent",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        UserAgentPreset.entries.forEach { preset ->
                            FluentOptionChip(
                                label = preset.label,
                                selected = settings.userAgentPreset == preset,
                                onClick = { onUserAgentPresetChange(preset) },
                                modifier = Modifier.testTag("ua_preset_${preset.id}")
                            )
                        }
                    }
                }
            }
        }

        // Group 3: Privasi & Perisai
        item {
            SettingSectionLabel("Privasi & Keamanan")
            FluentCard {
                SettingSwitchRow("Pemblokir Iklan & Pelacak", settings.adBlockEnabled, onAdBlockChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Filter Komunitas (EasyList)", settings.communityFiltersEnabled, onCommunityFiltersChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Filter Kosmetik", settings.cosmeticFilterEnabled, onCosmeticChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Sembunyikan Banner Cookie", settings.hideCookieBanners, onHideCookieBannersChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Hanya HTTPS", settings.httpsOnlyEnabled, onHttpsOnlyChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Blokir Pop-up", settings.blockPopupsEnabled, onBlockPopupsChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Blokir Cookie Pihak Ketiga", settings.blockThirdPartyCookies, onBlock3pCookiesChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Sinyal Privasi GPC", settings.gpcEnabled, onGpcEnabledChange)
            }
        }

        // Group 4: Incognito & Data
        item {
            SettingSectionLabel("Sesi & Data")
            FluentCard {
                SettingSwitchRow("Auto-Hapus Incognito", settings.autoWipeIncognitoOnExit, onAutoWipeChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Hapus Data Saat Keluar", settings.autoWipeOnExit, onAutoWipeOnExitChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Kunci Screenshot Incognito", settings.blockScreenshotsInIncognito, onBlockScreenshotsChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Blokir Izin di Incognito", settings.blockSitePermissionsInIncognito, onBlockSitePermissionsIncognitoChange)
            }
        }

        // Group 5: Tata Letak
        item {
            SettingSectionLabel("Bilah & Halaman")
            FluentCard {
                SettingSwitchRow("Sembunyikan Bilah Saat Gulir", settings.autoHideToolbarOnScroll, onAutoHideToolbarChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Bilah Alamat di Atas", settings.toolbarAtTop, onToolbarAtTopChange)
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow("Mode Gelap Situs", settings.forceDarkWeb, onForceDarkWebChange)
            }
        }

        // Group 5a: Rekam Tab & Ekspor MP4
        item {
            SettingSectionLabel("Rekam & Ekspor")
            FluentCard {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Resolusi Rekam Tab",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        RecordResolution.entries.forEach { res ->
                            FluentOptionChip(
                                label = res.label,
                                selected = settings.recordResolution == res,
                                onClick = { onRecordResolutionChange(res) },
                                modifier = Modifier.testTag("record_res_${res.id}")
                            )
                        }
                    }
                    HorizontalDivider(color = extras.dividerSubtle)
                    Text(
                        text = "Frame Rate (FPS)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(15, 24, 30, 60).forEach { fps ->
                            FluentOptionChip(
                                label = "$fps fps",
                                selected = settings.recordFps == fps,
                                onClick = { onRecordFpsChange(fps) },
                                modifier = Modifier.testTag("record_fps_$fps")
                            )
                        }
                    }
                }
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow(
                    title = "Rekam Audio Mikrofon",
                    checked = settings.recordMicAudio,
                    onCheckedChange = onRecordMicAudioChange
                )
            }
        }

        // Group 5b: Latar Belakang (Termux-style Foreground Service & WakeLock)
        item {
            SettingSectionLabel("Latar Belakang")
            FluentCard {
                SettingSwitchRow(
                    title = "Tetap Aktif (Foreground)",
                    checked = isKeepAliveActive,
                    onCheckedChange = onSetKeepAlive
                )
                HorizontalDivider(color = extras.dividerSubtle)
                SettingSwitchRow(
                    title = "Kunci WakeLock CPU",
                    checked = isWakeLockHeld,
                    onCheckedChange = onSetWakeLock
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.BatteryChargingFull,
                    title = "Pengaturan Baterai",
                    onClick = onOpenBatterySettings
                )
            }
        }

        // Group 5c: Izin Sistem Android (one-tap batch grant + Overlay & App Info shortcuts)
        item {
            SettingSectionLabel("Izin Sistem Android")
            SystemPermissionsCard(
                onOpenExternalSettings = onOpenExternalSettings,
                onMessage = onMessage
            )
        }

        // Group 5d: Widget Layar Utama (one-tap launcher pinning)
        item {
            SettingSectionLabel("Widget Layar Utama")
            FluentCard {
                MenuListRow(
                    icon = Icons.Outlined.AddToHomeScreen,
                    title = "Pasang Command Deck (4×2)",
                    onClick = onPinCommandDeckWidget
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.AddToHomeScreen,
                    title = "Pasang Quick Dock (4×1)",
                    onClick = onPinQuickDockWidget
                )
            }
        }

        // Group 6: Tindakan
        item {
            FluentCard {
                if (canClearSiteData) {
                    MenuListRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Hapus Data Situs Ini",
                        onClick = onClearSiteData
                    )
                    HorizontalDivider(color = extras.dividerSubtle)
                }
                MenuListRow(
                    icon = Icons.Outlined.Settings,
                    title = "Kelola Izin Situs",
                    onClick = onOpenSitePermissions
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.DeleteSweep,
                    title = "Reset Statistik",
                    onClick = onResetStats
                )
            }
        }
    }
}

@Composable
private fun SettingSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        FluentSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun AddBookmarkDialog(
    initialTitle: String,
    initialUrl: String,
    dialogTitle: String = "Tambah Pintasan Markah",
    onDismiss: () -> Unit,
    onConfirm: (title: String, url: String) -> Unit
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(10.dp),
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama situs") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp)
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Alamat URL") },
                    placeholder = { Text("https://contoh.com") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp)
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title, url) }, shape = RoundedCornerShape(6.dp)) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = RoundedCornerShape(6.dp)) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun PinToHomeDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String) -> Unit
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle.take(30)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(10.dp),
        title = { Text("Tambah ke Layar Utama") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(30) },
                label = { Text("Nama pintasan") },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.testTag("pin_home_title_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title) },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.testTag("pin_home_confirm_button")
            ) {
                Text("Tambah")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = RoundedCornerShape(6.dp)) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun FindInPageBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onFindPrev: () -> Unit,
    onFindNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalPerisaiExtras.current
    Surface(
        color = extras.acrylicSurface,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, extras.dividerSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Cari di halaman…") },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onFindPrev) {
                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Sebelumnya")
            }
            IconButton(onClick = onFindNext) {
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Berikutnya")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Outlined.Close, contentDescription = "Tutup pencarian")
            }
        }
    }
}

@Composable
fun DownloadsSheet(
    downloads: List<SessionDownloadItem>,
    progressMap: Map<Long, DownloadTaskProgress> = emptyMap(),
    onOpenFolder: () -> Unit,
    onOpenFile: (SessionDownloadItem) -> Unit,
    onPause: (SessionDownloadItem) -> Unit = {},
    onResume: (SessionDownloadItem) -> Unit = {},
    onRetry: (SessionDownloadItem) -> Unit,
    onDelete: (SessionDownloadItem) -> Unit,
    onClearAll: () -> Unit
) {
    val extras = LocalPerisaiExtras.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 260.dp, max = 520.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Unduhan",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = onOpenFolder,
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(vertical = 4.dp)
                        .border(1.dp, extras.cardBorder, RoundedCornerShape(6.dp))
                        .testTag("open_downloads_folder_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Folder", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (downloads.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = onClearAll,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("clear_all_downloads_button")
                    ) {
                        Text("Hapus", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (downloads.isEmpty()) {
            EmptyStateBlock(
                icon = Icons.Outlined.Download,
                title = "Belum ada unduhan"
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(downloads, key = { "${it.isIncognito}_${it.id}" }) { item ->
                    val live = progressMap[item.id]
                    val effectiveStatus = live?.status ?: item.status
                    val downloadedBytes = live?.downloadedBytes ?: item.downloadedBytes
                    val totalBytes = if ((live?.totalBytes ?: 0L) > 0L) live!!.totalBytes else item.sizeBytes
                    val speed = live?.speedBytesPerSec ?: item.speedBytesPerSec

                    val statusLabel = when (effectiveStatus) {
                        "COMPLETED" -> "Selesai"
                        "PAUSED" -> "Dijeda"
                        "FAILED" -> "Gagal"
                        else -> "Mengunduh"
                    }
                    val statusColor = when (effectiveStatus) {
                        "COMPLETED" -> extras.shieldGreen
                        "PAUSED" -> MaterialTheme.colorScheme.tertiary
                        "FAILED" -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val canOpen = effectiveStatus == "COMPLETED" &&
                        (!item.savedUriString.isNullOrBlank() || item.systemDownloadId >= 0L)

                    FluentCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canOpen) { onOpenFile(item) }
                                .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(statusColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (item.isIncognito) Icons.Rounded.VisibilityOff else Icons.Outlined.Download,
                                        contentDescription = if (item.isIncognito) "Unduhan Incognito" else "Unduhan",
                                        tint = statusColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.fileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val detailParts = buildList {
                                        add(statusLabel)
                                        if (downloadedBytes > 0L || totalBytes > 0L) {
                                            val byteText = if (totalBytes > 0L) {
                                                "${formatReadableSize(downloadedBytes)} / ${formatReadableSize(totalBytes)}"
                                            } else {
                                                formatReadableSize(downloadedBytes)
                                            }
                                            add(byteText)
                                        } else {
                                            add(item.host)
                                        }
                                        if (effectiveStatus == "DOWNLOADING" && speed > 0L) {
                                            add("${formatReadableSize(speed)}/dtk")
                                        }
                                    }
                                    Text(
                                        text = detailParts.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                when (effectiveStatus) {
                                    "DOWNLOADING" -> {
                                        IconButton(
                                            onClick = { onPause(item) },
                                            modifier = Modifier.testTag("pause_download_button")
                                        ) {
                                            Icon(
                                                Icons.Outlined.Pause,
                                                contentDescription = "Jeda unduhan",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    "PAUSED" -> {
                                        IconButton(
                                            onClick = { onResume(item) },
                                            modifier = Modifier.testTag("resume_download_button")
                                        ) {
                                            Icon(
                                                Icons.Outlined.PlayArrow,
                                                contentDescription = "Lanjutkan unduhan",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    "FAILED" -> {
                                        IconButton(
                                            onClick = { onRetry(item) },
                                            modifier = Modifier.testTag("retry_download_button")
                                        ) {
                                            Icon(
                                                Icons.Outlined.Refresh,
                                                contentDescription = "Ulangi unduhan",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { onDelete(item) },
                                    modifier = Modifier.testTag("delete_download_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Hapus daftar unduhan",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (effectiveStatus == "DOWNLOADING" || effectiveStatus == "PAUSED") {
                                if (totalBytes > 0L) {
                                    val fraction = (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(end = 10.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                        color = statusColor
                                    )
                                } else if (effectiveStatus == "DOWNLOADING") {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(end = 10.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                        color = statusColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LongPressContextSheet(
    context: LongPressContext,
    onOpenInNewTab: (url: String, incognito: Boolean) -> Unit,
    onCopyUrl: (url: String) -> Unit,
    onSaveImage: (url: String, incognito: Boolean) -> Unit,
    onOpenInSplitView: (url: String, incognito: Boolean) -> Unit = { _, _ -> },
    onOpenInFloatingWindow: (url: String, incognito: Boolean) -> Unit = { _, _ -> }
) {
    val extras = LocalPerisaiExtras.current
    val displayUrl = context.linkUrl ?: context.imageUrl.orEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = displayUrl,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )

        context.linkUrl?.let { link ->
            FluentCard {
                MenuListRow(
                    icon = Icons.Outlined.OpenInNew,
                    title = "Buka di Tab Baru",
                    onClick = { onOpenInNewTab(link, false) }
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "Buka di Incognito",
                    onClick = { onOpenInNewTab(link, true) }
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.Splitscreen,
                    title = "Buka di Split View",
                    onClick = { onOpenInSplitView(link, context.isIncognito) }
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.PictureInPictureAlt,
                    title = "Buka di Jendela Mengambang",
                    onClick = { onOpenInFloatingWindow(link, context.isIncognito) }
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.ContentCopy,
                    title = "Salin Tautan",
                    onClick = { onCopyUrl(link) }
                )
            }
        }

        context.imageUrl?.let { img ->
            FluentCard {
                MenuListRow(
                    icon = Icons.Outlined.Download,
                    title = "Simpan Gambar",
                    onClick = { onSaveImage(img, context.isIncognito) }
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.OpenInNew,
                    title = "Buka Gambar",
                    onClick = { onOpenInNewTab(img, context.isIncognito) }
                )
                HorizontalDivider(color = extras.dividerSubtle)
                MenuListRow(
                    icon = Icons.Outlined.ContentCopy,
                    title = "Salin Tautan Gambar",
                    onClick = { onCopyUrl(img) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun EmptyStateBlock(
    icon: ImageVector,
    title: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleMedium)
        }
    }
}
