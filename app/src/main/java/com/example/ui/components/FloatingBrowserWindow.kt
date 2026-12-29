package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.SouthEast
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.engine.UrlSafety
import com.example.ui.BrowserTab
import com.example.ui.theme.LocalPerisaiExtras
import kotlin.math.roundToInt

/**
 * Draggable and resizable in-app floating mini-browser window with minimize-to-bubble support.
 * Requires zero overlay permissions and stays clamped inside the active window/split-screen bounds.
 */
@Composable
fun FloatingBrowserWindow(
    tab: BrowserTab,
    isMinimized: Boolean,
    widthDp: Float,
    heightDp: Float,
    offsetXDp: Float,
    offsetYDp: Float,
    onBoundsChange: (widthDp: Float?, heightDp: Float?, offsetXDp: Float?, offsetYDp: Float?) -> Unit,
    onToggleMinimize: (Boolean) -> Unit,
    onMaximize: () -> Unit,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val extras = LocalPerisaiExtras.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = maxWidth.value.coerceAtLeast(220f)
        val containerH = maxHeight.value.coerceAtLeast(220f)

        val minW = 200f.coerceAtMost(containerW - 12f)
        val maxW = (containerW - 12f).coerceAtLeast(minW)
        val minH = 190f.coerceAtMost(containerH - 12f)
        val maxH = (containerH - 12f).coerceAtLeast(minH)

        var wDp by remember(tab.id) { mutableFloatStateOf(widthDp.coerceIn(minW, maxW)) }
        var hDp by remember(tab.id) { mutableFloatStateOf(heightDp.coerceIn(minH, maxH)) }
        var xDp by remember(tab.id) {
            val boundW = if (isMinimized) 140f else wDp
            mutableFloatStateOf(offsetXDp.coerceIn(4f, (containerW - boundW - 4f).coerceAtLeast(4f)))
        }
        var yDp by remember(tab.id) {
            val boundH = if (isMinimized) 56f else hDp
            mutableFloatStateOf(offsetYDp.coerceIn(4f, (containerH - boundH - 4f).coerceAtLeast(4f)))
        }
        var isResizing by remember { mutableStateOf(false) }

        val currentContainerW by rememberUpdatedState(containerW)
        val currentContainerH by rememberUpdatedState(containerH)
        val currentMinW by rememberUpdatedState(minW)
        val currentMinH by rememberUpdatedState(minH)
        val currentOnBoundsChange by rememberUpdatedState(onBoundsChange)

        // Clamp cleanly when container dimensions or minimized mode change (never mid-drag)
        LaunchedEffect(containerW, containerH, isMinimized) {
            wDp = wDp.coerceIn(minW, maxW)
            hDp = hDp.coerceIn(minH, maxH)
            val boundW = if (isMinimized) 140f else wDp
            val boundH = if (isMinimized) 56f else hDp
            xDp = xDp.coerceIn(4f, (containerW - boundW - 4f).coerceAtLeast(4f))
            yDp = yDp.coerceIn(4f, (containerH - boundH - 4f).coerceAtLeast(4f))
        }

        if (isMinimized) {
            // Compact draggable bubble to restore or close the floating window
            Surface(
                onClick = { onToggleMinimize(false) },
                shape = RoundedCornerShape(24.dp),
                color = extras.acrylicSurface,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            with(density) { xDp.dp.roundToPx() },
                            with(density) { yDp.dp.roundToPx() }
                        )
                    }
                    .minimumInteractiveComponentSize()
                    .border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .pointerInput(tab.id) {
                        detectDragGestures(
                            onDragEnd = { currentOnBoundsChange(null, null, xDp, yDp) },
                            onDragCancel = { currentOnBoundsChange(null, null, xDp, yDp) },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val dxDp = with(density) { dragAmount.x.toDp().value }
                                val dyDp = with(density) { dragAmount.y.toDp().value }
                                xDp = (xDp + dxDp).coerceIn(4f, (currentContainerW - 140f).coerceAtLeast(4f))
                                yDp = (yDp + dyDp).coerceIn(4f, (currentContainerH - 56f).coerceAtLeast(4f))
                            }
                        )
                    }
                    .testTag("floating_browser_bubble")
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (tab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Outlined.PictureInPictureAlt,
                        contentDescription = "Pulihkan jendela mengambang",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (tab.isNewTab) "Mini" else UrlSafety.extractHost(tab.url).ifBlank { "Mini" },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("floating_bubble_close")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Tutup jendela mengambang",
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        } else {
            // Full resizable floating window
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.background,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            with(density) { xDp.dp.roundToPx() },
                            with(density) { yDp.dp.roundToPx() }
                        )
                    }
                    .width(wDp.dp)
                    .height(hDp.dp)
                    .border(
                        width = if (isResizing) 2.dp else 1.25.dp,
                        color = if (isResizing || tab.isIncognito) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            extras.controlBorderStrong
                        },
                        shape = RoundedCornerShape(10.dp)
                    )
                    .testTag("floating_browser_window")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Draggable title bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .background(extras.acrylicSurface)
                                .pointerInput(tab.id) {
                                    detectDragGestures(
                                        onDragEnd = { currentOnBoundsChange(null, null, xDp, yDp) },
                                        onDragCancel = { currentOnBoundsChange(null, null, xDp, yDp) },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val dxDp = with(density) { dragAmount.x.toDp().value }
                                            val dyDp = with(density) { dragAmount.y.toDp().value }
                                            xDp = (xDp + dxDp).coerceIn(4f, (currentContainerW - wDp - 4f).coerceAtLeast(4f))
                                            yDp = (yDp + dyDp).coerceIn(4f, (currentContainerH - hDp - 4f).coerceAtLeast(4f))
                                        }
                                    )
                                }
                                .padding(start = 4.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = "Geser jendela mengambang",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Icon(
                                imageVector = when {
                                    tab.isIncognito -> Icons.Rounded.VisibilityOff
                                    tab.isNewTab -> Icons.Outlined.PictureInPictureAlt
                                    UrlSafety.isHttps(tab.url) -> Icons.Outlined.Lock
                                    else -> Icons.Outlined.LockOpen
                                },
                                contentDescription = null,
                                tint = when {
                                    tab.isIncognito -> MaterialTheme.colorScheme.primary
                                    !tab.isNewTab && UrlSafety.isHttps(tab.url) -> extras.shieldGreen
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .padding(start = 2.dp, end = 4.dp)
                                    .size(13.dp)
                            )
                            Text(
                                text = if (tab.isNewTab) "Jendela Mini" else UrlSafety.displayUrl(tab.url).ifBlank { tab.title },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onToggleMinimize(true) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("floating_minimize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Remove,
                                    contentDescription = "Kecilkan ke gelembung",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = onMaximize,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("floating_maximize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInFull,
                                    contentDescription = "Perbesar ke tab penuh",
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("floating_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Tutup jendela mengambang",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // Compact navigation strip inside floating window
                        if (!tab.isNewTab) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 34.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    enabled = tab.canGoBack,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("floating_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Kembali di jendela mini",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = tab.title.ifBlank { UrlSafety.extractHost(tab.url) },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onReload,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("floating_reload_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Muat ulang jendela mini",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        // WebView content area
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp))
                        ) {
                            content()
                        }
                    }

                    // Live size indicator while dragging corner handle
                    AnimatedVisibility(
                        visible = isResizing,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = extras.acrylicSurface,
                            shadowElevation = 4.dp,
                            modifier = Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                RoundedCornerShape(6.dp)
                            )
                        ) {
                            Text(
                                text = "${wDp.roundToInt()} × ${hDp.roundToInt()} dp",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Bottom-right corner resize grip handle
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(36.dp)
                            .clip(RoundedCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                            .background(
                                if (isResizing) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                else extras.acrylicSurface.copy(alpha = 0.88f)
                            )
                            .semantics { contentDescription = "Tarik sudut untuk mengubah ukuran jendela mengambang" }
                            .pointerInput(tab.id) {
                                detectDragGestures(
                                    onDragStart = { isResizing = true },
                                    onDragEnd = {
                                        isResizing = false
                                        currentOnBoundsChange(wDp, hDp, null, null)
                                    },
                                    onDragCancel = {
                                        isResizing = false
                                        currentOnBoundsChange(wDp, hDp, null, null)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val dxDp = with(density) { dragAmount.x.toDp().value }
                                        val dyDp = with(density) { dragAmount.y.toDp().value }
                                        val nextMaxW = (currentContainerW - xDp - 4f).coerceAtLeast(currentMinW)
                                        val nextMaxH = (currentContainerH - yDp - 4f).coerceAtLeast(currentMinH)
                                        wDp = (wDp + dxDp).coerceIn(currentMinW, nextMaxW)
                                        hDp = (hDp + dyDp).coerceIn(currentMinH, nextMaxH)
                                    }
                                )
                            }
                            .testTag("floating_resize_handle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SouthEast,
                            contentDescription = null,
                            tint = if (isResizing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
