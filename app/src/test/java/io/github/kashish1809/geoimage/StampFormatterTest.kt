package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.data.CoordinateFormat
import io.github.kashish1809.geoimage.stamp.StampFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class StampFormatterTest {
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
