package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SovereignNavy,
    onPrimary = Color.White,
    primaryContainer = MistBlue,
    onPrimaryContainer = SovereignNavyDeep,
    secondary = HeraldicGold,
    onSecondary = Color.White,
    secondaryContainer = HeraldicGoldSoft,
    onSecondaryContainer = Color(0xFF473107),
    tertiary = RoyalCrimson,
    onTertiary = Color.White,
    tertiaryContainer = RoyalCrimsonSoft,
    onTertiaryContainer = Color(0xFF4E1019),
    background = ParchmentCanvas,
    onBackground = InkCharcoal,
    surface = AlabasterCard,
    onSurface = InkCharcoal,
    surfaceVariant = WarmStoneContainer,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = AlabasterCard,
    surfaceContainerLow = Color(0xFFFBF9F4),
    surfaceContainer = WarmStoneContainer,
    surfaceContainerHigh = WarmStoneHigh,
    surfaceContainerHighest = WarmStoneBorder,
    outline = WarmStoneBorder,
    outlineVariant = Color(0xFFE7E1D2),
)

private val DarkColorScheme = darkColorScheme(
    primary = IceBlue,
    onPrimary = SovereignNavyDeep,
    primaryContainer = SovereignNavyLight,
    onPrimaryContainer = MistBlue,
    secondary = HeraldicGoldDark,
    onSecondary = Color(0xFF332300),
    secondaryContainer = HeraldicGoldContainerDark,
    onSecondaryContainer = HeraldicGoldSoft,
    tertiary = RoyalCrimsonDark,
    onTertiary = Color(0xFF471019),
    tertiaryContainer = RoyalCrimsonContainerDark,
    onTertiaryContainer = RoyalCrimsonSoft,
    background = NightSurface,
    onBackground = IvoryText,
    surface = NightSurfaceContainer,
    onSurface = IvoryText,
    surfaceVariant = NightSurfaceContainerHigh,
    onSurfaceVariant = IvoryMuted,
    surfaceContainerLowest = Color(0xFF0C1018),
    surfaceContainerLow = Color(0xFF141B29),
    surfaceContainer = NightSurfaceContainer,
    surfaceContainerHigh = NightSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF2B3852),
    outline = NightOutline,
    outlineVariant = Color(0xFF273248),
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Parchment"),
    DARK("Night Watch"),
}

@Composable
fun ReformedKnightsTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
