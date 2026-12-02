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

private val OhanaDarkColorScheme = darkColorScheme(
    primary = HotPink,
    onPrimary = Color.White,
    primaryContainer = DeepMagenta,
    onPrimaryContainer = BlushPink,
    secondary = ChampagneGold,
    onSecondary = ObsidianBlack,
    secondaryContainer = Color(0xFF423217),
    onSecondaryContainer = ChampagneGold,
    tertiary = HotPinkGlow,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = IvoryBackground,
    surface = ObsidianSurface,
    onSurface = IvoryBackground,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = SoftRose,
    outline = Color(0xFF5D344A),
    error = CrimsonAlert,
    onError = Color.White
)

private val OhanaLightColorScheme = lightColorScheme(
    primary = DeepMagenta,
    onPrimary = Color.White,
    primaryContainer = BlushPink,
    onPrimaryContainer = RoyalMagenta,
    secondary = WarmGold,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFF4DC),
    onSecondaryContainer = Color(0xFF4F380B),
    tertiary = HotPink,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = ObsidianBlack,
    surface = IvorySurface,
    onSurface = ObsidianBlack,
    surfaceVariant = BlushPink,
    onSurfaceVariant = PlumSlate,
    outline = Color(0xFFE3BFD1),
    error = CrimsonAlert,
    onError = Color.White
)

val OhanaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun OhanaTalkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) OhanaDarkColorScheme else OhanaLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = OhanaTypography,
        shapes = OhanaShapes,
        content = content
    )
}
