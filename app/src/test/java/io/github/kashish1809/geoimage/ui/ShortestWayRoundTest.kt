package io.github.kashish1809.geoimage.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ShortestWayRoundTest {
    @Test
    fun placesInOnePartOfTheWorld() {
        assertEquals(72.83 to 77.59, shortestWayRound(listOf(77.59, 72.83, 74.82, 72.83)))
        assertEquals(72.83 to 151.21, shortestWayRound(listOf(72.83, 151.21)))
        assertEquals(-122.42 to 72.83, shortestWayRound(listOf(72.83, -0.13, -122.42)))
    }

    @Test
    fun acrossTheDateLineWhenThatIsShorter() {
        assertEquals(174.76 to -122.42, shortestWayRound(listOf(-122.42, 174.76)))
        assertEquals(151.21 to -122.42, shortestWayRound(listOf(-122.42, 174.76, 151.21)))
    }

    @Test
    fun onePlaceHasNoWidth() {
        assertEquals(72.83 to 72.83, shortestWayRound(listOf(72.83, 72.83)))
    }
}
