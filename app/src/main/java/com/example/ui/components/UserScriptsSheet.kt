package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.engine.UserScriptEngine
import com.example.ui.theme.LocalPerisaiExtras

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserScriptsSheet(
    scripts: List<UserScriptEntry>,
    currentUrl: String,
    onToggleEnabled: (id: Long, enabled: Boolean) -> Unit,
    onSave: (id: Long, name: String, hostPattern: String, scriptType: String, code: String, enabled: Boolean) -> Unit,
    onDelete: (id: Long) -> Unit,
    onImportJson: () -> Unit,
    onExportJson: () -> Unit
) {
    val extras = LocalPerisaiExtras.current
    var editorVisible by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<UserScriptEntry?>(null) }

    if (editorVisible) {
        UserScriptEditorDialog(
            initial = editingTarget,
            onDismiss = {
                editorVisible = false
                editingTarget = null
            },
            onSave = { id, name, hostPattern, scriptType, code, enabled ->
                onSave(id, name, hostPattern, scriptType, code, enabled)
                editorVisible = false
                editingTarget = null
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 280.dp, max = 560.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Userscript & CSS",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    editingTarget = null
                    editorVisible = true
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.testTag("add_userscript_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tambah", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onImportJson,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("import_userscripts_button")
            ) {
                Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Impor JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
                onClick = onExportJson,
                enabled = scripts.isNotEmpty(),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_userscripts_button")
            ) {
                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ekspor JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (scripts.isEmpty()) {
            EmptyStateBlock(
                icon = Icons.Outlined.Code,
                title = "Belum ada userscript atau CSS"
            )
            Text(
                text = "Gunakan pola host seperti *, example.com, *.github.com, atau lokal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(scripts, key = { it.id }) { script ->
                    val isMatching = script.enabled && UserScriptEngine.matches(script.hostPattern, currentUrl)
                    val isCss = script.scriptType.equals("CSS", ignoreCase = true)
                    val badgeColor = if (isCss) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    FluentCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editingTarget = script
                                    editorVisible = true
                                }
                                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(badgeColor.copy(alpha = 0.14f))
                                    .border(1.dp, badgeColor.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isCss) "CSS" else "JS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = script.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = script.hostPattern,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isMatching) {
                                        Text(
                                            text = "Aktif di tab ini",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extras.shieldGreen,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            FluentSwitch(
                                checked = script.enabled,
                                onCheckedChange = { onToggleEnabled(script.id, it) }
                            )
                            IconButton(
                                onClick = {
                                    editingTarget = script
                                    editorVisible = true
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Edit skrip",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { onDelete(script.id) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus skrip",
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
private fun UserScriptEditorDialog(
    initial: UserScriptEntry?,
    onDismiss: () -> Unit,
    onSave: (id: Long, name: String, hostPattern: String, scriptType: String, code: String, enabled: Boolean) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var hostPattern by remember(initial) { mutableStateOf(initial?.hostPattern ?: "*") }
    var scriptType by remember(initial) { mutableStateOf(initial?.scriptType ?: "JS") }
    var code by remember(initial) { mutableStateOf(initial?.code.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(10.dp),
        title = { Text(if (initial == null) "Tambah Userscript" else "Edit Userscript") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama skrip") },
                    placeholder = { Text("Contoh: Mode Nyaman") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("userscript_name_input")
                )
                OutlinedTextField(
                    value = hostPattern,
                    onValueChange = { hostPattern = it },
                    label = { Text("Pola Host") },
                    placeholder = { Text("*, example.com, lokal") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("userscript_host_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FluentOptionChip(
                        label = "JavaScript",
                        selected = scriptType == "JS",
                        onClick = { scriptType = "JS" },
                        modifier = Modifier.testTag("userscript_type_js")
                    )
                    FluentOptionChip(
                        label = "Custom CSS",
                        selected = scriptType == "CSS",
                        onClick = { scriptType = "CSS" },
                        modifier = Modifier.testTag("userscript_type_css")
                    )
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text(if (scriptType == "CSS") "Kode CSS" else "Kode JavaScript") },
                    placeholder = {
                        Text(
                            if (scriptType == "CSS") "body { font-size: 16px !important; }"
                            else "console.log('Halo dari Perisai!');"
                        )
                    },
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    ),
                    minLines = 5,
                    maxLines = 10,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("userscript_code_input")
                )
                Spacer(Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tip: Gunakan koma untuk beberapa domain, atau tulis 'lokal' untuk HTML/proyek lokal.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial?.id ?: 0L,
                        name,
                        hostPattern,
                        scriptType,
                        code,
                        initial?.enabled ?: true
                    )
                },
                enabled = code.isNotBlank(),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.testTag("userscript_save_button")
            ) {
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
