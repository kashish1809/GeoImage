package io.github.kashish1809.geoimage.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ShortPlaceTest {
    private fun short(title: String) =
        CaptureRecord(1, "", MediaType.PHOTO, 0, null, null, title, "", "").shortPlace

    @Test fun keepsTheCity() {
        assertEquals("Bardaskan", short("Bardaskan, Razavi Khorasan Province, Iran"))
        assertEquals("India", short("India"))
        assertEquals("Iran", short(" , Iran"))
    }

    @Test fun saysWhenThereIsNoPlace() {
        assertEquals("No address", short(""))
        assertEquals("No address", short(","))
    }
}
