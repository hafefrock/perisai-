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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.UserScriptEntry
import com.example.engine.UrlSafety
import com.example.engine.UserScriptEngine
import com.example.ui.BrowserTab
import com.example.ui.ConsoleLogItem
import com.example.ui.NetworkLogItem
import com.example.ui.theme.LocalPerisaiExtras
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DevToolsSheet(
    tab: BrowserTab,
    consoleLogs: List<ConsoleLogItem>,
    networkLogs: List<NetworkLogItem>,
    userScripts: List<UserScriptEntry>,
    onEvaluateJs: (String) -> Unit,
    onClearConsole: () -> Unit,
    onClearNetwork: () -> Unit,
    onReloadTab: () -> Unit
) {
    val extras = LocalPerisaiExtras.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var jsInput by remember { mutableStateOf("") }
    val consoleListState = rememberLazyListState()
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 0 && consoleLogs.isNotEmpty()) {
            consoleListState.scrollToItem(consoleLogs.lastIndex)
        }
    }
    LaunchedEffect(consoleLogs.size) {
        if (selectedTab == 0 && consoleLogs.isNotEmpty()) {
            val lastVisible = consoleListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (consoleLogs.lastIndex - lastVisible <= 3) {
                consoleListState.animateScrollToItem(consoleLogs.lastIndex)
            }
        }
    }

    val matchingScriptsCount = remember(userScripts, tab.url) {
        UserScriptEngine.matchingScripts(userScripts, tab.url).size
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 340.dp, max = 560.dp)
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "DevTools",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectedTab == 0 && consoleLogs.isNotEmpty()) {
                    IconButton(
                        onClick = onClearConsole,
                        modifier = Modifier.testTag("devtools_clear_console")
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "Bersihkan log console")
                    }
                } else if (selectedTab == 1 && networkLogs.isNotEmpty()) {
                    IconButton(
                        onClick = onClearNetwork,
                        modifier = Modifier.testTag("devtools_clear_network")
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "Bersihkan log jaringan")
                    }
                }
                IconButton(
                    onClick = onReloadTab,
                    enabled = !tab.isNewTab,
                    modifier = Modifier.testTag("devtools_reload_tab")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Muat ulang tab")
                }
            }
        }

        // Tab Switcher (scrollable so high log counts never clip Info on narrow screens)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FluentOptionChip(
                label = "Console (${consoleLogs.size})",
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("devtools_tab_console")
            )
            FluentOptionChip(
                label = "Network (${networkLogs.size})",
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("devtools_tab_network")
            )
            FluentOptionChip(
                label = "Info",
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                modifier = Modifier.testTag("devtools_tab_info")
            )
        }

        if (tab.isIncognito) {
            FluentCard {
                Text(
                    text = "Log Console & Network dinonaktifkan di mode Incognito demi privasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        when (selectedTab) {
            0 -> {
                if (consoleLogs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateBlock(
                            icon = Icons.Outlined.Terminal,
                            title = "Belum ada log console"
                        )
                    }
                } else {
                    LazyColumn(
                        state = consoleListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 330.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, extras.cardBorder, RoundedCornerShape(8.dp)),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(consoleLogs, key = { it.id }) { entry ->
                            val levelColor = when (entry.level) {
                                "ERR" -> MaterialTheme.colorScheme.error
                                "WARN" -> MaterialTheme.colorScheme.tertiary
                                "RES" -> extras.shieldGreen
                                "CMD" -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = entry.level,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = levelColor
                                    )
                                    Text(
                                        text = entry.source,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = timeFormatter.format(Date(entry.timestamp)),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                                Text(
                                    text = entry.message,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp
                                    ),
                                    color = if (entry.level == "ERR") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                                HorizontalDivider(color = extras.dividerSubtle)
                            }
                        }
                    }
                }

                // JS expression bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = jsInput,
                        onValueChange = { jsInput = it },
                        placeholder = {
                            Text(
                                "document.title",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                            )
                        },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        singleLine = true,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("devtools_js_input")
                    )
                    FilledTonalIconButton(
                        onClick = {
                            if (jsInput.isNotBlank()) {
                                onEvaluateJs(jsInput)
                                jsInput = ""
                            }
                        },
                        enabled = !tab.isNewTab && jsInput.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("devtools_js_run_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Jalankan JavaScript")
                    }
                }
            }

            1 -> {
                if (networkLogs.isEmpty()) {
                    EmptyStateBlock(
                        icon = Icons.Outlined.Wifi,
                        title = "Belum ada request tercatat"
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 390.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(networkLogs, key = { it.id }) { req ->
                            val badgeColor = when (req.status) {
                                "BLOKIR" -> MaterialTheme.colorScheme.error
                                "LOKAL" -> MaterialTheme.colorScheme.tertiary
                                else -> extras.shieldGreen
                            }
                            FluentCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(badgeColor.copy(alpha = 0.14f))
                                            .padding(horizontal = 6.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = req.status,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = badgeColor
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = req.host,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = req.path,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = timeFormatter.format(Date(req.timestamp)),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                FluentCard {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InfoRow("Judul", tab.title)
                        HorizontalDivider(color = extras.dividerSubtle)
                        InfoRow("URL", if (tab.isNewTab) "Tab Baru" else tab.url)
                        HorizontalDivider(color = extras.dividerSubtle)
                        InfoRow("Host", UrlSafety.extractHost(tab.url).ifBlank { if (tab.isLocalFile) "perisai.localhost" else "-" })
                        HorizontalDivider(color = extras.dividerSubtle)
                        InfoRow(
                            "Mode",
                            when {
                                tab.localProjectTreeUri != null -> "Proyek Lokal (SAF)"
                                tab.localHtmlUri != null -> "File HTML Lokal"
                                tab.isIncognito -> "Incognito"
                                else -> "Web Normal"
                            }
                        )
                        HorizontalDivider(color = extras.dividerSubtle)
                        InfoRow("Userscript Cocok", "$matchingScriptsCount skrip aktif")
                        HorizontalDivider(color = extras.dividerSubtle)
                        InfoRow("Iklan/Pelacak Diblokir", "${tab.totalBlocked} pada halaman ini")
                    }
                }
                Spacer(Modifier.size(4.dp))
                Button(
                    onClick = onReloadTab,
                    enabled = !tab.isNewTab,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("devtools_info_reload_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Muat Ulang Halaman")
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
