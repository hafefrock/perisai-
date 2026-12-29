package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.AccentColor
import com.example.data.local.ThemeMode

@Immutable
data class PerisaiExtras(
    val isIncognito: Boolean = false,
    val isDark: Boolean = false,
    val shieldGreen: Color = FluentGreenLight,
    val shieldGreenContainer: Color = FluentGreenContainerLight,
    val warning: Color = FluentAmberLight,
    val urlBarSurface: Color = WinLightSurface,
    val dividerSubtle: Color = WinLightDivider,
    val cardBorder: Color = WinLightBorder,
    val controlBorderStrong: Color = WinLightBorderStrong,
    val acrylicSurface: Color = WinLightSurface.copy(alpha = 0.94f),
    val micaTopTint: Color = WinLightMicaTop
)

val LocalPerisaiExtras = staticCompositionLocalOf { PerisaiExtras() }

// Windows 11 Fluent 2 crisp radius ramp: 4dp / 6dp / 8dp / 12dp
val PerisaiShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

fun accentPreviewColor(accent: AccentColor, dark: Boolean): Color = when (accent) {
    AccentColor.BLUE -> if (dark) AccentBlueDark else AccentBlueLight
    AccentColor.TEAL -> if (dark) AccentTealDark else AccentTealLight
    AccentColor.PURPLE -> if (dark) AccentPurpleDark else AccentPurpleLight
    AccentColor.GREEN -> if (dark) AccentGreenDark else AccentGreenLight
}

@Composable
fun PerisaiTheme(
    isIncognito: Boolean = false,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentColor: AccentColor = AccentColor.BLUE,
    systemDarkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val isDark = isIncognito || when (themeMode) {
        ThemeMode.SYSTEM -> systemDarkTheme
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val (primary, container) = when {
        isIncognito -> WinIncognitoAccent to WinIncognitoContainer
        isDark -> when (accentColor) {
            AccentColor.BLUE -> AccentBlueDark to AccentBlueContainerDark
            AccentColor.TEAL -> AccentTealDark to AccentTealContainerDark
            AccentColor.PURPLE -> AccentPurpleDark to AccentPurpleContainerDark
            AccentColor.GREEN -> AccentGreenDark to AccentGreenContainerDark
        }
        else -> when (accentColor) {
            AccentColor.BLUE -> AccentBlueLight to AccentBlueContainerLight
            AccentColor.TEAL -> AccentTealLight to AccentTealContainerLight
            AccentColor.PURPLE -> AccentPurpleLight to AccentPurpleContainerLight
            AccentColor.GREEN -> AccentGreenLight to AccentGreenContainerLight
        }
    }

    val colorScheme = when {
        isIncognito -> darkColorScheme(
            primary = primary,
            onPrimary = WinIncognitoOnAccent,
            primaryContainer = container,
            onPrimaryContainer = WinIncognitoInk,
            secondary = FluentGreenDark,
            onSecondary = Color(0xFF0A1F0A),
            secondaryContainer = FluentGreenContainerDark,
            onSecondaryContainer = Color(0xFFDFF6DD),
            tertiary = WinIncognitoAccent,
            background = WinIncognitoBg,
            onBackground = WinIncognitoInk,
            surface = WinIncognitoSurface,
            onSurface = WinIncognitoInk,
            surfaceVariant = WinIncognitoSurfaceSubtle,
            onSurfaceVariant = WinIncognitoMuted,
            surfaceContainerLowest = WinIncognitoBg,
            surfaceContainerLow = WinIncognitoSurface,
            surfaceContainer = WinIncognitoSurfaceSubtle,
            surfaceContainerHigh = WinIncognitoSurfaceHigh,
            outline = WinIncognitoBorder,
            outlineVariant = WinIncognitoDivider,
            error = FluentRedDark,
            onError = Color(0xFF2B0A0D)
        )
        isDark -> darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF0A0A0A),
            primaryContainer = container,
            onPrimaryContainer = WinDarkInk,
            secondary = FluentGreenDark,
            onSecondary = Color(0xFF0A1F0A),
            secondaryContainer = FluentGreenContainerDark,
            onSecondaryContainer = Color(0xFFDFF6DD),
            tertiary = primary,
            background = WinDarkBg,
            onBackground = WinDarkInk,
            surface = WinDarkSurface,
            onSurface = WinDarkInk,
            surfaceVariant = WinDarkSurfaceSubtle,
            onSurfaceVariant = WinDarkInkMuted,
            surfaceContainerLowest = WinDarkBg,
            surfaceContainerLow = WinDarkSurface,
            surfaceContainer = WinDarkSurfaceSubtle,
            surfaceContainerHigh = WinDarkSurfaceHigh,
            outline = WinDarkBorder,
            outlineVariant = WinDarkDivider,
            error = FluentRedDark,
            onError = Color(0xFF2B0A0D)
        )
        else -> lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = container,
            onPrimaryContainer = WinLightInk,
            secondary = FluentGreenLight,
            onSecondary = Color.White,
            secondaryContainer = FluentGreenContainerLight,
            onSecondaryContainer = Color(0xFF0A3D0A),
            tertiary = primary,
            background = WinLightBg,
            onBackground = WinLightInk,
            surface = WinLightSurface,
            onSurface = WinLightInk,
            surfaceVariant = WinLightSurfaceSubtle,
            onSurfaceVariant = WinLightInkMuted,
            surfaceContainerLowest = WinLightSurface,
            surfaceContainerLow = WinLightSurface,
            surfaceContainer = WinLightSurfaceSubtle,
            surfaceContainerHigh = WinLightSurfaceHigh,
            outline = WinLightBorder,
            outlineVariant = WinLightDivider,
            error = FluentRedLight,
            onError = Color.White
        )
    }

    val extras = when {
        isIncognito -> PerisaiExtras(
            isIncognito = true,
            isDark = true,
            shieldGreen = FluentGreenDark,
            shieldGreenContainer = FluentGreenContainerDark,
            warning = FluentAmberDark,
            urlBarSurface = WinIncognitoSurfaceSubtle,
            dividerSubtle = WinIncognitoDivider,
            cardBorder = WinIncognitoBorder,
            controlBorderStrong = Color(0x28FFFFFF),
            acrylicSurface = WinIncognitoSurface.copy(alpha = 0.94f),
            micaTopTint = WinIncognitoMicaTop
        )
        isDark -> PerisaiExtras(
            isIncognito = false,
            isDark = true,
            shieldGreen = FluentGreenDark,
            shieldGreenContainer = FluentGreenContainerDark,
            warning = FluentAmberDark,
            urlBarSurface = WinDarkSurfaceSubtle,
            dividerSubtle = WinDarkDivider,
            cardBorder = WinDarkBorder,
            controlBorderStrong = WinDarkBorderStrong,
            acrylicSurface = WinDarkSurface.copy(alpha = 0.94f),
            micaTopTint = WinDarkMicaTop
        )
        else -> PerisaiExtras(
            isIncognito = false,
            isDark = false,
            shieldGreen = FluentGreenLight,
            shieldGreenContainer = FluentGreenContainerLight,
            warning = FluentAmberLight,
            urlBarSurface = WinLightSurface,
            dividerSubtle = WinLightDivider,
            cardBorder = WinLightBorder,
            controlBorderStrong = WinLightBorderStrong,
            acrylicSurface = WinLightSurfaceAlt.copy(alpha = 0.95f),
            micaTopTint = WinLightMicaTop
        )
    }

    CompositionLocalProvider(LocalPerisaiExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = PerisaiShapes,
            content = content
        )
    }
}
