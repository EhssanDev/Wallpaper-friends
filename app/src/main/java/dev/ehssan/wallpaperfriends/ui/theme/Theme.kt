package dev.ehssan.wallpaperfriends.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AccentBlue = Color(0xFF2B6CEF)
val AccentSoft = Color(0xFFE8F0FE)
val SurfaceLight = Color(0xFFF7F8FC)

private val LightColors = lightColorScheme(
    primary = AccentBlue,
    secondaryContainer = AccentSoft,
    background = SurfaceLight,
    surface = Color.White
)

private val DarkColors = darkColorScheme(
    primary = AccentBlue,
)

@Composable
fun WallpaperFriendsTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, content = content)
}
