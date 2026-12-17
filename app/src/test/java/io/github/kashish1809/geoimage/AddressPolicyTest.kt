package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.location.AddressPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressPolicyTest {
    @Test
    fun looksUpTheFirstAddress() {
        assertTrue(AddressPolicy.needsLookup(null))
        assertFalse(AddressPolicy.isWrong(null))
    }

    @Test
    fun keepsTheAddressWhileStandingStill() {
        assertFalse(AddressPolicy.needsLookup(12f))
    }

    @Test
    fun refreshesButKeepsTheAddressAfterAShortWalk() {
        assertTrue(AddressPolicy.needsLookup(80f))
        assertFalse(AddressPolicy.isWrong(80f))
    }

    @Test
    fun dropsTheAddressOfAnotherPlace() {
        assertTrue(AddressPolicy.isWrong(1_000f))
    }

    @Test
    fun waitsBetweenLookups() {
        assertTrue(AddressPolicy.mayLookUp(nowMs = 0, lastLookupMs = null))
        assertFalse(AddressPolicy.mayLookUp(nowMs = 4_999, lastLookupMs = 0))
        assertTrue(AddressPolicy.mayLookUp(nowMs = 5_000, lastLookupMs = 0))
    }
}
