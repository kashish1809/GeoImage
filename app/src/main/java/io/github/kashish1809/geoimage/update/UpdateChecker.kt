package io.github.kashish1809.geoimage.update

import android.content.Context
import io.github.kashish1809.geoimage.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Asks GitHub whether a newer GeoImage has been released. It only reads the public releases
 * page; nothing about the phone or the user is sent. Downloading and installing stay with the user.
 */
class UpdateChecker(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("geoimage_updates", Context.MODE_PRIVATE)

    /** When the last automatic check ran. */
    var lastCheck: Long
        get() = prefs.getLong("lastCheck", 0L)
        set(value) = prefs.edit().putLong("lastCheck", value).apply()

    /** A version the user chose to skip, so they aren't asked about it again. */
    var skippedVersion: String
        get() = prefs.getString("skippedVersion", "") ?: ""
        set(value) = prefs.edit().putString("skippedVersion", value).apply()

    /** The version to offer again on the next start, after Android closed GeoImage to allow installing it. */
    var reofferVersion: String
        get() = prefs.getString("reofferVersion", "") ?: ""
        set(value) = prefs.edit().putString("reofferVersion", value).apply()

    fun dueForAutomaticCheck(now: Long): Boolean = now - lastCheck >= CHECK_EVERY_MS

    suspend fun check(): UpdateCheck = withContext(Dispatchers.IO) {
        val connection = runCatching { URL(GitHubRelease.latestUrl(BuildConfig.UPDATE_REPO)).openConnection() as HttpURLConnection }
            .getOrNull() ?: return@withContext UpdateCheck.Offline
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "GeoImage/${BuildConfig.VERSION_NAME}")
        try {
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val text = connection.inputStream.use { it.readBytes().decodeToString() }
                    GitHubRelease.parse(text, BuildConfig.VERSION_NAME)
                }
                // GitHub answers 404 when there is no release yet, or the repository is private.
                HttpURLConnection.HTTP_NOT_FOUND -> UpdateCheck.NoReleases
                else -> UpdateCheck.Offline
            }
        } catch (e: Exception) {
            UpdateCheck.Offline
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val CHECK_EVERY_MS = 24 * 60 * 60 * 1000L
    }
}
