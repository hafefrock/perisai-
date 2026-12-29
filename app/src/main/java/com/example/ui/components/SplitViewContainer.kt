package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.rounded.DragHandle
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.UrlSafety
import com.example.ui.BrowserTab
import com.example.ui.SplitOrientation
import com.example.ui.theme.LocalPerisaiExtras
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Displays two live browser tabs side-by-side (wide/landscape) or stacked (portrait)
 * with a draggable divider, double-tap 50/50 reset, focus border indicator, and quick actions.
 */
@Composable
fun SplitViewContainer(
    activeTab: BrowserTab,
    partnerTab: BrowserTab,
    primaryIsFirst: Boolean,
    splitRatio: Float,
    orientation: SplitOrientation,
    onRatioChange: (Float) -> Unit,
    onFocusTab: (String) -> Unit,
    onSwapPanes: () -> Unit,
    onCycleOrientation: () -> Unit,
    onReloadTab: (String) -> Unit,
    onCloseSplit: () -> Unit,
    modifier: Modifier = Modifier,
    paneContent: @Composable (tab: BrowserTab, isFocused: Boolean) -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val extras = LocalPerisaiExtras.current

    val firstTab = if (primaryIsFirst) activeTab else partnerTab
    val secondTab = if (primaryIsFirst) partnerTab else activeTab
    val firstFocused = firstTab.id == activeTab.id
    val secondFocused = secondTab.id == activeTab.id

    var isDragging by remember { mutableStateOf(false) }
    var snappedMid by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("split_view_container")
    ) {
        val isHorizontal = when (orientation) {
            SplitOrientation.HORIZONTAL -> true
            SplitOrientation.VERTICAL -> false
            SplitOrientation.AUTO -> maxWidth >= 560.dp || (maxWidth > maxHeight * 1.12f)
        }
        val dividerThicknessDp = 16.dp
        val totalAxisPx = with(density) {
            if (isHorizontal) (maxWidth - dividerThicknessDp).coerceAtLeast(100.dp).toPx()
            else (maxHeight - dividerThicknessDp).coerceAtLeast(100.dp).toPx()
        }

        // Keep ratio local while dragging so ViewModel isn't updated every pixel
        var liveRatio by remember { mutableFloatStateOf(splitRatio.coerceIn(0.25f, 0.75f)) }
        LaunchedEffect(splitRatio, isDragging) {
            if (!isDragging) {
                liveRatio = splitRatio.coerceIn(0.25f, 0.75f)
            }
        }

        if (isHorizontal) {
            Row(modifier = Modifier.fillMaxSize()) {
                key(firstTab.id) {
                    SplitPaneFrame(
                        tab = firstTab,
                        isFocused = firstFocused,
                        isHorizontal = true,
                        showSplitControls = firstFocused,
                        onFocus = { onFocusTab(firstTab.id) },
                        onReload = { onReloadTab(firstTab.id) },
                        onSwap = onSwapPanes,
                        onCycleOrientation = onCycleOrientation,
                        onCloseSplit = onCloseSplit,
                        modifier = Modifier
                            .weight(liveRatio)
                            .fillMaxHeight()
                    ) {
                        paneContent(firstTab, firstFocused)
                    }
                }

                SplitResizeDivider(
                    isHorizontal = true,
                    isDragging = isDragging,
                    onDragStart = {
                        isDragging = true
                        snappedMid = abs(liveRatio - 0.5f) < 0.02f
                    },
                    onDragDelta = { dx, _ ->
                        val nextRaw = (liveRatio + dx / totalAxisPx).coerceIn(0.25f, 0.75f)
                        val nearMid = abs(nextRaw - 0.5f) < 0.018f
                        val next = if (nearMid) {
                            if (!snappedMid) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                snappedMid = true
                            }
                            0.5f
                        } else {
                            snappedMid = false
                            nextRaw
                        }
                        liveRatio = next
                    },
                    onDragEnd = {
                        isDragging = false
                        onRatioChange(liveRatio)
                    },
                    onDoubleTapReset = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        liveRatio = 0.5f
                        onRatioChange(0.5f)
                    },
                    modifier = Modifier
                        .width(dividerThicknessDp)
                        .fillMaxHeight()
                )

                key(secondTab.id) {
                    SplitPaneFrame(
                        tab = secondTab,
                        isFocused = secondFocused,
                        isHorizontal = true,
                        showSplitControls = secondFocused,
                        onFocus = { onFocusTab(secondTab.id) },
                        onReload = { onReloadTab(secondTab.id) },
                        onSwap = onSwapPanes,
                        onCycleOrientation = onCycleOrientation,
                        onCloseSplit = onCloseSplit,
                        modifier = Modifier
                            .weight(1f - liveRatio)
                            .fillMaxHeight()
                    ) {
                        paneContent(secondTab, secondFocused)
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                key(firstTab.id) {
                    SplitPaneFrame(
                        tab = firstTab,
                        isFocused = firstFocused,
                        isHorizontal = false,
                        showSplitControls = firstFocused,
                        onFocus = { onFocusTab(firstTab.id) },
                        onReload = { onReloadTab(firstTab.id) },
                        onSwap = onSwapPanes,
                        onCycleOrientation = onCycleOrientation,
                        onCloseSplit = onCloseSplit,
                        modifier = Modifier
                            .weight(liveRatio)
                            .fillMaxWidth()
                    ) {
                        paneContent(firstTab, firstFocused)
                    }
                }

                SplitResizeDivider(
                    isHorizontal = false,
                    isDragging = isDragging,
                    onDragStart = {
                        isDragging = true
                        snappedMid = abs(liveRatio - 0.5f) < 0.02f
                    },
                    onDragDelta = { _, dy ->
                        val nextRaw = (liveRatio + dy / totalAxisPx).coerceIn(0.25f, 0.75f)
                        val nearMid = abs(nextRaw - 0.5f) < 0.018f
                        val next = if (nearMid) {
                            if (!snappedMid) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                snappedMid = true
                            }
                            0.5f
                        } else {
                            snappedMid = false
                            nextRaw
                        }
                        liveRatio = next
                    },
                    onDragEnd = {
                        isDragging = false
                        onRatioChange(liveRatio)
                    },
                    onDoubleTapReset = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        liveRatio = 0.5f
                        onRatioChange(0.5f)
                    },
                    modifier = Modifier
                        .height(dividerThicknessDp)
                        .fillMaxWidth()
                )

                key(secondTab.id) {
                    SplitPaneFrame(
                        tab = secondTab,
                        isFocused = secondFocused,
                        isHorizontal = false,
                        showSplitControls = secondFocused,
                        onFocus = { onFocusTab(secondTab.id) },
                        onReload = { onReloadTab(secondTab.id) },
                        onSwap = onSwapPanes,
                        onCycleOrientation = onCycleOrientation,
                        onCloseSplit = onCloseSplit,
                        modifier = Modifier
                            .weight(1f - liveRatio)
                            .fillMaxWidth()
                    ) {
                        paneContent(secondTab, secondFocused)
                    }
                }
            }
        }

        // Live ratio pill overlay while resizing divider
        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val firstPct = (liveRatio * 100f).roundToInt()
            val secondPct = 100 - firstPct
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = extras.acrylicSurface,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .testTag("split_ratio_badge")
            ) {
                Text(
                    text = "$firstPct% / $secondPct%",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun SplitPaneFrame(
    tab: BrowserTab,
    isFocused: Boolean,
    isHorizontal: Boolean,
    showSplitControls: Boolean,
    onFocus: () -> Unit,
    onReload: () -> Unit,
    onSwap: () -> Unit,
    onCycleOrientation: () -> Unit,
    onCloseSplit: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val extras = LocalPerisaiExtras.current
    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        extras.cardBorder
    }

    Column(
        modifier = modifier
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(8.dp)
            )
            .background(MaterialTheme.colorScheme.background)
            .testTag(if (isFocused) "split_pane_focused" else "split_pane_partner")
    ) {
        // Slim interactive pane header showing focus state and quick controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .background(
                    if (isFocused) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceContainer
                )
                .clickable(onClick = onFocus)
                .padding(start = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = when {
                    tab.isIncognito -> Icons.Rounded.VisibilityOff
                    tab.isNewTab -> Icons.Outlined.Splitscreen
                    UrlSafety.isHttps(tab.url) -> Icons.Outlined.Lock
                    else -> Icons.Outlined.LockOpen
                },
                contentDescription = null,
                tint = when {
                    tab.isIncognito -> MaterialTheme.colorScheme.primary
                    !tab.isNewTab && UrlSafety.isHttps(tab.url) -> extras.shieldGreen
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = if (tab.isNewTab) "Tab Baru" else UrlSafety.displayUrl(tab.url).ifBlank { tab.title },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!tab.isNewTab) {
                IconButton(
                    onClick = {
                        onFocus()
                        onReload()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("split_pane_reload")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Muat ulang panel",
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            if (showSplitControls) {
                IconButton(
                    onClick = onSwap,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("split_swap_button")
                ) {
                    Icon(
                        imageVector = if (isHorizontal) Icons.Outlined.SwapHoriz else Icons.Outlined.SwapVert,
                        contentDescription = "Tukar posisi panel",
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onCycleOrientation,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("split_orientation_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Splitscreen,
                        contentDescription = "Ubah arah layar berbagi",
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(
                    onClick = onCloseSplit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("split_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup layar berbagi",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Actual WebView / StartPage content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            content()
        }
    }
}

@Composable
private fun SplitResizeDivider(
    isHorizontal: Boolean,
    isDragging: Boolean,
    onDragStart: () -> Unit,
    onDragDelta: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit,
    onDoubleTapReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillColor = if (isDragging) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }
    Box(
        modifier = modifier
            .background(
                if (isDragging) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceContainerLowest
            )
            .semantics { contentDescription = "Geser untuk mengubah ukuran panel layar berbagi" }
            .pointerInput(isHorizontal) {
                detectTapGestures(onDoubleTap = { onDoubleTapReset() })
            }
            .pointerInput(isHorizontal) {
                detectDragGestures(
                    onDragStart = { onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    }
                )
            }
            .testTag("split_resize_divider"),
        contentAlignment = Alignment.Center
    ) {
        if (isHorizontal) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(pillColor)
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = null,
                    tint = pillColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
