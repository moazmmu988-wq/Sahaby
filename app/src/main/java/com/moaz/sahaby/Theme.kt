package com.moaz.sahaby

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SahabyGreen = Color(0xFF1B5E20)
val SahabyGreenLight = Color(0xFF43A047)
val SahabySand = Color(0xFFFDFDF5)

private val LightColors = lightColorScheme(
    primary = SahabyGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF0B3D0F),
    secondary = SahabyGreenLight,
    background = SahabySand,
    surface = Color.White,
    surfaceVariant = Color(0xFFEFEFE6)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF81C784),
    onPrimary = Color(0xFF0B3D0F),
    secondary = Color(0xFFA5D6A7),
    background = Color(0xFF12140F),
    surface = Color(0xFF1B1E17)
)

@Composable
fun SahabyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
