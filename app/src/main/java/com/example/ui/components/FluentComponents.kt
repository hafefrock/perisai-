package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SearchEngine
import com.example.ui.theme.LocalPerisaiExtras

/**
 * Windows 11 Fluent 2 toggle switch: sleek 44x22dp pill inside a full 48dp accessible hit target.
 */
@Composable
fun FluentSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    checkedColor: Color = MaterialTheme.colorScheme.primary
) {
    val extras = LocalPerisaiExtras.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) checkedColor else Color.Transparent,
        animationSpec = tween(160),
        label = "fluent_switch_track"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) checkedColor else extras.controlBorderStrong,
        animationSpec = tween(160),
        label = "fluent_switch_border"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) {
            if (extras.isDark) Color(0xFF141414) else Color.White
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(160),
        label = "fluent_switch_thumb"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (checked) 14.dp else 12.dp,
        animationSpec = tween(160),
        label = "fluent_switch_thumb_size"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 25.dp else 5.dp,
        animationSpec = tween(160),
        label = "fluent_switch_thumb_offset"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .width(48.dp)
            .height(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(22.dp)
                .clip(CircleShape)
                .background(trackColor)
                .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

/**
 * Windows 11 flat card container with crisp 8dp radius and 1dp hairline border.
 */
@Composable
fun FluentCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    val extras = LocalPerisaiExtras.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, extras.cardBorder, RoundedCornerShape(8.dp))
    ) {
        Column(content = content)
    }
}

/**
 * Windows 11 Fluent 2 compact selectable chip with subtle bottom accent bar when active.
 */
@Composable
fun FluentOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingDotColor: Color? = null,
    leadingIconRes: Int? = null
) {
    val extras = LocalPerisaiExtras.current
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        extras.cardBorder
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (leadingIconRes != null) {
                    Image(
                        painter = painterResource(id = leadingIconRes),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                } else if (leadingDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(leadingDotColor)
                            .border(0.5.dp, Color.Black.copy(alpha = 0.12f), CircleShape)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.55f)
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(1.dp))
                )
            }
        }
    }
}

/**
 * Lightweight vertical Mica-inspired tint brush (zero runtime blur overhead).
 */
@Composable
fun fluentMicaBrush(): Brush {
    val extras = LocalPerisaiExtras.current
    return Brush.verticalGradient(
        colors = listOf(
            extras.micaTopTint,
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
        )
    )
}

fun searchEngineLogoRes(engine: SearchEngine): Int = when (engine) {
    SearchEngine.GOOGLE -> R.drawable.ic_google_logo
    SearchEngine.DUCKDUCKGO -> R.drawable.ic_duckduckgo_logo
    SearchEngine.BRAVE -> R.drawable.ic_brave_logo
    SearchEngine.STARTPAGE -> R.drawable.ic_startpage_logo
}

fun quickDialLogoRes(host: String, title: String): Int? {
    val h = host.lowercase()
    val t = title.lowercase()
    return when {
        h == "google.com" || h.endsWith(".google.com") || t == "google" -> R.drawable.ic_google_logo
        h == "duckduckgo.com" || h.endsWith(".duckduckgo.com") || t == "duckduckgo" -> R.drawable.ic_duckduckgo_logo
        h == "search.brave.com" || h == "brave.com" || h.endsWith(".brave.com") || t == "brave search" -> R.drawable.ic_brave_logo
        h == "startpage.com" || h.endsWith(".startpage.com") || t == "startpage" -> R.drawable.ic_startpage_logo
        else -> null
    }
}
