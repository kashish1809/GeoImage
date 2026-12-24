package io.github.kashish1809.geoimage.update

import org.json.JSONObject

/** A newer GeoImage on the GitHub releases page. */
data class AvailableUpdate(
    val version: String,
    /** The release page, where the notes and every file are. */
    val pageUrl: String,
    /** The APK attached to the release, when there is one. */
    val apkUrl: String?,
    val notes: String,
)

/** What a check for updates found. */
sealed interface UpdateCheck {
    data class Found(val update: AvailableUpdate) : UpdateCheck
    data object UpToDate : UpdateCheck
    /** The repository has no published release, or GitHub can't show it (a private repository). */
    data object NoReleases : UpdateCheck
    data object Offline : UpdateCheck
}

object Versions {
    /** The numbers in a version, so "v1.10.2-beta" reads as 1, 10, 2. */
    fun parts(version: String): List<Int> =
        Regex("\\d+").findAll(version.substringBefore('-').substringBefore('+')).map { it.value.toIntOrNull() ?: 0 }.toList()

    /** True when [candidate] is a later version than [current]; 1.10 is later than 1.9. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parts(candidate)
        val b = parts(current)
        if (a.isEmpty()) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}

/** Release notes as plain words: the update window can't show headings, bold or links. */
object ReleaseNotes {
    private val picture = Regex("""!\[[^\]]*\]\([^)]*\)|<img[^>]*>""")
    private val link = Regex("""\[([^\]]*)\]\([^)]*\)""")
    private val heading = Regex("""^#{1,6}\s+""", RegexOption.MULTILINE)
    private val bullet = Regex("""^[-*]\s+""", RegexOption.MULTILINE)

    /** At most [limit] letters. Longer notes stop after a whole line, or a whole word when the line is long. */
    fun plain(markdown: String, limit: Int): String {
        val text = markdown.replace("\r\n", "\n")
            .replace(picture, "")
            .replace(link, "$1")
            .replace(heading, "")
            .replace(bullet, "• ")
            .replace("**", "")
            .replace("`", "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        if (text.length <= limit) return text
        val start = text.take(limit)
        val end = start.lastIndexOf('\n').takeIf { it >= limit / 2 } ?: start.lastIndexOf(' ').takeIf { it > 0 } ?: limit
        return start.take(end).trimEnd() + "…"
    }
}

/** Reads GitHub's answer for a repository's latest release. Kept apart from the download for tests. */
object GitHubRelease {
    fun latestUrl(repo: String) = "https://api.github.com/repos/$repo/releases/latest"

    fun parse(json: String, currentVersion: String): UpdateCheck {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return UpdateCheck.NoReleases
        val tag = o.optString("tag_name")
        if (tag.isBlank() || o.optBoolean("draft") || o.optBoolean("prerelease")) return UpdateCheck.NoReleases
        if (!Versions.isNewer(tag, currentVersion)) return UpdateCheck.UpToDate
        val assets = o.optJSONArray("assets")
        val apk = (0 until (assets?.length() ?: 0))
            .mapNotNull { assets?.optJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
            ?.optString("browser_download_url")
            ?.takeIf { it.startsWith("https://github.com/") }
        val page = o.optString("html_url").takeIf { it.startsWith("https://github.com/") } ?: return UpdateCheck.NoReleases
        return UpdateCheck.Found(
            AvailableUpdate(
                version = tag.removePrefix("v").removePrefix("V"),
                pageUrl = page,
                apkUrl = apk,
                notes = ReleaseNotes.plain(o.optString("body"), MAX_NOTES),
            )
        )
    }

    private const val MAX_NOTES = 600
}
