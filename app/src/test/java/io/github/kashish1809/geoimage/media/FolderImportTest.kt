package io.github.kashish1809.geoimage.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun placeRunsToTheCountryWhenTheAddressRepeatsIt() {
        assertEquals(
            "Mumbai, Maharashtra, India" to "Apollo Bandar, Colaba, Mumbai, Maharashtra 400001, India",
            FolderImport.splitDescription("Mumbai, Maharashtra, India, Apollo Bandar, Colaba, Mumbai, Maharashtra 400001, India"),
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

    @Test
    fun skipsTheCopyWithoutTheStamp() {
        assertTrue(FolderImport.isUnstampedCopy("GeoImage_20261222_101500_123_original.jpg"))
        assertFalse(FolderImport.isUnstampedCopy("GeoImage_20261222_101500_123.jpg"))
        assertFalse(FolderImport.isUnstampedCopy(null))
    }
}
