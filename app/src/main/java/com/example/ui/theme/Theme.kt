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

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF4AD295),
    onPrimary = Color(0xFF042B1D),
    primaryContainer = Color(0xFF0C4D36),
    onPrimaryContainer = Color(0xFFC5F4DC),
    secondary = MadinahGoldBright,
    onSecondary = Color(0xFF2B2000),
    secondaryContainer = Color(0xFF4C3A06),
    onSecondaryContainer = Color(0xFFFFE59E),
    tertiary = Color(0xFF8CD5B5),
    onTertiary = Color(0xFF093524),
    background = DarkEmeraldBg,
    onBackground = TextPrimaryDark,
    surface = DarkEmeraldSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkEmeraldSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = Color(0xFF2C5B48),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val LightColorScheme = lightColorScheme(
    primary = IslamicGreenDeep,
    onPrimary = Color.White,
    primaryContainer = IslamicGreenLight,
    onPrimaryContainer = IslamicGreenDeep,
    secondary = MadinahGold,
    onSecondary = Color.White,
    secondaryContainer = MadinahGoldContainer,
    onSecondaryContainer = Color(0xFF473300),
    tertiary = IslamicGreenPrimary,
    onTertiary = Color.White,
    tertiaryContainer = IslamicGreenContainer,
    onTertiaryContainer = IslamicGreenDeep,
    background = IvoryBackground,
    onBackground = TextPrimaryLight,
    surface = IvorySurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SoftMintSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = Color(0xFFC7DBD0),
    error = SemanticError,
    onError = Color.White
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MosqueCemeteryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
