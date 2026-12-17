package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.location.LocationIssue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocationIssueTest {
    private fun find(precise: Boolean = true, approximate: Boolean = true, switchedOn: Boolean = true, accuracyM: Float? = 8f) =
        LocationIssue.find(precise, approximate, switchedOn, accuracyM)

    @Test
    fun aGoodFixHasNoIssue() {
        assertNull(find())
        assertNull(find(accuracyM = null))
    }

    @Test
    fun permissionComesBeforeTheLocationSwitch() {
        assertEquals(LocationIssue.NotAllowed, find(precise = false, approximate = false, switchedOn = false))
        assertEquals(LocationIssue.SwitchedOff, find(switchedOn = false))
    }

    @Test
    fun approximateAccessIsNotGoodEnough() {
        assertEquals(LocationIssue.ApproximateOnly, find(precise = false))
    }

    @Test
    fun aRoughFixSaysHowRough() {
        assertEquals(LocationIssue.Weak(350), find(accuracyM = 350.2f))
    }
}
