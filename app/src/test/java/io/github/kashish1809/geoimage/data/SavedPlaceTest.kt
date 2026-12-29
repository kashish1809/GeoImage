package io.github.kashish1809.geoimage.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedPlaceTest {
    private val gateway = SavedPlace(1, "Mumbai \"site\"", "Mumbai, Maharashtra, India", "Apollo Bandar, Colaba", 18.92198, 72.83465, "IN")
    private val words = SavedPlace(2, "प्लॉट 14", "", "Plot 14")

    @Test fun listsComeBackAsTheyWereSaved() {
        assertEquals(listOf(gateway, words), SavedPlace.decode(SavedPlace.encode(listOf(gateway, words))))
    }

    @Test fun nothingSavedIsAnEmptyList() {
        assertEquals(emptyList<SavedPlace>(), SavedPlace.decode(null))
        assertEquals(emptyList<SavedPlace>(), SavedPlace.decode("not a list"))
    }

    @Test fun oneDamagedEntryDoesNotHideTheOthers() {
        val text = SavedPlace.encode(listOf(gateway)).replace("[", "[{\"id\":\"x\"},")
        assertEquals(listOf(gateway), SavedPlace.decode(text))
    }

    @Test fun savingAgainReplacesTheSameOne() {
        val renamed = gateway.copy(name = "Gateway")
        assertEquals(listOf(renamed, words), SavedPlace.put(listOf(gateway, words), renamed))
        assertEquals(listOf(gateway, words), SavedPlace.put(listOf(gateway), words))
    }

    @Test fun searchLooksAtNamePlaceAndAddress() {
        assertTrue(gateway.matches("colaba"))
        assertTrue(gateway.matches(" SITE"))
        assertTrue(gateway.matches(""))
        assertFalse(gateway.matches("Pune"))
    }
}
