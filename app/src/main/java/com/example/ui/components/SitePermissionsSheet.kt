package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SitePermissionEntry
import com.example.ui.SitePermissionType
import com.example.ui.theme.LocalPerisaiExtras

@Composable
fun SitePermissionPromptDialog(
    host: String,
    types: List<SitePermissionType>,
    isIncognito: Boolean,
    onAllow: (rememberChoice: Boolean) -> Unit,
    onDeny: (rememberChoice: Boolean) -> Unit
) {
    var rememberChoice by remember(host, types) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { onDeny(false) },
        shape = RoundedCornerShape(10.dp),
        title = {
            Text(
                text = host.ifBlank { "Situs" },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                types.forEach { type ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = permissionIcon(type),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (!isIncognito) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Checkbox(
                            checked = rememberChoice,
                            onCheckedChange = { rememberChoice = it }
                        )
                        Text(
                            text = "Ingat untuk situs ini",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAllow(rememberChoice) },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.testTag("permission_allow_button")
            ) {
                Text("Izinkan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onDeny(rememberChoice) },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.testTag("permission_deny_button")
            ) {
                Text("Tolak")
            }
        }
    )
}

@Composable
fun SitePermissionsSheet(
    permissions: List<SitePermissionEntry>,
    onToggle: (host: String, permissionType: String, allowed: Boolean) -> Unit,
    onDelete: (host: String, permissionType: String) -> Unit,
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
                text = "Izin Situs",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (permissions.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onClearAll,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("clear_all_site_permissions_button")
                ) {
                    Text("Hapus", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (permissions.isEmpty()) {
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
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(34.dp)
                    )
                    Text("Belum ada izin tersimpan", style = MaterialTheme.typography.titleMedium)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(permissions, key = { "${it.host}_${it.permissionType}" }) { entry ->
                    val type = runCatching { SitePermissionType.valueOf(entry.permissionType) }.getOrNull()
                    val statusColor = if (entry.allowed) extras.shieldGreen else MaterialTheme.colorScheme.error
                    FluentCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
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
                                    imageVector = type?.let(::permissionIcon) ?: Icons.Outlined.Security,
                                    contentDescription = type?.label ?: entry.permissionType,
                                    tint = statusColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.host,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${type?.label ?: entry.permissionType} • ${if (entry.allowed) "Diizinkan" else "Ditolak"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            FluentSwitch(
                                checked = entry.allowed,
                                onCheckedChange = { onToggle(entry.host, entry.permissionType, it) }
                            )
                            IconButton(onClick = { onDelete(entry.host, entry.permissionType) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus izin situs",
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

private fun permissionIcon(type: SitePermissionType): ImageVector = when (type) {
    SitePermissionType.CAMERA -> Icons.Outlined.Videocam
    SitePermissionType.MICROPHONE -> Icons.Outlined.Mic
    SitePermissionType.LOCATION -> Icons.Outlined.LocationOn
}
