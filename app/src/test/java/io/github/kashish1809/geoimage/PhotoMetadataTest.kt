package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.media.PhotoMetadataReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class PhotoMetadataTest {
    @Test
    fun readsARealPosition() {
        assertEquals(18.92198 to 72.83465, PhotoMetadataReader.usablePosition(doubleArrayOf(18.92198, 72.83465)))
    }

    @Test
    fun ignoresMissingBlankedAndImpossiblePositions() {
        assertNull(PhotoMetadataReader.usablePosition(null))
        assertNull(PhotoMetadataReader.usablePosition(doubleArrayOf(0.0, 0.0)))
        assertNull(PhotoMetadataReader.usablePosition(doubleArrayOf(120.0, 72.8)))
        assertNull(PhotoMetadataReader.usablePosition(doubleArrayOf(Double.NaN, 72.8)))
    }

    @Test
    fun aPlaceOnTheEquatorIsStillAPlace() {
        assertEquals(0.0 to 32.5, PhotoMetadataReader.usablePosition(doubleArrayOf(0.0, 32.5)))
    }

    @Test
    fun readsUtcOffsets() {
        assertEquals(330, PhotoMetadataReader.parseOffsetMinutes("+05:30"))
        assertEquals(-240, PhotoMetadataReader.parseOffsetMinutes("-04:00"))
        assertNull(PhotoMetadataReader.parseOffsetMinutes("   :  "))
        assertNull(PhotoMetadataReader.parseOffsetMinutes(null))
    }

    @Test
    fun placesThePhotosTimeInItsOwnZone() {
        assertEquals(
            Instant.parse("2026-01-26T04:00:00Z").toEpochMilli(),
            PhotoMetadataReader.parseExifDateTime("2026:01:26 09:30:00", 330),
        )
    }

    @Test
    fun ignoresBlankDates() {
        assertNull(PhotoMetadataReader.parseExifDateTime("0000:00:00 00:00:00", 330))
        assertNull(PhotoMetadataReader.parseExifDateTime("    :  :     :  :  ", null))
        assertNull(PhotoMetadataReader.parseExifDateTime(null, null))
    }
}
