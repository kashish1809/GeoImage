package io.github.kashish1809.geoimage.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExportCleanupTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun keepsRecentExportsAndRemovesOldOnes() {
        val now = 10L * 60 * 60 * 1000
        val recent = folder.newFile("captures.csv").apply { setLastModified(now - 5 * 60 * 1000) }
        val old = folder.newFile("route.gpx").apply { setLastModified(now - 2 * 60 * 60 * 1000) }
        ReportExporter.clearOldExports(folder.root, now)
        assertTrue(recent.exists())
        assertFalse(old.exists())
    }
}
