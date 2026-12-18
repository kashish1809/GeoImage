package io.github.kashish1809.geoimage.route

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteTest {
    private fun p(lat: Double, lng: Double, t: Long = 0, acc: Float = 5f, alt: Double? = null) = RoutePoint(lat, lng, t, alt, acc)

    @Test fun distanceOfOneThousandthDegreeLatitudeIsAbout111m() {
        assertEquals(111.2, RouteMath.distance(12.0, 74.0, 12.001, 74.0), 0.5)
    }

    @Test fun lengthAddsEachStep() {
        val points = listOf(p(12.0, 74.0), p(12.001, 74.0), p(12.002, 74.0))
        assertEquals(222.4, RouteMath.length(points), 1.0)
        assertEquals(0.0, RouteMath.length(points.take(1)), 0.0)
    }

    @Test fun keepsTheFirstSureFix() {
        assertTrue(RouteMath.keep(null, p(12.0, 74.0)))
        assertFalse(RouteMath.keep(null, p(12.0, 74.0, acc = 80f)))
    }

    @Test fun dropsTinyMovesAndRoughFixes() {
        val last = p(12.0, 74.0)
        assertFalse(RouteMath.keep(last, p(12.00002, 74.0)))
        assertTrue(RouteMath.keep(last, p(12.0001, 74.0)))
        assertFalse(RouteMath.keep(last, p(12.001, 74.0, acc = 50f)))
    }

    @Test fun formatsDistanceAndDuration() {
        assertEquals("850 m", RouteMath.formatDistance(850.4))
        assertEquals("1.25 km", RouteMath.formatDistance(1250.0))
        assertEquals("4 min", RouteMath.formatDuration(4 * 60_000L + 30_000))
        assertEquals("1 h 05 min", RouteMath.formatDuration(65 * 60_000L))
    }

    @Test fun gpxHasEveryPointInUtc() {
        val route = Route(1, 0L, 60_000L, listOf(p(12.9147, 74.8298, 0L, alt = 34.0), p(12.915, 74.83, 60_000L)))
        val gpx = Gpx.build(route, "Site <visit> & back")
        assertTrue(gpx.contains("""<trkpt lat="12.9147000" lon="74.8298000"><ele>34.0</ele><time>1970-01-01T00:00:00Z</time></trkpt>"""))
        assertTrue(gpx.contains("<time>1970-01-01T00:01:00Z</time>"))
        assertTrue(gpx.contains("Site &lt;visit&gt; &amp; back"))
        assertEquals(2, Regex("<trkpt ").findAll(gpx).count())
    }
}

class RouteStoreLineTest {
    @Test fun pointLinesRoundTrip() {
        val point = RoutePoint(12.9147, 74.8298, 1_700_000_000_000L, 34.5, 4.5f)
        assertEquals(point, RouteStore.decode(RouteStore.encode(point)))
        val noAltitude = point.copy(altitude = null)
        assertEquals(noAltitude, RouteStore.decode(RouteStore.encode(noAltitude)))
    }

    @Test fun badLinesAreSkipped() {
        assertEquals(null, RouteStore.decode(""))
        assertEquals(null, RouteStore.decode("x,y,z,,1"))
    }
}
