package com.yatra.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val YatraLightColors = lightColorScheme(
    primary = Navy,
    onPrimary = Surface,
    secondary = SkyBlue,
    onSecondary = Surface,
    tertiary = Orange,
    background = Background,
    onBackground = Navy,
    surface = Surface,
    onSurface = Navy,
    surfaceVariant = Background,
    onSurfaceVariant = OnSurfaceVariant,
    outlineVariant = OutlineVariant,
    error = Error,
    onError = Color.White,
    errorContainer = ErrorContainer,
    onErrorContainer = Color(0xFF93000A),
)

@Composable
fun YatraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = YatraLightColors,
        typography = YatraTypography,
        shapes = YatraShapes,
        content = content,
    )
}
