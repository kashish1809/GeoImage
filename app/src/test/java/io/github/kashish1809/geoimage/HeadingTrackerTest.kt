package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.location.HeadingTracker
import org.junit.Assert.assertEquals
import org.junit.Test

class HeadingTrackerTest {
    @Test
    fun angleBetweenWrapsAroundNorth() {
        assertEquals(4f, HeadingTracker.angleBetween(358f, 2f), 0.001f)
        assertEquals(180f, HeadingTracker.angleBetween(0f, 180f), 0.001f)
        assertEquals(10f, HeadingTracker.angleBetween(-5f, 5f), 0.001f)
    }

    @Test
    fun normalizeKeepsAnglesInRange() {
        assertEquals(350f, HeadingTracker.normalize(-10f), 0.001f)
        assertEquals(20f, HeadingTracker.normalize(380f), 0.001f)
    }
}
