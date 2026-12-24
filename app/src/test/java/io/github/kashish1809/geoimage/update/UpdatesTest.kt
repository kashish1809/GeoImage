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
    fun notesAreShownWithoutTheirMarks() {
        val notes = "GeoImage 2.0 adds maps.\r\n\r\n![A map](https://example.com/a.jpg)\r\n\r\n## Fixes\r\n\r\n" +
            "- **Videos.** See [the list](https://example.com/a_b) or `Help`.\r\n- 2 * 3 and 5 - 4 stay\r\n"
        assertEquals(
            "GeoImage 2.0 adds maps.\n\nFixes\n\n• Videos. See the list or Help.\n• 2 * 3 and 5 - 4 stay",
            ReleaseNotes.plain(notes, 600),
        )
    }

    @Test
    fun longNotesStopAfterAWholeLineOrWord() {
        val lines = ReleaseNotes.plain((1..50).joinToString("\n") { "- Line number $it" }, 100)
        assertEquals("• Line number 1\n• Line number 2\n• Line number 3\n• Line number 4\n• Line number 5\n• Line number 6…", lines)
        assertEquals("One long line without any…", ReleaseNotes.plain("One long line without any break in it", 30))
        assertEquals("aaaaaaaaaa…", ReleaseNotes.plain("a".repeat(40), 10))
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
