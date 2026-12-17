package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.location.PlusCode
import org.junit.Assert.assertEquals
import org.junit.Test

class PlusCodeTest {
    /** Examples from the test data published with the Open Location Code library. */
    @Test
    fun matchesThePublishedExamples() {
        assertEquals("7FG49QCJ+2VX", PlusCode.encode(20.3701125, 2.782234375))
        assertEquals("8FVC2222+22", PlusCode.encode(47.0000625, 8.0000625, 10))
        assertEquals("4VCPPQGP+Q9", PlusCode.encode(-41.2730625, 174.7859375, 10))
    }
}
