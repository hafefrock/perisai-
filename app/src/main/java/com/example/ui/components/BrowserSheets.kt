package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CustomFilterRule
import com.example.engine.BlockCategory
import com.example.engine.CommunityFilterStatus
import com.example.engine.UrlSafety
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.BrowserTab
import com.example.ui.TAB_WORKSPACES
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalPerisaiExtras

@Composable
fun TabsSwitcherSheet(
    tabs: List<BrowserTab>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewNormalTab: () -> Unit,
    onNewNormalTabInGroup: (groupName: String) -> Unit = { onNewNormalTab() },
    onSetTabGroup: (tabId: String, groupName: String) -> Unit = { _, _ -> },
    onNewIncognitoTab: () -> Unit,
    onCloseAllNormal: () -> Unit = {},
    onWipeAllIncognito: () -> Unit,
    onOpenInSplitView: (tabId: String) -> Unit = {},
    onOpenInFloatingWindow: (tabId: String) -> Unit = {}
) {
    val extras = LocalPerisaiExtras.current
    val activeTab = tabs.firstOrNull { it.id == activeTabId }
    var showIncognito by remember(activeTab?.isIncognito) { mutableStateOf(activeTab?.isIncognito == true) }
    var selectedGroup by remember { mutableStateOf("Semua") }

    val normalTabs = tabs.filter { !it.isIncognito }
    val incognitoTabs = tabs.filter { it.isIncognito }
    val filteredNormalTabs = if (selectedGroup == "Semua") {
        normalTabs
    } else {
        normalTabs.filter { it.groupName == selectedGroup }
    }
    val displayed = if (showIncognito) incognitoTabs else filteredNormalTabs

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 300.dp, max = 560.dp)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Kelola Tab",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (showIncognito && incognitoTabs.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onWipeAllIncognito,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("sheet_wipe_all_incognito")
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hapus Semua", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else if (!showIncognito && normalTabs.any { !it.isNewTab }) {
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onCloseAllNormal,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("sheet_close_all_normal")
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tutup Semua", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Windows 11 segmented switcher with active bottom accent indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, extras.cardBorder, RoundedCornerShape(8.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            TabGroupSegment(
                label = "Normal (${normalTabs.size})",
                selected = !showIncognito,
                icon = Icons.Outlined.Public,
                onClick = { showIncognito = false },
                modifier = Modifier.weight(1f).testTag("tab_segment_normal")
            )
            TabGroupSegment(
                label = "Incognito (${incognitoTabs.size})",
                selected = showIncognito,
                icon = Icons.Rounded.VisibilityOff,
                onClick = { showIncognito = true },
                modifier = Modifier.weight(1f).testTag("tab_segment_incognito")
            )
        }

        if (!showIncognito) {
            val chipScroll = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(chipScroll),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val filterOptions = listOf("Semua") + TAB_WORKSPACES
                filterOptions.forEach { group ->
                    val count = if (group == "Semua") normalTabs.size
                    else normalTabs.count { it.groupName == group }
                    FluentOptionChip(
                        label = "$group ($count)",
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = group },
                        modifier = Modifier.testTag("workspace_chip_${group.lowercase().replace(" ", "_")}")
                    )
                }
            }
        }

        if (displayed.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (showIncognito) Icons.Rounded.VisibilityOff else Icons.Outlined.Public,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = when {
                            showIncognito -> "Tidak ada tab Incognito"
                            selectedGroup != "Semua" -> "Belum ada tab di grup $selectedGroup"
                            else -> "Tidak ada tab"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(displayed, key = { it.id }) { tab ->
                    TabPreviewCard(
                        tab = tab,
                        isActive = tab.id == activeTabId,
                        onClick = { onSelectTab(tab.id) },
                        onClose = { onCloseTab(tab.id) },
                        onChangeGroup = { newGroup -> onSetTabGroup(tab.id, newGroup) },
                        onOpenInSplit = { onOpenInSplitView(tab.id) },
                        onOpenInFloating = { onOpenInFloatingWindow(tab.id) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = {
                    val targetGroup = if (selectedGroup == "Semua") "Umum" else selectedGroup
                    onNewNormalTabInGroup(targetGroup)
                },
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .border(1.dp, extras.controlBorderStrong, RoundedCornerShape(6.dp))
                    .testTag("sheet_new_normal_tab")
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tab Baru", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Button(
                onClick = onNewIncognitoTab,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("sheet_new_incognito_tab")
            ) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Incognito", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun TabGroupSegment(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalPerisaiExtras.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        tonalElevation = 0.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(
                if (selected) Modifier.border(1.dp, extras.cardBorder, RoundedCornerShape(6.dp))
                else Modifier
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.4f)
                        .height(2.5.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
private fun TabPreviewCard(
    tab: BrowserTab,
    isActive: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
    onChangeGroup: (String) -> Unit = {},
    onOpenInSplit: () -> Unit = {},
    onOpenInFloating: () -> Unit = {}
) {
    val extras = LocalPerisaiExtras.current
    var showGroupMenu by remember { mutableStateOf(false) }
    val borderColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        extras.cardBorder
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (tab.isIncognito) Color(0xFF232329) else MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(width = if (isActive) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(8.dp))
    ) {
        Column(
            modifier = Modifier.padding(start = 10.dp, top = 2.dp, bottom = 10.dp, end = 2.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (tab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Outlined.Public,
                    contentDescription = null,
                    tint = if (tab.isIncognito) Color(0xFFB4A0FF) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = tab.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (tab.isIncognito) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup tab",
                        tint = if (tab.isIncognito) Color(0xFFC2C2CC) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = if (tab.isNewTab) "Halaman Awal" else UrlSafety.displayUrl(tab.url),
                style = MaterialTheme.typography.labelSmall,
                color = if (tab.isIncognito) Color(0xFFC2C2CC) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!tab.isIncognito) {
                    Box {
                        Surface(
                            onClick = { showGroupMenu = true },
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.testTag("tab_group_badge")
                        ) {
                            Text(
                                text = tab.groupName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showGroupMenu,
                            onDismissRequest = { showGroupMenu = false }
                        ) {
                            TAB_WORKSPACES.forEach { group ->
                                DropdownMenuItem(
                                    text = { Text(group) },
                                    onClick = {
                                        showGroupMenu = false
                                        onChangeGroup(group)
                                    }
                                )
                            }
                        }
                    }
                }
                if (tab.totalBlocked > 0) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = extras.shieldGreenContainer
                    ) {
                        Text(
                            text = "${tab.totalBlocked} diblokir",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.shieldGreen,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Quick multi-window actions per tab (proportional single-line labels so they never wrap)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenInSplit,
                    shape = RoundedCornerShape(4.dp),
                    color = if (tab.isIncognito) Color(0xFF31313A) else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_card_split_${tab.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Splitscreen,
                            contentDescription = "Buka di Split View",
                            tint = if (tab.isIncognito) Color(0xFFB4A0FF) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Split",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.sp
                            ),
                            color = if (tab.isIncognito) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    onClick = onOpenInFloating,
                    shape = RoundedCornerShape(4.dp),
                    color = if (tab.isIncognito) Color(0xFF31313A) else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_card_float_${tab.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureInPictureAlt,
                            contentDescription = "Buka di jendela mengambang",
                            tint = if (tab.isIncognito) Color(0xFFB4A0FF) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Float",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.sp
                            ),
                            color = if (tab.isIncognito) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdBlockShieldSheet(
    tab: BrowserTab,
    adBlockEnabled: Boolean,
    isCurrentSiteAllowlisted: Boolean,
    totalAdsAllTime: Long,
    totalTrackersAllTime: Long,
    customRules: List<CustomFilterRule>,
    communityFilterStatus: CommunityFilterStatus = CommunityFilterStatus(),
    communityFiltersEnabled: Boolean = true,
    hideCookieBanners: Boolean = true,
    onToggleGlobalAdBlock: (Boolean) -> Unit,
    onToggleSiteAllowlist: () -> Unit,
    onToggleCommunityFilters: (Boolean) -> Unit = {},
    onToggleHideCookieBanners: (Boolean) -> Unit = {},
    onRefreshCommunityFilters: () -> Unit = {},
    onAddRule: (domain: String, isAllowlist: Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit
) {
    val extras = LocalPerisaiExtras.current
    val currentHost = UrlSafety.extractHost(tab.url)
    var ruleDomainInput by remember { mutableStateOf("") }
    var addAsAllowlist by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            FluentCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(extras.shieldGreenContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (adBlockEnabled) Icons.Rounded.Shield else Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = extras.shieldGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Perisai Iklan",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (currentHost.isNotBlank()) currentHost else "Global",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    FluentSwitch(
                        checked = adBlockEnabled,
                        onCheckedChange = onToggleGlobalAdBlock,
                        checkedColor = extras.shieldGreen,
                        modifier = Modifier.testTag("sheet_adblock_global_switch")
                    )
                }

                if (currentHost.isNotBlank() && adBlockEnabled) {
                    HorizontalDivider(color = extras.dividerSubtle)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = currentHost,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        FluentSwitch(
                            checked = !isCurrentSiteAllowlisted,
                            onCheckedChange = { onToggleSiteAllowlist() },
                            checkedColor = extras.shieldGreen,
                            modifier = Modifier.testTag("sheet_site_shield_switch")
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShieldMetricBox(
                    label = "Iklan",
                    value = tab.adsBlocked.toString(),
                    accent = extras.shieldGreen,
                    modifier = Modifier.weight(1f)
                )
                ShieldMetricBox(
                    label = "Pelacak",
                    value = tab.trackersBlocked.toString(),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID")) }
            val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID")) }
            val subtitle = when {
                communityFilterStatus.isUpdating -> "Mengunduh EasyList & EasyPrivacy…"
                communityFilterStatus.lastError != null -> "Gagal: ${communityFilterStatus.lastError}"
                communityFilterStatus.totalDomainCount > 0 -> {
                    val countText = numberFmt.format(communityFilterStatus.totalDomainCount)
                    val dateText = if (communityFilterStatus.lastUpdatedMs > 0L) {
                        " • ${dateFmt.format(Date(communityFilterStatus.lastUpdatedMs))}"
                    } else ""
                    "$countText domain aktif$dateText"
                }
                else -> "Belum diunduh • ketuk Perbarui"
            }
            FluentCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EasyList & EasyPrivacy",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (communityFilterStatus.lastError != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = onRefreshCommunityFilters,
                        enabled = !communityFilterStatus.isUpdating,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("refresh_community_filters_button")
                    ) {
                        if (communityFilterStatus.isUpdating) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Perbarui", style = MaterialTheme.typography.labelMedium)
                    }
                }
                HorizontalDivider(color = extras.dividerSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Aktifkan Filter Komunitas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    FluentSwitch(
                        checked = communityFiltersEnabled,
                        onCheckedChange = onToggleCommunityFilters,
                        checkedColor = extras.shieldGreen,
                        modifier = Modifier.testTag("sheet_community_filters_switch")
                    )
                }
                HorizontalDivider(color = extras.dividerSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sembunyikan Banner Cookie",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    FluentSwitch(
                        checked = hideCookieBanners,
                        onCheckedChange = onToggleHideCookieBanners,
                        checkedColor = extras.shieldGreen,
                        modifier = Modifier.testTag("sheet_cookie_banners_switch")
                    )
                }
            }
        }

        if (!tab.isIncognito && tab.recentBlockedHosts.isNotEmpty()) {
            item {
                Text(
                    text = "Baru Diblokir",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                FluentCard {
                    tab.recentBlockedHosts.take(8).forEachIndexed { idx, item ->
                        if (idx > 0) HorizontalDivider(color = extras.dividerSubtle)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Block,
                                    contentDescription = null,
                                    tint = if (item.category == BlockCategory.AD) extras.shieldGreen else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = item.host,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (item.category == BlockCategory.AD) "Iklan" else "Pelacak",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Aturan Filter Kustom",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentOptionChip(
                    label = "Blokir Domain",
                    selected = !addAsAllowlist,
                    onClick = { addAsAllowlist = false }
                )
                FluentOptionChip(
                    label = "Izinkan Situs",
                    selected = addAsAllowlist,
                    onClick = { addAsAllowlist = true }
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = ruleDomainInput,
                    onValueChange = { ruleDomainInput = it },
                    placeholder = { Text("contoh: ads.situs.com") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onAddRule(ruleDomainInput, addAsAllowlist)
                        ruleDomainInput = ""
                    },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(54.dp)
                ) {
                    Text("Tambah")
                }
            }
        }

        items(customRules, key = { it.id }) { rule ->
            FluentCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (rule.isAllowlist) Icons.Outlined.CheckCircle else Icons.Outlined.Block,
                        contentDescription = null,
                        tint = if (rule.isAllowlist) extras.shieldGreen else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rule.domain,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (rule.isAllowlist) "Diizinkan" else "Diblokir",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Hapus aturan",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShieldMetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    FluentCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
