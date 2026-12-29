package io.github.kashish1809.geoimage.stamp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StampPlacementTest {
    /** A full width stamp at the bottom of an upright photo. */
    private val full = StampBox(1000f, 2000f, 1000f, 300f, 20f, restX = 0f, restY = 1f)

    @Test fun startsWhereTheDesignPutsIt() {
        val p = StampPlacement()
        assertEquals(0f, p.leftIn(full), 0f)
        assertEquals(1700f, p.topIn(full), 0f)
        assertEquals(0f, p.topIn(full.copy(inset = 0f, restY = 0f)), 0f)
    }

    @Test fun aDragMovesItByThatMuch() {
        val p = StampPlacement().moved(0f, -500f, 1f, full)
        assertEquals(1200f, p.topIn(full), 0.01f)
        // As wide as the photo, so it has nowhere to go sideways.
        assertNull(p.x)
    }

    @Test fun staysOnThePhoto() {
        assertEquals(20f, StampPlacement().moved(0f, -9000f, 1f, full).topIn(full), 0.01f)
        assertEquals(1700f, StampPlacement().moved(0f, 9000f, 1f, full).topIn(full), 0.01f)
    }

    @Test fun aPinchKeepsItsMiddle() {
        val p = StampPlacement(y = 0.5f).moved(0f, 0f, 0.5f, full)
        val half = full.resized(0.5f)
        assertEquals(0.5f, p.scale, 0f)
        assertEquals(500f, p.leftIn(half) + half.stampW / 2, 0.01f)
        assertEquals(StampPlacement(y = 0.5f).topIn(full) + 150f, p.topIn(half) + half.stampH / 2, 0.01f)
    }

    @Test fun sizeHasLimits() {
        assertEquals(StampPlacement.MIN_SCALE, StampPlacement().moved(0f, 0f, 0.01f, full).scale, 0f)
        assertEquals(1f, StampPlacement(scale = 0.8f).moved(0f, 0f, 9f, full.resized(0.8f)).scale, 0f)
    }
}
