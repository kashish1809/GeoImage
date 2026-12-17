package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.data.CoordinateFormat
import io.github.kashish1809.geoimage.location.ResolvedAddress
import io.github.kashish1809.geoimage.stamp.StampFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StampFormatterTest {
    private val mumbai = ResolvedAddress("Mumbai, Maharashtra, India", "Apollo Bandar, Colaba, Mumbai", "IN")

    @Test
    fun theViewfinderSaysWhatItIsWaitingFor() {
        assertEquals("Waiting for GPS…", StampFormatter.placeTitle(null, hasCoords = false, forFile = false))
        assertEquals("Locating address…", StampFormatter.placeTitle(null, hasCoords = true, forFile = false))
    }

    @Test
    fun savedFilesNeverSayTheyAreWaiting() {
        assertEquals("Location not available", StampFormatter.placeTitle(null, hasCoords = false, forFile = true))
        assertEquals("Address not available", StampFormatter.placeTitle(null, hasCoords = true, forFile = true))
        assertTrue(StampFormatter.build(AppSettings(), null, null, now = 0).waitingForLocation)
        assertFalse(StampFormatter.build(AppSettings(), null, null, now = 0, forFile = true).waitingForLocation)
    }

    @Test
    fun aKnownAddressIsUsedInBoth() {
        assertEquals(mumbai.title, StampFormatter.placeTitle(mumbai, hasCoords = true, forFile = false))
        assertEquals(mumbai.title, StampFormatter.placeTitle(mumbai, hasCoords = true, forFile = true))
    }

    @Test
    fun theLogOnlyGetsRealPlaceNames() {
        assertEquals("", StampFormatter.placeName(AppSettings(), address = null))
        assertEquals(mumbai.title, StampFormatter.placeName(AppSettings(), mumbai))
        val typed = AppSettings(manualEnabled = true, manualTitle = "Site office")
        assertEquals("Site office", StampFormatter.placeName(typed, mumbai))
    }

    @Test
    fun secondsThatRoundUpCarryIntoTheMinute() {
        assertEquals(
            "12°55'00.0\"N  74°50'00.0\"E",
            StampFormatter.formatCoordinates(12.916666, 74.833332, CoordinateFormat.DMS),
        )
    }

    @Test
    fun southAndWestUseTheirOwnLetters() {
        assertEquals(
            "22°57'06.8\"S  43°12'37.8\"W",
            StampFormatter.formatCoordinates(-22.9519, -43.2105, CoordinateFormat.DMS),
        )
    }

    @Test
    fun detailsLeaveOutMissingParts() {
        assertEquals("Altitude 35 m  •  Accuracy ±5 m", StampFormatter.formatDetails(34.6, 4.7f))
        assertEquals("Accuracy ±12 m", StampFormatter.formatDetails(null, 12f))
        assertEquals("", StampFormatter.formatDetails(null, null))
    }

    @Test
    fun headingUsesTheNearestCompassPoint() {
        assertEquals("Facing 245° SW", StampFormatter.formatHeading(245.4f))
        assertEquals("Facing 350° N", StampFormatter.formatHeading(350f))
        assertEquals("Facing 0° N", StampFormatter.formatHeading(359.7f))
        assertEquals("Facing 90° E", StampFormatter.formatHeading(-270f))
    }
}
