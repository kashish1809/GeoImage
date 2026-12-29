package io.github.kashish1809.geoimage.ui.theme

import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import io.github.kashish1809.geoimage.data.AppBackground
import io.github.kashish1809.geoimage.data.AppFont
import io.github.kashish1809.geoimage.data.AppPalette

/** For anything secondary: labels, hints and options that aren't selected. */
val Muted = Color(0xFF9E9E9E)

/**
 * The colour that marks an option as switched on, like the red items in the camera's menu.
 * The Classic palette keeps red here while everything else stays black and white.
 */
val LocalHighlight = staticCompositionLocalOf { Color(0xFFE53935) }

/** The colours a palette gives the app. */
data class ThemeColors(val accent: Color, val highlight: Color, val background: Color)

fun themeColors(palette: AppPalette, customHue: Float, background: AppBackground): ThemeColors {
    val accent = when (palette) {
        AppPalette.CUSTOM -> customAccent(customHue)
        else -> Color(palette.accent)
    }
    val highlight = if (palette == AppPalette.CLASSIC) Color(0xFFE53935) else accent
    return ThemeColors(accent, highlight, Color(background.argb))
}

/** A bright, readable colour for a hue from 0 to 360. */
fun customAccent(hue: Float): Color = Color.hsv(hue.coerceIn(0f, 360f) % 360f, 0.72f, 0.95f)

/** How well two colours stand apart, from 1 to 21. Small text needs at least 4.5. */
internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}

/** [color], made lighter until text in it is easy to read on the dark [background]. */
internal fun readableOn(background: Color, color: Color): Color {
    var white = 0f
    var c = color
    while (contrast(c, background) < 4.5f && white < 1f) {
        white += 0.05f
        c = lerp(color, Color.White, white.coerceAtMost(1f))
    }
    return c
}

private fun FontFamily.typography(): Typography {
    val base = Typography()
    fun TextStyle.withFont() = copy(fontFamily = this@typography)
    return base.copy(
        displayLarge = base.displayLarge.withFont(),
        displayMedium = base.displayMedium.withFont(),
        displaySmall = base.displaySmall.withFont(),
        headlineLarge = base.headlineLarge.withFont(),
        headlineMedium = base.headlineMedium.withFont(),
        headlineSmall = base.headlineSmall.withFont(),
        titleLarge = base.titleLarge.withFont(),
        titleMedium = base.titleMedium.withFont(),
        titleSmall = base.titleSmall.withFont(),
        bodyLarge = base.bodyLarge.withFont(),
        bodyMedium = base.bodyMedium.withFont(),
        bodySmall = base.bodySmall.withFont(),
        labelLarge = base.labelLarge.withFont(),
        labelMedium = base.labelMedium.withFont(),
        labelSmall = base.labelSmall.withFont(),
    )
}

fun AppFont.family(): FontFamily = when (this) {
    AppFont.SYSTEM -> FontFamily.Default
    AppFont.SANS -> FontFamily.SansSerif
    AppFont.SERIF -> FontFamily.Serif
    AppFont.MONO -> FontFamily.Monospace
    AppFont.HANDWRITTEN -> FontFamily.Cursive
}

/**
 * Dark colours built from the chosen palette. Every role is set, because Material fills in
 * the ones left out with purple-tinted greys.
 */
private fun scheme(c: ThemeColors) = run {
    // Panels are the background lifted a little towards white, so they show on any background.
    val panel = Color.White.copy(alpha = 0.08f).compositeOver(c.background)
    val line = Color.White.copy(alpha = 0.20f).compositeOver(c.background)
    // The accent is also used for words, such as buttons in dialogs.
    val accent = readableOn(panel, c.accent)
    val onAccent = if (contrast(Color.Black, accent) >= contrast(Color.White, accent)) Color.Black else Color.White
    darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accent,
        onPrimaryContainer = onAccent,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = line,
        onSecondaryContainer = Color.White,
        tertiary = accent,
        onTertiary = onAccent,
        background = c.background,
        onBackground = Color.White,
        surface = c.background,
        onSurface = Color.White,
        // Not quite the panels' colour: Material takes a colour's text colour by looking for a match, and
        // would write every title on a panel in this one's grey.
        surfaceVariant = Color.White.copy(alpha = 0.10f).compositeOver(c.background),
        onSurfaceVariant = Muted,
        surfaceTint = accent,
        error = Color(0xFFFF8A80),
        onError = Color.Black,
        outline = Muted,
        outlineVariant = line,
        surfaceContainerLowest = c.background,
        surfaceContainerLow = panel,
        surfaceContainer = panel,
        surfaceContainerHigh = panel,
        surfaceContainerHighest = line,
    )
}

@Composable
fun GeoImageTheme(
    font: AppFont = AppFont.SYSTEM,
    palette: AppPalette = AppPalette.CLASSIC,
    customHue: Float = 200f,
    background: AppBackground = AppBackground.BLACK,
    content: @Composable () -> Unit,
) {
    val colors = remember(palette, customHue, background) { themeColors(palette, customHue, background) }
    val scheme = remember(colors) { scheme(colors) }
    val typography = remember(font) { font.family().typography() }
    CompositionLocalProvider(LocalHighlight provides colors.highlight) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
