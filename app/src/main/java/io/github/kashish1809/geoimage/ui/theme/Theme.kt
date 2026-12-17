package io.github.kashish1809.geoimage.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Amber = Color(0xFFFFC400)
/** For anything secondary: labels, hints and options that aren't selected. */
val Muted = Color(0xFF9E9E9E)

val RecordRed = Color(0xFFE53935)

private val colors = darkColorScheme(
    primary = Amber,
    onPrimary = Color.Black,
    secondary = Color(0xFF81C784),
    background = Color.Black,
    surface = Color(0xFF161616),
    onSurface = Color.White,
)

@Composable
fun GeoImageTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
