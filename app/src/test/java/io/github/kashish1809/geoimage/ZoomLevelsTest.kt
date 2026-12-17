package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.ui.zoomLabel
import io.github.kashish1809.geoimage.ui.zoomLevels
import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomLevelsTest {
    @Test
    fun aBasicCameraOnlyOffersOneTimes() {
        assertEquals(listOf(1f), zoomLevels(1f, 1.5f))
    }

    @Test
    fun offersWhatTheCameraReaches() {
        assertEquals(listOf(0.6f, 1f, 2f, 5f, 10f), zoomLevels(0.6f, 10f))
        assertEquals(listOf(1f, 2f, 5f), zoomLevels(1f, 8f))
    }

    @Test
    fun labelsDropAnEmptyDecimal() {
        assertEquals("1x", zoomLabel(1f))
        assertEquals("0.6x", zoomLabel(0.6f))
        assertEquals("2x", zoomLabel(1.98f))
        assertEquals("1.4x", zoomLabel(1.42f))
    }
}
