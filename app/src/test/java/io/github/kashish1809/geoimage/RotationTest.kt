package io.github.kashish1809.geoimage

import android.view.Surface
import io.github.kashish1809.geoimage.ui.shortestTurn
import io.github.kashish1809.geoimage.ui.uprightDegrees
import org.junit.Assert.assertEquals
import org.junit.Test

class RotationTest {

    @Test
    fun contentTurnsAgainstThePhone() {
        assertEquals(0, uprightDegrees(Surface.ROTATION_0))
        // Phone turned left (left edge down): the camera gets ROTATION_90 and text turns right.
        assertEquals(90, uprightDegrees(Surface.ROTATION_90))
        assertEquals(180, uprightDegrees(Surface.ROTATION_180))
        assertEquals(270, uprightDegrees(Surface.ROTATION_270))
    }

    @Test
    fun turningTakesTheShortWayRound() {
        // From upright to 270 is a quarter turn back, not three quarters forward.
        assertEquals(-90f, shortestTurn(0f, 270), 0.001f)
        assertEquals(90f, shortestTurn(0f, 90), 0.001f)
        // Already at -90 (which is 270), so nothing moves.
        assertEquals(-90f, shortestTurn(-90f, 270), 0.001f)
        // From -90 back to upright.
        assertEquals(0f, shortestTurn(-90f, 0), 0.001f)
    }
}
