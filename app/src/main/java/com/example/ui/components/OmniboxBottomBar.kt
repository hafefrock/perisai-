package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BookmarkEntry
import com.example.data.local.HistoryEntry
import com.example.data.local.SearchEngine
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.engine.UrlSafety
import com.example.ui.BrowserTab
import com.example.ui.theme.LocalPerisaiExtras

@Composable
fun OmniboxBottomBar(
    tab: BrowserTab,
    tabCount: Int,
    adBlockEnabled: Boolean,
    searchEngine: SearchEngine,
    isAtTop: Boolean = false,
    onOmniboxClick: () -> Unit,
    onShieldClick: () -> Unit,
    onReloadOrStop: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onTabsClick: () -> Unit,
    onMenuClick: () -> Unit,
    onSwipeTab: (next: Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extras = LocalPerisaiExtras.current
    val haptic = LocalHapticFeedback.current
    val swipeThresholdPx = with(LocalDensity.current) { 52.dp.toPx() }
    val isHttps = UrlSafety.isHttps(tab.url)
    val hostText = if (tab.isNewTab) {
        "Cari di ${searchEngine.label}"
    } else {
        UrlSafety.displayUrl(tab.url)
    }

    val insets = if (isAtTop) WindowInsets.statusBars else WindowInsets.navigationBars

    Surface(
        color = extras.acrylicSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(insets)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!isAtTop) {
                ProgressOrDivider(tab, extras)
            }

            if (tab.isNewTab) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onHome,
                        modifier = Modifier.testTag("nav_home_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Home,
                            contentDescription = "Beranda",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    TabsCountButton(
                        tab = tab,
                        tabCount = tabCount,
                        onClick = onTabsClick
                    )
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier.testTag("nav_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Menu lainnya",
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isNarrowWindow = maxWidth < 310.dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp, end = 2.dp, top = if (isNarrowWindow) 2.dp else 4.dp, bottom = if (isNarrowWindow) 2.dp else 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrowWindow) 0.dp else 2.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            enabled = tab.canGoBack || !tab.isNewTab,
                            modifier = Modifier.testTag("nav_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali",
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Windows 11 crisp 6dp flat address box with 1dp hairline stroke
                        Surface(
                            onClick = onOmniboxClick,
                            shape = RoundedCornerShape(6.dp),
                            color = extras.urlBarSurface,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .heightIn(min = if (isNarrowWindow) 38.dp else 42.dp)
                                .pointerInput(tab.id, tabCount) {
                                    var totalDrag = 0f
                                    var triggered = false
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            totalDrag = 0f
                                            triggered = false
                                        },
                                        onHorizontalDrag = { _, dragAmount ->
                                            totalDrag += dragAmount
                                            if (!triggered && kotlin.math.abs(totalDrag) > swipeThresholdPx) {
                                                triggered = true
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSwipeTab(totalDrag < 0f)
                                            }
                                        }
                                    )
                                }
                                .border(
                                    width = 1.dp,
                                    color = if (tab.isIncognito) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    } else {
                                        extras.cardBorder
                                    },
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .testTag("omnibox_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = if (isNarrowWindow) 8.dp else 10.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isNarrowWindow) 4.dp else 6.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        tab.isIncognito -> Icons.Rounded.VisibilityOff
                                        isHttps -> Icons.Outlined.Lock
                                        else -> Icons.Outlined.LockOpen
                                    },
                                    contentDescription = "Status keamanan",
                                    tint = when {
                                        tab.isIncognito -> MaterialTheme.colorScheme.primary
                                        isHttps -> extras.shieldGreen
                                        else -> extras.warning
                                    },
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = hostText,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!isNarrowWindow) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable(onClick = onShieldClick)
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("omnibox_shield_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (adBlockEnabled) Icons.Rounded.Shield else Icons.Outlined.Shield,
                                                contentDescription = "Perisai Iklan",
                                                tint = if (adBlockEnabled) extras.shieldGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            if (adBlockEnabled && tab.totalBlocked > 0) {
                                                Text(
                                                    text = tab.totalBlocked.toString(),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                    color = extras.shieldGreen
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                    TabsCountButton(
                        tab = tab,
                        tabCount = tabCount,
                        onClick = onTabsClick
                    )

                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier.testTag("nav_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Menu lainnya",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    }
                }
            }

            if (isAtTop) {
                ProgressOrDivider(tab, extras)
            }
        }
    }
}

@Composable
private fun ProgressOrDivider(
    tab: BrowserTab,
    extras: com.example.ui.theme.PerisaiExtras
) {
    if (tab.isLoading && tab.progress in 1..99) {
        LinearProgressIndicator(
            progress = { tab.progress / 100f },
            color = MaterialTheme.colorScheme.primary,
            trackColor = extras.dividerSubtle,
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
        )
    } else {
        HorizontalDivider(color = extras.dividerSubtle, thickness = 1.dp)
    }
}

@Composable
private fun TabsCountButton(
    tab: BrowserTab,
    tabCount: Int,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag("nav_tabs_button")
    ) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 22.dp, minHeight = 22.dp)
                .border(
                    width = 1.5.dp,
                    color = if (tab.isIncognito) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    shape = RoundedCornerShape(4.dp)
                )
                .padding(horizontal = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (tabCount > 99) "∞" else tabCount.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                softWrap = false,
                color = if (tab.isIncognito) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
fun RestoreToolbarPill(
    hostLabel: String,
    isIncognito: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalPerisaiExtras.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = extras.acrylicSurface,
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(
                width = 1.dp,
                color = if (isIncognito) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                } else {
                    extras.controlBorderStrong
                },
                shape = RoundedCornerShape(8.dp)
            )
            .testTag("restore_toolbar_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                contentDescription = "Tampilkan bilah navigasi",
                tint = if (isIncognito) MaterialTheme.colorScheme.primary else extras.shieldGreen,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = hostLabel.ifBlank { "Menu" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OmniboxEditorOverlay(
    input: String,
    isIncognito: Boolean,
    searchEngine: SearchEngine,
    bookmarks: List<BookmarkEntry>,
    history: List<HistoryEntry>,
    onInputChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalPerisaiExtras.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val query = input.trim().lowercase()
    val matchingBookmarks = remember(query, bookmarks) {
        if (query.isEmpty()) bookmarks.take(4)
        else bookmarks.filter {
            it.title.lowercase().contains(query) || it.url.lowercase().contains(query)
        }.take(4)
    }
    val matchingHistory = remember(query, history, isIncognito) {
        if (isIncognito) emptyList()
        else if (query.isEmpty()) history.take(5)
        else history.filter {
            it.title.lowercase().contains(query) || it.url.lowercase().contains(query)
        }.take(5)
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxWidth()
            .background(fluentMicaBrush())
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top input bar with Windows 11 active bottom accent line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("omnibox_editor_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Tutup kolom pencarian"
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .border(1.dp, extras.controlBorderStrong, RoundedCornerShape(6.dp))
                ) {
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .padding(start = 14.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = input,
                                onValueChange = onInputChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Go
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = { onSubmit(input) }
                                ),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (input.isEmpty()) {
                                            Text(
                                                text = "Cari di ${searchEngine.label} atau URL…",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focusRequester)
                                    .testTag("omnibox_text_field")
                            )

                            if (input.isNotEmpty()) {
                                IconButton(
                                    onClick = { onInputChange("") },
                                    modifier = Modifier.testTag("omnibox_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Hapus teks",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }

            HorizontalDivider(color = extras.dividerSubtle)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (input.isNotBlank()) {
                    item {
                        SuggestionRow(
                            title = input.trim(),
                            subtitle = searchEngine.label,
                            icon = Icons.Outlined.Search,
                            iconRes = searchEngineLogoRes(searchEngine),
                            onClick = { onSubmit(input) }
                        )
                    }
                }

                if (matchingBookmarks.isNotEmpty()) {
                    item {
                        SectionLabel("Markah")
                    }
                    items(matchingBookmarks, key = { "bm_${it.id}" }) { bm ->
                        SuggestionRow(
                            title = bm.title,
                            subtitle = bm.url,
                            icon = Icons.Outlined.StarOutline,
                            onClick = { onSubmit(bm.url) }
                        )
                    }
                }

                if (matchingHistory.isNotEmpty()) {
                    item {
                        SectionLabel("Riwayat")
                    }
                    items(matchingHistory, key = { "hi_${it.id}" }) { entry ->
                        SuggestionRow(
                            title = entry.title,
                            subtitle = entry.url,
                            icon = Icons.Outlined.History,
                            onClick = { onSubmit(entry.url) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp)
    )
}

@Composable
private fun SuggestionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconRes: Int? = null,
    onClick: () -> Unit
) {
    val extras = LocalPerisaiExtras.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, extras.cardBorder, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
    }
}
