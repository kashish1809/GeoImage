package io.github.kashish1809.geoimage.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseCoordinateTest {
    @Test
    fun takesTheWaysPeopleTypeNumbers() {
        assertEquals(18.92198, parseCoordinate(" 18.92198 ")!!, 0.0)
        assertEquals(-33.8688, parseCoordinate("-33,8688")!!, 0.0)
        assertEquals(-151.2, parseCoordinate("\u2212151.2")!!, 0.0)
    }

    @Test
    fun refusesWhatIsNotANumber() {
        assertNull(parseCoordinate(""))
        assertNull(parseCoordinate("12.97, 77.59"))
        assertNull(parseCoordinate("NaN"))
    }

    @Test
    fun splitsAPairCopiedFromAMap() {
        assertEquals("18.92198" to "72.83465", splitCoordinates("18.92198, 72.83465"))
        assertEquals("-33.8688" to "151.2093", splitCoordinates(" (-33.8688,151.2093) "))
        assertEquals("18,92198" to "72,83465", splitCoordinates("18,92198 72,83465"))
    }

    @Test
    fun leavesWhatIsNotAPair() {
        assertNull(splitCoordinates("18.92198"))
        assertNull(splitCoordinates("18,92198"))
        assertNull(splitCoordinates("Gateway of India"))
        assertNull(splitCoordinates("1.0, 2.0, 3.0"))
        assertNull(splitCoordinates(""))
    }
}
