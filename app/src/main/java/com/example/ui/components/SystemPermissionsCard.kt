package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.LocalPerisaiExtras

private data class SystemPermissionStatus(
    val label: String,
    val icon: ImageVector,
    val granted: Boolean
)

/**
 * Displays live Android system permission status inside Settings with a one-tap batch
 * runtime permission request and direct shortcuts to Overlay and App Info settings.
 */
@Composable
fun SystemPermissionsCard(
    onOpenExternalSettings: () -> Unit = {},
    onMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val extras = LocalPerisaiExtras.current
    var refreshTick by remember { mutableIntStateOf(0) }

    // Refresh permission badges whenever user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val runtimePermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val batchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        refreshTick++
        val grantedCount = results.values.count { it }
        val total = results.size
        if (grantedCount == total && total > 0) {
            onMessage("Semua izin runtime berhasil diaktifkan.")
        } else {
            onMessage("$grantedCount dari $total izin diberikan. Sisa izin dapat diaktifkan dari Info Aplikasi.")
        }
    }

    val hasCamera = remember(refreshTick) {
        isGranted(context, Manifest.permission.CAMERA)
    }
    val hasMic = remember(refreshTick) {
        isGranted(context, Manifest.permission.RECORD_AUDIO)
    }
    val hasLocation = remember(refreshTick) {
        isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
            isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    val hasNotification = remember(refreshTick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            isGranted(context, Manifest.permission.POST_NOTIFICATIONS)
    }
    val hasOverlay = remember(refreshTick) {
        Settings.canDrawOverlays(context)
    }
    val hasBatteryExemption = remember(refreshTick) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    val items = listOf(
        SystemPermissionStatus("Kamera", Icons.Outlined.CameraAlt, hasCamera),
        SystemPermissionStatus("Mikrofon", Icons.Outlined.Mic, hasMic),
        SystemPermissionStatus("Lokasi", Icons.Outlined.LocationOn, hasLocation),
        SystemPermissionStatus("Notifikasi", Icons.Outlined.Notifications, hasNotification),
        SystemPermissionStatus("Tampil di Atas App (Float)", Icons.Outlined.Layers, hasOverlay),
        SystemPermissionStatus("Bebas Optimasi Baterai", Icons.Outlined.BatteryChargingFull, hasBatteryExemption)
    )

    val missingRuntime = runtimePermissions.filter { !isGranted(context, it) }
    val allGranted = items.all { it.granted }

    FluentCard(modifier = Modifier.testTag("system_permissions_card")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = if (allGranted) extras.shieldGreen else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (allGranted) "Semua izin aktif" else "${items.count { it.granted }}/${items.size} izin aktif",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            items.forEachIndexed { idx, item ->
                if (idx > 0) {
                    HorizontalDivider(color = extras.dividerSubtle)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (item.granted) extras.shieldGreenContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.border(
                            width = 1.dp,
                            color = if (item.granted) extras.shieldGreen.copy(alpha = 0.4f) else extras.cardBorder,
                            shape = RoundedCornerShape(4.dp)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (item.granted) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = if (item.granted) extras.shieldGreen else extras.warning,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (item.granted) "Aktif" else "Belum",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.granted) extras.shieldGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = {
                    if (missingRuntime.isNotEmpty()) {
                        onOpenExternalSettings()
                        batchLauncher.launch(missingRuntime.toTypedArray())
                    } else if (!hasOverlay) {
                        openOverlaySettings(context, onOpenExternalSettings, onMessage)
                    } else if (!hasBatteryExemption) {
                        openBatteryOptimizationSettings(context, onOpenExternalSettings, onMessage)
                    } else {
                        onMessage("Semua izin sistem Android sudah aktif.")
                    }
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("grant_all_permissions_button")
            ) {
                Text(
                    text = when {
                        missingRuntime.isNotEmpty() -> "Izinkan Semua (${missingRuntime.size})"
                        !hasOverlay -> "Aktifkan Izin Overlay"
                        !hasBatteryExemption -> "Aktifkan Bebas Baterai"
                        else -> "Semua Izin Sudah Aktif"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { openOverlaySettings(context, onOpenExternalSettings, onMessage) },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_overlay_settings_button")
                ) {
                    Icon(Icons.Outlined.Layers, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Overlay", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton(
                    onClick = { openAppDetailsSettings(context, onOpenExternalSettings, onMessage) },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_app_info_settings_button")
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Info App", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun isGranted(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

private fun openOverlaySettings(
    context: Context,
    onOpenExternal: () -> Unit,
    onMessage: (String) -> Unit
) {
    onOpenExternal()
    val ok = runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess
    if (!ok) {
        onMessage("Layar izin overlay tidak tersedia di perangkat ini.")
    }
}

private fun openBatteryOptimizationSettings(
    context: Context,
    onOpenExternal: () -> Unit,
    onMessage: (String) -> Unit
) {
    onOpenExternal()
    val ok = runCatching {
        context.startActivity(
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess
    if (!ok) {
        onMessage("Pengaturan baterai tidak tersedia di perangkat ini.")
    }
}

private fun openAppDetailsSettings(
    context: Context,
    onOpenExternal: () -> Unit,
    onMessage: (String) -> Unit
) {
    onOpenExternal()
    val ok = runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess
    if (!ok) {
        onMessage("Info aplikasi tidak dapat dibuka.")
    }
}
