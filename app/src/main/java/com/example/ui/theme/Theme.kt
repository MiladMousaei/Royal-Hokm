package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val HokmDarkColorScheme = darkColorScheme(
    primary = RoyalGold,
    onPrimary = ObsidianGreen,
    primaryContainer = EmeraldSurfaceElevated,
    onPrimaryContainer = GoldHighlight,
    secondary = GoldDeep,
    onSecondary = IvoryText,
    secondaryContainer = DeepEmerald,
    onSecondaryContainer = IvoryText,
    tertiary = SuccessEmerald,
    onTertiary = ObsidianGreen,
    background = ObsidianGreen,
    onBackground = IvoryText,
    surface = EmeraldSurface,
    onSurface = IvoryText,
    surfaceVariant = EmeraldSurfaceElevated,
    onSurfaceVariant = IvoryTextMuted,
    outline = GoldMuted,
    outlineVariant = DeepEmerald,
    error = DangerRed,
    onError = IvoryText
)

val HokmShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HokmProTheme(
    tableTheme: TableTheme = TableTheme.EMERALD_VELVET,
    cardTheme: CardTheme = CardTheme.CLASSIC_STANDARD,
    cardBackTheme: CardBackTheme = CardBackTheme.DEFAULT,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalTableTheme provides tableTheme,
        LocalCardTheme provides cardTheme,
        LocalCardBackTheme provides cardBackTheme
    ) {
        MaterialTheme(
            colorScheme = HokmDarkColorScheme,
            typography = HokmTypography,
            shapes = HokmShapes,
            content = content
        )
    }
}
