package io.github.kashish1809.geoimage.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {

    @Test
    fun comparesVersionsByNumberNotByText() {
        assertTrue(Versions.isNewer("v1.10.0", "1.9.3"))
        assertTrue(Versions.isNewer("1.0.1", "1.0.0"))
        assertTrue(Versions.isNewer("2", "1.9.9"))
        assertFalse(Versions.isNewer("v1.0.0", "1.0.0"))
        assertFalse(Versions.isNewer("1.0", "1.0.0"))
        assertFalse(Versions.isNewer("0.9.9", "1.0.0"))
        assertFalse(Versions.isNewer("latest", "1.0.0"))
    }

    @Test
    fun ignoresWordsAfterTheNumbers() {
        assertEquals(listOf(1, 2, 3), Versions.parts("v1.2.3-beta4"))
    }

    private fun release(tag: String, extra: String = "") = """
        {"tag_name":"$tag","html_url":"https://github.com/kashish1809/GeoImage/releases/tag/$tag",
         "draft":false,"prerelease":false,"body":"  New map types.  ",$extra
         "assets":[{"name":"notes.txt","browser_download_url":"https://github.com/x/notes.txt"},
                   {"name":"GeoImage-1.1.0.apk","browser_download_url":"https://github.com/kashish1809/GeoImage/releases/download/$tag/GeoImage-1.1.0.apk"}]}
    """.trimIndent()

    @Test
    fun findsTheNewerReleaseAndItsApk() {
        val found = GitHubRelease.parse(release("v1.1.0"), "1.0.0") as UpdateCheck.Found
        assertEquals("1.1.0", found.update.version)
        assertEquals("New map types.", found.update.notes)
        assertEquals("https://github.com/kashish1809/GeoImage/releases/download/v1.1.0/GeoImage-1.1.0.apk", found.update.apkUrl)
    }

    @Test
    fun theSameVersionIsUpToDate() {
        assertEquals(UpdateCheck.UpToDate, GitHubRelease.parse(release("v1.0.0"), "1.0.0"))
    }

    @Test
    fun testReleasesAndBadAnswersAreNotOffered() {
        assertEquals(UpdateCheck.NoReleases, GitHubRelease.parse(release("v2.0.0", "\"prerelease_note\":1,").replace("\"prerelease\":false", "\"prerelease\":true"), "1.0.0"))
        assertEquals(UpdateCheck.NoReleases, GitHubRelease.parse("""{"message":"Not Found"}""", "1.0.0"))
        assertEquals(UpdateCheck.NoReleases, GitHubRelease.parse("<html>", "1.0.0"))
    }
}
