package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.location.LocationFreshness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationFreshnessTest {
    private val second = 1_000_000_000L

    @Test
    fun ageIsInMilliseconds() {
        assertEquals(1_500L, LocationFreshness.ageMs(fixNanos = 10 * second, nowNanos = 11 * second + second / 2))
    }

    @Test
    fun aFixFromHalfAMinuteAgoIsStillUsed() {
        assertTrue(LocationFreshness.isRecent(fixNanos = 0, nowNanos = 30 * second))
    }

    @Test
    fun anOlderFixIsIgnored() {
        assertFalse(LocationFreshness.isRecent(fixNanos = 0, nowNanos = 31 * second))
    }

    @Test
    fun theLocationIsLostAfterAMinuteWithoutFixes() {
        assertFalse(LocationFreshness.isLost(fixNanos = 0, nowNanos = 60 * second))
        assertTrue(LocationFreshness.isLost(fixNanos = 0, nowNanos = 61 * second))
    }

    @Test
    fun anApproximateLocationIsKeptBetweenItsRareFixes() {
        assertFalse(LocationFreshness.isLost(fixNanos = 0, nowNanos = 15 * 60 * second, approximate = true))
        assertTrue(LocationFreshness.isLost(fixNanos = 0, nowNanos = 21 * 60 * second, approximate = true))
    }
}
