package io.github.kashish1809.geoimage.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderImportTest {

    @Test
    fun descriptionSplitsIntoPlaceAndAddress() {
        assertEquals(
            "Manipal" to "Tiger Circle, Udupi, Karnataka",
            FolderImport.splitDescription("Manipal, Tiger Circle, Udupi, Karnataka"),
        )
    }

    @Test
    fun descriptionWithOnePartIsJustThePlace() {
        assertEquals("Manipal" to "", FolderImport.splitDescription("  Manipal "))
        assertEquals("" to "", FolderImport.splitDescription(""))
    }

    @Test
    fun readsVideoPositions() {
        assertEquals(12.9716 to 77.5946, FolderImport.parseIso6709("+12.9716+077.5946/"))
        assertEquals(-33.8688 to -151.2093, FolderImport.parseIso6709("-33.8688-151.2093+58.000/"))
    }

    @Test
    fun ignoresMissingOrEmptyVideoPositions() {
        assertNull(FolderImport.parseIso6709(null))
        assertNull(FolderImport.parseIso6709(""))
        assertNull(FolderImport.parseIso6709("+0.0000+0.0000/"))
        assertNull(FolderImport.parseIso6709("+95.0000+010.0000/"))
    }
}
