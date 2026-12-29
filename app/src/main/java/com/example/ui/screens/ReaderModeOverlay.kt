package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.ReaderArticle
import com.example.ui.ReaderTheme

@Composable
fun ReaderModeOverlay(
    article: ReaderArticle,
    fontSizeSp: Float,
    theme: ReaderTheme,
    onFontSizeChange: (Float) -> Unit,
    onThemeChange: (ReaderTheme) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when (theme) {
        ReaderTheme.LIGHT -> Color(0xFFF9F9F9)
        ReaderTheme.SEPIA -> Color(0xFFF4ECD8)
        ReaderTheme.DARK -> Color(0xFF202020)
    }
    val inkColor = when (theme) {
        ReaderTheme.LIGHT -> Color(0xFF1B1B1B)
        ReaderTheme.SEPIA -> Color(0xFF3E2F1C)
        ReaderTheme.DARK -> Color(0xFFF0F0F0)
    }
    val mutedColor = when (theme) {
        ReaderTheme.LIGHT -> Color(0xFF5C5C5C)
        ReaderTheme.SEPIA -> Color(0xFF7B6347)
        ReaderTheme.DARK -> Color(0xFFC2C2C2)
    }
    val dividerColor = inkColor.copy(alpha = 0.08f)

    Surface(
        color = bgColor,
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal Fluent top control bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("reader_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup mode baca",
                        tint = inkColor
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReaderFontButton(label = "A-", inkColor = inkColor) { onFontSizeChange(-2f) }
                    ReaderFontButton(label = "A+", inkColor = inkColor) { onFontSizeChange(+2f) }
                    Spacer(Modifier.size(4.dp))
                    ReaderThemeSwatch(
                        color = Color(0xFFF9F9F9),
                        selected = theme == ReaderTheme.LIGHT,
                        onClick = { onThemeChange(ReaderTheme.LIGHT) }
                    )
                    ReaderThemeSwatch(
                        color = Color(0xFFF4ECD8),
                        selected = theme == ReaderTheme.SEPIA,
                        onClick = { onThemeChange(ReaderTheme.SEPIA) }
                    )
                    ReaderThemeSwatch(
                        color = Color(0xFF202020),
                        selected = theme == ReaderTheme.DARK,
                        onClick = { onThemeChange(ReaderTheme.DARK) }
                    )
                }
            }

            HorizontalDivider(color = dividerColor)

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (article.host.isNotBlank()) {
                                    Text(
                                        text = article.host,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = mutedColor
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = inkColor.copy(alpha = 0.08f)
                                ) {
                                    Text(
                                        text = "~${article.readingMinutes} mnt baca",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = mutedColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = article.title,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = (fontSizeSp + 8f).sp,
                                    lineHeight = (fontSizeSp + 14f).sp
                                ),
                                color = inkColor
                            )
                            if (article.byline.isNotBlank()) {
                                Text(
                                    text = article.byline,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = mutedColor
                                )
                            }
                        }
                    }

                    item {
                        HorizontalDivider(color = dividerColor)
                    }

                    items(article.blocks) { block ->
                        when (block.type) {
                            "h2", "h3" -> Text(
                                text = block.text,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = (fontSizeSp + 3f).sp,
                                    lineHeight = (fontSizeSp + 9f).sp
                                ),
                                color = inkColor
                            )

                            "blockquote" -> Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(inkColor.copy(alpha = 0.04f))
                                    .padding(vertical = 10.dp, horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(24.dp)
                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                                )
                                Text(
                                    text = block.text,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.6f).sp,
                                        fontStyle = FontStyle.Italic
                                    ),
                                    color = mutedColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            "li" -> Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "•",
                                    fontSize = fontSizeSp.sp,
                                    color = mutedColor
                                )
                                Text(
                                    text = block.text,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.55f).sp
                                    ),
                                    color = inkColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            "img" -> {
                                if (!block.imageUrl.isNullOrBlank()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AsyncImage(
                                            model = block.imageUrl,
                                            contentDescription = block.text.ifBlank { "Gambar artikel" },
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(1.dp, dividerColor, RoundedCornerShape(8.dp))
                                        )
                                        if (block.text.isNotBlank()) {
                                            Text(
                                                text = block.text,
                                                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                                color = mutedColor
                                            )
                                        }
                                    }
                                }
                            }

                            "table" -> {
                                if (block.rows.isNotEmpty()) {
                                    val hScroll = rememberScrollState()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(1.dp, inkColor.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                            .horizontalScroll(hScroll)
                                    ) {
                                        block.rows.forEachIndexed { rowIdx, row ->
                                            val isHeader = rowIdx == 0
                                            Row(
                                                modifier = Modifier
                                                    .background(
                                                        if (isHeader) inkColor.copy(alpha = 0.08f)
                                                        else Color.Transparent
                                                    )
                                            ) {
                                                row.forEach { cell ->
                                                    Text(
                                                        text = cell,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontSize = (fontSizeSp - 2f).coerceAtLeast(12f).sp,
                                                            fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal
                                                        ),
                                                        color = inkColor,
                                                        modifier = Modifier
                                                            .widthIn(min = 96.dp, max = 220.dp)
                                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                                    )
                                                }
                                            }
                                            if (rowIdx < block.rows.lastIndex) {
                                                HorizontalDivider(color = dividerColor)
                                            }
                                        }
                                    }
                                }
                            }

                            else -> Text(
                                text = block.text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * 1.62f).sp
                                ),
                                color = inkColor
                            )
                        }
                    }

                    item {
                        Spacer(Modifier.height(32.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderFontButton(
    label: String,
    inkColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, inkColor.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = inkColor
        )
    }
}

@Composable
private fun ReaderThemeSwatch(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(color)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accent else Color(0x55888888),
                    shape = RoundedCornerShape(5.dp)
                )
        )
    }
}
