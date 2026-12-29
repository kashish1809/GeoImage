package io.github.kashish1809.geoimage.ui

import io.github.kashish1809.geoimage.data.SavedPlace
import io.github.kashish1809.geoimage.location.ResolvedAddress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressFormTest {
    private val mumbai = ResolvedAddress("Mumbai, Maharashtra, India", "Apollo Bandar, Colaba", "IN")
    private val delhi = ResolvedAddress("New Delhi, Delhi, India", "Rajpath", "IN")

    @Test fun aPastedPairFillsBothNumbers() {
        val form = AddressForm()
        form.typeLongitude("18.92198, 72.83465")
        assertEquals("18.92198", form.lat)
        assertEquals("72.83465", form.lng)
    }

    @Test fun oneNumberAloneIsWrong() {
        val form = AddressForm(title = "Mumbai")
        form.typeLatitude("18.9")
        assertTrue(form.longitudeWrong)
        assertFalse(form.usable)
    }

    @Test fun anAddressWithoutCoordinatesIsEnough() {
        val form = AddressForm()
        assertFalse(form.usable)
        form.typeAddress("Plot 14")
        assertTrue(form.usable)
    }

    @Test fun newCoordinatesGetTheirAddress() = runBlocking {
        val form = AddressForm(latitude = 18.92198, longitude = 72.83465)
        form.fillWords { _, _ -> mumbai }
        assertEquals(mumbai.title, form.title)
        form.typeLatitude("28.6139")
        form.fillWords { _, _ -> delhi }
        assertEquals(delhi.title, form.title)
        assertEquals(delhi.fullAddress, form.address)
    }

    @Test fun aLookupKeepsTypedWords() = runBlocking {
        val form = AddressForm(latitude = 18.92198, longitude = 72.83465)
        form.fillWords { _, _ -> mumbai }
        form.typeTitle("Our site")
        form.typeLatitude("28.6139")
        form.fillWords { _, _ -> delhi }
        assertEquals("Our site", form.title)
        assertEquals(delhi.fullAddress, form.address)
    }

    @Test fun openingAnAddressDoesNotLookItUpAgain() = runBlocking {
        val form = AddressForm("Our site", "Plot 14", 18.92198, 72.83465)
        form.fillWords { _, _ -> throw AssertionError("asked again") }
        assertEquals("Plot 14", form.address)
    }

    @Test fun thePinReplacesEverything() {
        val form = AddressForm("Our site", "Plot 14", 18.92198, 72.83465)
        form.use(28.6139, 77.209, delhi)
        assertEquals(delhi.title, form.title)
        assertEquals(28.6139, form.latitude!!, 0.0)
    }

    @Test fun aSavedAddressWithoutCoordinatesClearsTheOldOnes() {
        val form = AddressForm("Mumbai", "", 18.92198, 72.83465)
        form.use(SavedPlace(1, "Plot", "", "Plot 14"))
        assertNull(form.latitude)
        assertEquals("", form.lng)
        assertEquals("Plot 14", form.toSaved(1, "Plot").address)
    }
}
