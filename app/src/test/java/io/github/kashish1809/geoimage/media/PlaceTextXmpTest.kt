package io.github.kashish1809.geoimage.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceTextXmpTest {

    private fun roundTrip(t: PlaceText) = PlaceTextXmp.decode(PlaceTextXmp.encode(t))

    @Test
    fun keepsWordsInAnyLanguage() {
        val t = PlaceText("मुंबई, महाराष्ट्र, भारत", "ಮಂಗಳೂರು 400001", "Paid ₹500 \uD83D\uDE00")
        assertEquals(t, roundTrip(t))
    }

    @Test
    fun keepsQuotesBracketsAndNewLines() {
        val t = PlaceText("A & B <\"C\">", "It's here", "one\ntwo\tthree &#65;")
        assertEquals(t, roundTrip(t))
    }

    @Test
    fun remembersAnAddressAddedByHand() {
        val t = PlaceText("Mumbai", "Colaba", "", byHand = true)
        assertEquals(t, roundTrip(t))
    }

    @Test
    fun usesOnlyPlainLetters() {
        assertTrue(PlaceTextXmp.encode(PlaceText("São Paulo", "", "")).all { it.code in 0x20..0x7E })
    }

    @Test
    fun ignoresOtherApps() {
        assertNull(PlaceTextXmp.decode(null))
        assertNull(PlaceTextXmp.decode("<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"/>"))
    }
}
