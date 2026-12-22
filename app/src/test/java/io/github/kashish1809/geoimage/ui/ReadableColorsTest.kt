package io.github.kashish1809.geoimage.ui

import androidx.compose.ui.graphics.Color
import io.github.kashish1809.geoimage.data.AppPalette
import io.github.kashish1809.geoimage.ui.theme.contrast
import io.github.kashish1809.geoimage.ui.theme.readableOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadableColorsTest {
    private val panel = Color(0xFF252F3D)

    @Test
    fun everyPaletteCanBeReadOnADarkPanel() {
        AppPalette.entries.forEach { p ->
            val c = readableOn(panel, Color(p.accent))
            assertTrue("${p.label} is ${contrast(c, panel)}", contrast(c, panel) >= 4.5f)
        }
    }

    @Test
    fun coloursThatAreFineStayAsTheyAre() {
        assertEquals(Color.White, readableOn(panel, Color.White))
    }
}
