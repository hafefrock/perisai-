package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BookmarkEntry
import com.example.data.local.SearchEngine
import com.example.ui.components.fluentMicaBrush
import com.example.ui.components.quickDialLogoRes
import com.example.ui.components.searchEngineLogoRes
import com.example.ui.theme.LocalPerisaiExtras

@Composable
fun StartPage(
    isIncognito: Boolean,
    adBlockEnabled: Boolean,
    adsBlockedCount: Long,
    trackersBlockedCount: Long,
    searchEngine: SearchEngine,
    bookmarks: List<BookmarkEntry>,
    hasIncognitoTabs: Boolean,
    onToggleAdBlock: (Boolean) -> Unit,
    onOpenShield: () -> Unit,
    onOpenOmnibox: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenNewIncognitoTab: () -> Unit,
    onWipeIncognito: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAddBookmark: () -> Unit,
    onEditBookmark: (BookmarkEntry) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extras = LocalPerisaiExtras.current
    val totalBlocked = adsBlockedCount + trackersBlockedCount

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(fluentMicaBrush()),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // 1. Slim Windows 11 top header bar
            item {
                MinimalTopHeader(
                    isIncognito = isIncognito,
                    adBlockEnabled = adBlockEnabled,
                    totalBlocked = totalBlocked,
                    hasIncognitoTabs = hasIncognitoTabs,
                    onOpenShield = onOpenShield,
                    onToggleIncognito = onOpenNewIncognitoTab,
                    onWipeIncognito = onWipeIncognito
                )
            }

            // 2. Crisp Windows 11 search box with hairline border & subtle bottom accent indicator
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        onClick = onOpenOmnibox,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .border(
                                width = 1.dp,
                                color = if (isIncognito) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                } else {
                                    extras.controlBorderStrong
                                },
                                shape = RoundedCornerShape(8.dp)
                            )
                            .testTag("start_search_bar")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = searchEngineLogoRes(searchEngine)),
                                    contentDescription = searchEngine.label,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Cari atau ketik URL…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.72f))
                            )
                        }
                    }
                }
            }

            // 3. Fluent 4-column quick-dial shortcut tiles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Pintasan",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Semua",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onOpenBookmarks)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    QuickDialGrid(
                        bookmarks = bookmarks.take(7),
                        onOpenUrl = onOpenUrl,
                        onEditBookmark = onEditBookmark,
                        onAddClick = onOpenAddBookmark
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalTopHeader(
    isIncognito: Boolean,
    adBlockEnabled: Boolean,
    totalBlocked: Long,
    hasIncognitoTabs: Boolean,
    onOpenShield: () -> Unit,
    onToggleIncognito: () -> Unit,
    onWipeIncognito: () -> Unit
) {
    val extras = LocalPerisaiExtras.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (isIncognito) MaterialTheme.colorScheme.primaryContainer
                        else extras.shieldGreenContainer
                    )
                    .border(1.dp, extras.cardBorder, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = if (isIncognito) MaterialTheme.colorScheme.primary else extras.shieldGreen,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = if (isIncognito) "Incognito" else "Perisai",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.size(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isIncognito || hasIncognitoTabs) {
                Surface(
                    onClick = onWipeIncognito,
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(vertical = 4.dp)
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                        .testTag("start_wipe_incognito_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "Hapus sesi incognito",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Hapus",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            } else {
                Surface(
                    onClick = onToggleIncognito,
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(vertical = 4.dp)
                        .border(1.dp, extras.cardBorder, RoundedCornerShape(6.dp))
                        .testTag("quick_incognito_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = "Buka tab incognito",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Incognito",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Surface(
                onClick = onOpenShield,
                shape = RoundedCornerShape(6.dp),
                color = if (adBlockEnabled) extras.shieldGreenContainer else MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .padding(vertical = 4.dp)
                    .border(
                        1.dp,
                        if (adBlockEnabled) extras.shieldGreen.copy(alpha = 0.3f) else extras.cardBorder,
                        RoundedCornerShape(6.dp)
                    )
                    .testTag("adblock_shield_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (adBlockEnabled) Icons.Rounded.Shield else Icons.Outlined.Shield,
                        contentDescription = "Perisai Iklan",
                        tint = if (adBlockEnabled) extras.shieldGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (adBlockEnabled) totalBlocked.toString() else "Off",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (adBlockEnabled) extras.shieldGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickDialGrid(
    bookmarks: List<BookmarkEntry>,
    onOpenUrl: (String) -> Unit,
    onEditBookmark: (BookmarkEntry) -> Unit,
    onAddClick: () -> Unit
) {
    val rows = (bookmarks.map { it as Any? } + listOf(null)).chunked(4)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowItems.forEach { item ->
                    if (item is BookmarkEntry) {
                        QuickDialTile(
                            bookmark = item,
                            onClick = { onOpenUrl(item.url) },
                            onLongClick = { onEditBookmark(item) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        AddShortcutTile(
                            onClick = onAddClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                repeat(4 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickDialTile(
    bookmark: BookmarkEntry,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val extras = LocalPerisaiExtras.current
    val letter = bookmark.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .border(1.dp, extras.cardBorder, RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(vertical = 10.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        val brandLogoRes = quickDialLogoRes(bookmark.host, bookmark.title)
        val isWhiteLogoTile = brandLogoRes == R.drawable.ic_google_logo
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (brandLogoRes != null) Color.White else Color(bookmark.accentHex))
                .then(
                    if (brandLogoRes != null) Modifier.border(1.dp, extras.cardBorder, RoundedCornerShape(8.dp))
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (brandLogoRes != null) {
                Image(
                    painter = painterResource(id = brandLogoRes),
                    contentDescription = bookmark.title,
                    modifier = Modifier.size(if (isWhiteLogoTile) 24.dp else 28.dp)
                )
            } else if (bookmark.title.isBlank()) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = bookmark.host,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Text(
                    text = letter,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
            }
        }
        Text(
            text = bookmark.title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                lineHeight = 13.sp,
                letterSpacing = (-0.2).sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AddShortcutTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalPerisaiExtras.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            .border(1.dp, extras.cardBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 2.dp)
            .testTag("add_bookmark_shortcut"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, extras.cardBorder, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "Tambah pintasan",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = "Tambah",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                lineHeight = 13.sp,
                letterSpacing = (-0.2).sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
