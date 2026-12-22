package io.github.kashish1809.geoimage.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateRulesTest {
    private val pkg = "io.github.kashish1809.geoimage"

    @Test fun newerSameSignerIsAllowed() {
        assertNull(UpdateRules.problem(pkg, 10100, sameSigner = true, installedPackage = pkg, installedCode = 10000))
    }

    @Test fun otherAppIsRefused() {
        assertNotNull(UpdateRules.problem("com.example.other", 10100, true, pkg, 10000))
    }

    @Test fun notAnAppIsRefused() {
        assertNotNull(UpdateRules.problem(null, 0, false, pkg, 10000))
    }

    @Test fun sameOrOlderVersionIsRefused() {
        assertNotNull(UpdateRules.problem(pkg, 10000, true, pkg, 10000))
        assertNotNull(UpdateRules.problem(pkg, 9000, true, pkg, 10000))
    }

    @Test fun otherKeyIsRefusedWithAWayOut() {
        val message = UpdateRules.problem(pkg, 10100, sameSigner = false, installedPackage = pkg, installedCode = 10000)
        assertNotNull(message)
        assert(message!!.contains("Uninstall"))
    }

    @Test fun fileNameKeepsOnlySafeCharacters() {
        assertEquals("GeoImage-v1.1.apk", UpdateRules.fileName("v1.1"))
        assertEquals(false, UpdateRules.fileName("v1.1/../../x").contains('/'))
        assertEquals("GeoImage-update.apk", UpdateRules.fileName("//"))
    }

    @Test
    fun anUnreadableSignatureNeverAsksForAnUninstall() {
        val text = UpdateRules.problem(
            packageName = "app", versionCode = 2, sameSigner = false, signerKnown = false,
            installedPackage = "app", installedCode = 1,
        )
        org.junit.Assert.assertNotNull(text)
        org.junit.Assert.assertFalse(text!!.contains("Uninstall"))
    }
}
