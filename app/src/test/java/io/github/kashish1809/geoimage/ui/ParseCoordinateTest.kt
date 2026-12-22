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
}
