package io.github.kashish1809.geoimage.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** For anything secondary: labels, hints and options that aren't selected. */
val Muted = Color(0xFF9E9E9E)

private val Panel = Color(0xFF1A1A1A)
private val Line = Color(0xFF3D3D3D)

/**
 * Black and white only. Every role is set, because Material fills in the ones left out with
 * purple-tinted greys.
 */
private val colors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color.White,
    onPrimaryContainer = Color.Black,
    secondary = Color.White,
    onSecondary = Color.Black,
    secondaryContainer = Line,
    onSecondaryContainer = Color.White,
    tertiary = Color.White,
    onTertiary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Panel,
    onSurfaceVariant = Muted,
    surfaceTint = Color.White,
    error = Color.White,
    onError = Color.Black,
    outline = Muted,
    outlineVariant = Line,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Panel,
    surfaceContainer = Panel,
    surfaceContainerHigh = Panel,
    surfaceContainerHighest = Line,
)

@Composable
fun GeoImageTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
