package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.PopupWindow
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.data.local.AccentColor
import com.example.data.local.ThemeMode
import com.example.ui.theme.LocalPerisaiExtras
import com.example.ui.theme.PerisaiTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class RecorderPillPhase {
    READY,
    COUNTDOWN,
    RECORDING,
    PAUSED
}

/**
 * Displays the draggable recording control pill inside a separate PopupWindow surface
 * so PixelCopy capturing the Activity window never includes the floating controls in the MP4 video.
 */
@Composable
fun FloatingRecorderPopup(
    visible: Boolean,
    phase: RecorderPillPhase,
    countdownSeconds: Int,
    elapsedSeconds: Int,
    isIncognito: Boolean,
    themeMode: ThemeMode,
    accentColor: AccentColor,
    onStart: () -> Unit,
    onCancelCountdown: () -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onClose: () -> Unit
) {
    if (!visible) return

    val hostView = LocalView.current
    val density = LocalDensity.current
    val currentPhase by rememberUpdatedState(phase)
    val currentCountdown by rememberUpdatedState(countdownSeconds)
    val currentElapsed by rememberUpdatedState(elapsedSeconds)
    val currentIncognito by rememberUpdatedState(isIncognito)
    val currentThemeMode by rememberUpdatedState(themeMode)
    val currentAccent by rememberUpdatedState(accentColor)
    val currentOnStart by rememberUpdatedState(onStart)
    val currentOnCancel by rememberUpdatedState(onCancelCountdown)
    val currentOnPause by rememberUpdatedState(onTogglePause)
    val currentOnStop by rememberUpdatedState(onStop)
    val currentOnClose by rememberUpdatedState(onClose)

    val marginPx = remember(density) { with(density) { 12.dp.roundToPx() } }
    val initialTopPx = remember(density) { with(density) { 92.dp.roundToPx() } }

    DisposableEffect(hostView) {
        val context = hostView.context
        val rootContainer = DraggablePopupFrame(context)
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                PerisaiTheme(
                    isIncognito = currentIncognito,
                    themeMode = currentThemeMode,
                    accentColor = currentAccent
                ) {
                    RecordingControlPill(
                        phase = currentPhase,
                        countdownSeconds = currentCountdown,
                        elapsedSeconds = currentElapsed,
                        onStart = { currentOnStart() },
                        onCancelCountdown = { currentOnCancel() },
                        onTogglePause = { currentOnPause() },
                        onStop = { currentOnStop() },
                        onClose = { currentOnClose() }
                    )
                }
            }
        }
        rootContainer.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Attach host ViewTree owners so ComposeView works properly inside a separate PopupWindow
        rootContainer.setViewTreeLifecycleOwner(hostView.findViewTreeLifecycleOwner())
        rootContainer.setViewTreeViewModelStoreOwner(hostView.findViewTreeViewModelStoreOwner())
        rootContainer.setViewTreeSavedStateRegistryOwner(hostView.findViewTreeSavedStateRegistryOwner())
        composeView.setViewTreeLifecycleOwner(hostView.findViewTreeLifecycleOwner())
        composeView.setViewTreeViewModelStoreOwner(hostView.findViewTreeViewModelStoreOwner())
        composeView.setViewTreeSavedStateRegistryOwner(hostView.findViewTreeSavedStateRegistryOwner())

        val popup = PopupWindow(
            rootContainer,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            isOutsideTouchable = false
            isClippingEnabled = true
            elevation = 0f
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }

        val visibleFrame = Rect()
        hostView.getWindowVisibleDisplayFrame(visibleFrame)
        var currentX = visibleFrame.left + marginPx
        var currentY = (visibleFrame.top + initialTopPx).coerceAtLeast(marginPx)

        rootContainer.onDragDelta = { dx, dy ->
            val frame = Rect()
            hostView.getWindowVisibleDisplayFrame(frame)
            val w = rootContainer.width.takeIf { it > 0 } ?: with(density) { 170.dp.roundToPx() }
            val h = rootContainer.height.takeIf { it > 0 } ?: with(density) { 52.dp.roundToPx() }
            val maxX = (frame.right - w - marginPx).coerceAtLeast(frame.left + marginPx)
            val maxY = (frame.bottom - h - marginPx).coerceAtLeast(frame.top + marginPx)
            currentX = (currentX + dx.roundToInt()).coerceIn(frame.left + marginPx, maxX)
            currentY = (currentY + dy.roundToInt()).coerceIn(frame.top + marginPx, maxY)
            if (popup.isShowing) {
                runCatching { popup.update(currentX, currentY, -1, -1) }
            }
        }

        val showRunnable = Runnable {
            if (hostView.isAttachedToWindow && !popup.isShowing) {
                val frame = Rect()
                hostView.getWindowVisibleDisplayFrame(frame)
                val approxWidth = with(density) { 180.dp.roundToPx() }
                currentX = (frame.right - approxWidth - marginPx).coerceAtLeast(frame.left + marginPx)
                currentY = (frame.top + initialTopPx).coerceAtLeast(frame.top + marginPx)
                runCatching {
                    popup.showAtLocation(hostView, Gravity.TOP or Gravity.START, currentX, currentY)
                }
            }
        }
        hostView.post(showRunnable)

        onDispose {
            hostView.removeCallbacks(showRunnable)
            runCatching {
                if (popup.isShowing) popup.dismiss()
            }
        }
    }
}

private class DraggablePopupFrame(context: Context) : FrameLayout(context) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var dragging = false

    var onDragDelta: ((dx: Float, dy: Float) -> Unit)? = null

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = ev.rawX
                downRawY = ev.rawY
                lastRawX = ev.rawX
                lastRawY = ev.rawY
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - downRawX
                val dy = ev.rawY - downRawY
                if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                    dragging = true
                    lastRawX = ev.rawX
                    lastRawY = ev.rawY
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
            }
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (dragging) {
                    val dx = event.rawX - lastRawX
                    val dy = event.rawY - lastRawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    onDragDelta?.invoke(dx, dy)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    dragging = false
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }
}

@Composable
fun RecordingControlPill(
    phase: RecorderPillPhase,
    countdownSeconds: Int,
    elapsedSeconds: Int,
    onStart: () -> Unit,
    onCancelCountdown: () -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalPerisaiExtras.current
    val transition = rememberInfiniteTransition(label = "rec_pulse")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (phase == RecorderPillPhase.RECORDING) 0.3f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_dot_alpha"
    )

    val mins = elapsedSeconds / 60
    val secs = elapsedSeconds % 60
    val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = extras.acrylicSurface,
        shadowElevation = 6.dp,
        tonalElevation = 0.dp,
        modifier = modifier
            .border(1.dp, extras.cardBorder, RoundedCornerShape(26.dp))
            .testTag("recording_control_pill")
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = "Geser panel rekam",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .padding(start = 2.dp)
                    .size(18.dp)
            )

            when (phase) {
                RecorderPillPhase.READY -> {
                    IconButton(
                        onClick = onStart,
                        modifier = Modifier.testTag("recording_start_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FiberManualRecord,
                            contentDescription = "Mulai rekam tab",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Rekam",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("recording_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup kontrol rekam",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                RecorderPillPhase.COUNTDOWN -> {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = countdownSeconds.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onError
                        )
                    }
                    Text(
                        text = "Mulai…",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                    IconButton(
                        onClick = onCancelCountdown,
                        modifier = Modifier.testTag("recording_cancel_countdown_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Batalkan hitungan mundur",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                RecorderPillPhase.RECORDING,
                RecorderPillPhase.PAUSED -> {
                    val isPaused = phase == RecorderPillPhase.PAUSED
                    val dotColor = if (isPaused) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                    Box(
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(9.dp)
                            .alpha(dotAlpha)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = if (isPaused) "Jeda $timerText" else timerText,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.testTag("recording_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (isPaused) "Lanjutkan rekaman" else "Jeda rekaman",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onStop,
                        modifier = Modifier.testTag("recording_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Hentikan rekaman",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
