package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.stamp.StampTextColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StampOptionsTest {
    @Test
    fun theMapAlwaysCarriesItsCredit() {
        assertTrue(AppSettings().toStampOptions().mapCredit.contains("OpenStreetMap"))
    }

    @Test
    fun textAndPanelAreOppositeShades() {
        assertEquals(0, StampTextColor.WHITE.panel)
        assertEquals(255, StampTextColor.BLACK.panel)
    }
}
