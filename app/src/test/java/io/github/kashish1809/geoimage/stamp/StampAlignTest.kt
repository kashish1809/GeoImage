package io.github.kashish1809.geoimage.stamp

import org.junit.Assert.assertEquals
import org.junit.Test

class StampAlignTest {
    @Test fun sidesOfAWideFrame() {
        assertEquals(0f, StampAlign.LEFT.leftOf(2000, 1100), 0f)
        assertEquals(450f, StampAlign.CENTER.leftOf(2000, 1100), 0f)
        assertEquals(900f, StampAlign.RIGHT.leftOf(2000, 1100), 0f)
    }

    @Test fun fullWidthStampStaysAtTheEdge() {
        StampAlign.entries.forEach { assertEquals(0f, it.leftOf(1080, 1080), 0f) }
    }
}
