package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.location.GridCoordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Expected values from pyproj and the mgrs library. */
class GridCoordinatesTest {
    @Test fun udupi() {
        assertEquals("43P DQ 72616 77479", GridCoordinates.mgrs(13.36469, 74.74711))
        assertEquals("UTM 43P 472616 E 1477479 N", GridCoordinates.utmText(13.36469, 74.74711))
    }

    @Test fun southernHemisphere() {
        assertEquals("56H LH 34900 52288", GridCoordinates.mgrs(-33.8568, 151.2153))
    }

    @Test fun westernHemisphere() {
        assertEquals("18S UJ 23394 07395", GridCoordinates.mgrs(38.8977, -77.0365))
    }

    @Test fun norwayAndSvalbardZones() {
        assertEquals("32V KM 76979 58157", GridCoordinates.mgrs(60.0, 5.0))
        assertEquals("33X WG 14813 83004", GridCoordinates.mgrs(78.22, 15.65))
    }

    @Test fun nearTheDateLine() {
        assertEquals("01M AV 77176 44663", GridCoordinates.mgrs(-0.5, -179.9))
    }

    @Test fun noGridNearThePoles() {
        assertNull(GridCoordinates.mgrs(85.0, 10.0))
        assertNull(GridCoordinates.utmText(-81.0, 10.0))
    }
}
