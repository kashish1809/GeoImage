package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.ui.levelTilt
import org.junit.Assert.assertEquals
import org.junit.Test

class LevelTiltTest {
    @Test
    fun uprightAndSidewaysCountAsLevel() {
        assertEquals(0f, levelTilt(0f), 0.001f)
        assertEquals(0f, levelTilt(90f), 0.001f)
        assertEquals(0f, levelTilt(-90f), 0.001f)
        assertEquals(0f, levelTilt(180f), 0.001f)
    }

    @Test
    fun tiltIsMeasuredFromTheNearestQuarterTurn() {
        assertEquals(3f, levelTilt(3f), 0.001f)
        assertEquals(-4f, levelTilt(86f), 0.001f)
        assertEquals(2f, levelTilt(-88f), 0.001f)
    }
}
