package dev.ehssan.wallpaperfriends.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

// Brand palette - indigo primary (matches the launcher icon), a cooler blue as
// the secondary accent, and a warm coral for "send" moments so the app has a
// little more personality than a stock Material screen.
val Indigo = Color(0xFF4F46E5)
val IndigoDark = Color(0xFF3730A3)
val SkyBlue = Color(0xFF2B6CEF)
val Coral = Color(0xFFFF6B5E)
val SurfaceLight = Color(0xFFF7F8FC)
val SurfaceDark = Color(0xFF13131A)

private val LightColors = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E1FF),
    onPrimaryContainer = Color(0xFF2A2170),
    secondary = SkyBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1ECFF),
    onSecondaryContainer = Color(0xFF0C2D5E),
    tertiary = Coral,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBD6),
    onTertiaryContainer = Color(0xFF5E150D),
    background = SurfaceLight,
    surface = Color.White,
    surfaceVariant = Color(0xFFEDEEF5),
    onSurfaceVariant = Color(0xFF5B5D6B),
    outline = Color(0xFFC9CBDA),
    error = Color(0xFFE5484D),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC1BBFF),
    onPrimary = IndigoDark,
    primaryContainer = IndigoDark,
    onPrimaryContainer = Color(0xFFE4E1FF),
    secondary = Color(0xFF9EC2FF),
    onSecondary = Color(0xFF0C2D5E),
    secondaryContainer = Color(0xFF1C3A66),
    onSecondaryContainer = Color(0xFFE1ECFF),
    tertiary = Color(0xFFFFB4AC),
    onTertiary = Color(0xFF5E150D),
    background = SurfaceDark,
    surface = Color(0xFF1C1C25),
    surfaceVariant = Color(0xFF2A2A35),
    onSurfaceVariant = Color(0xFFC3C4D1),
    outline = Color(0xFF4B4C59),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val baseTypography = Typography()
private val AppTypography = baseTypography.copy(
    headlineMedium = baseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = baseTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = baseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = baseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

@Composable
fun WallpaperFriendsTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, shapes = AppShapes, typography = AppTypography, content = content)
}
