package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.data.MapType
import io.github.kashish1809.geoimage.map.MapKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapKeyTest {
    private fun key(latitude: Double, longitude: Double) = MapKey.of(latitude, longitude, zoom = 17, type = MapType.STANDARD)

    @Test
    fun smallGpsMovementsShareAThumbnail() {
        assertEquals(key(18.92198, 72.83462), key(18.92202, 72.83458))
    }

    @Test
    fun keepsTheCoordinatesToFourDecimals() {
        val key = key(-33.85681, 151.21529)
        assertEquals(-33.8568, key.latitude, 1e-9)
        assertEquals(151.2153, key.longitude, 1e-9)
    }

    @Test
    fun nearbyPointsAreOnTheSameThumbnail() {
        assertFalse(key(18.9220, 72.8347).isFarFrom(key(18.9230, 72.8347)))
    }

    @Test
    fun anotherPartOfTownIsNot() {
        assertTrue(key(18.9220, 72.8347).isFarFrom(key(18.9400, 72.8347)))
        assertTrue(key(18.9220, 72.8347).isFarFrom(key(18.9220, 72.8200)))
    }

    @Test
    fun switchingToGoogleOrChangingTheKeyFetchesANewMap() {
        val osm = MapKey.of(18.9220, 72.8347, 17, type = MapType.STANDARD)
        val google = MapKey.of(18.9220, 72.8347, 17, type = MapType.STANDARD, googleKey = "key-one")
        assertFalse(osm == google)
        assertFalse(google == MapKey.of(18.9220, 72.8347, 17, type = MapType.STANDARD, googleKey = "key-two"))
    }

    @Test
    fun aNewMapTypeMeansANewMap() {
        val road = MapKey.of(18.9220, 72.8347, 17, type = MapType.STANDARD)
        assertFalse(road == MapKey.of(18.9220, 72.8347, 17, type = MapType.TERRAIN))
        assertEquals(road, MapKey.of(18.9220, 72.8347, 17, type = MapType.STANDARD))
    }
}
