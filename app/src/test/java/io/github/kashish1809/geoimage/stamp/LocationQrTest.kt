package io.github.kashish1809.geoimage.stamp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationQrTest {

    @Test
    fun theLinkUsesDotsAndSixDecimalsWhateverTheLanguage() {
        val default = java.util.Locale.getDefault()
        try {
            // German writes 12,5 with a comma, which would break the link.
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            assertEquals(
                "https://www.google.com/maps/search/?api=1&query=12.915273,74.830173",
                LocationQr.link(12.915273, 74.830173),
            )
        } finally {
            java.util.Locale.setDefault(default)
        }
    }

    @Test
    fun southAndWestKeepTheirMinusSign() {
        assertTrue(LocationQr.link(-33.8688, -151.2093).endsWith("query=-33.868800,-151.209300"))
    }

    @Test
    fun theCodeIsSquareWithNoBorder() {
        val m = LocationQr.encode(LocationQr.link(12.915273, 74.830173))
        assertEquals(m.width, m.height)
        // A QR code's top-left corner is always a dark finder square.
        assertTrue(m.get(0, 0))
    }
}
