package io.github.kashish1809.geoimage.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import io.github.kashish1809.geoimage.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Where downloading and installing an update stands. */
sealed interface InstallState {
    data object Idle : InstallState
    /** [progress] runs from 0 to 1, or is null while the size is unknown. */
    data class Downloading(val progress: Float?) : InstallState
    /** The APK is downloaded and checked, and the phone's installer can open it. */
    data class Ready(val file: File) : InstallState
    data class Failed(val message: String) : InstallState
}

/** Why a downloaded APK can't be installed over this app, or null when it can. */
object UpdateRules {
    const val MAX_BYTES = 200L * 1024 * 1024

    /** A file name that is safe to use whatever the release tag holds. */
    fun fileName(version: String): String =
        "GeoImage-" + version.filter { it.isLetterOrDigit() || it == '.' || it == '-' }.ifBlank { "update" } + ".apk"

    fun problem(
        packageName: String?,
        versionCode: Long,
        sameSigner: Boolean,
        installedPackage: String,
        installedCode: Long,
        signerKnown: Boolean = true,
    ): String? = when {
        packageName == null -> "The download isn't a working app file."
        packageName != installedPackage -> "The download is a different app, so it wasn't installed."
        versionCode <= installedCode -> "The download isn't newer than the GeoImage you have."
        !signerKnown -> "Couldn't check who signed the download, so it wasn't installed. Get it from the release page instead."
        !sameSigner -> "This release was signed with a different key from your GeoImage, so Android " +
            "won't install it over this one. Uninstall GeoImage first, then install the release."
        else -> null
    }
}

/**
 * Downloads the APK attached to a GitHub release into app storage, checks that it is a newer
 * GeoImage signed with the same key, then hands it to Android's own installer, which asks the
 * user to confirm. Nothing is installed without that confirmation.
 */
class UpdateInstaller(context: Context) {
    private val app = context.applicationContext
    private val dir = File(app.cacheDir, "updates")

    /** Removes downloads left from earlier updates. */
    fun clearOld() {
        dir.listFiles()?.forEach { it.delete() }
    }

    suspend fun download(update: AvailableUpdate, onProgress: (Float?) -> Unit): InstallState = withContext(Dispatchers.IO) {
        val url = update.apkUrl
        if (url == null || !url.startsWith("https://github.com/")) {
            return@withContext InstallState.Failed("This release has no app file to download.")
        }
        dir.mkdirs()
        clearOld()
        val target = File(dir, UpdateRules.fileName(update.version))
        // Its own name, so a cancelled download that is still winding down can't remove this one.
        val part = File(dir, "${target.name}.${System.nanoTime()}.part")
        val connection = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "GeoImage/${BuildConfig.VERSION_NAME}")
            }
        } catch (e: Exception) {
            return@withContext InstallState.Failed("Couldn't reach GitHub. Check the internet and try again.")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext InstallState.Failed("GitHub didn't send the file (error ${connection.responseCode}).")
            }
            // A redirect must stay on https; GitHub hands release files to its own download host.
            if (connection.url.protocol != "https") {
                return@withContext InstallState.Failed("The download was moved to an unsafe address, so it was stopped.")
            }
            val total = connection.contentLengthLong
            if (total > UpdateRules.MAX_BYTES) return@withContext InstallState.Failed("The file is too big to be GeoImage.")
            var read = 0L
            var lastShown = -1
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        // Cancel was tapped while waiting for data.
                        ensureActive()
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        read += n
                        if (read > UpdateRules.MAX_BYTES) return@withContext InstallState.Failed("The file is too big to be GeoImage.")
                        if (total > 0) {
                            val percent = (read * 100 / total).toInt()
                            if (percent != lastShown) {
                                lastShown = percent
                                onProgress(percent / 100f)
                            }
                        } else {
                            onProgress(null)
                        }
                    }
                }
            }
            if (!part.renameTo(target)) return@withContext InstallState.Failed("Couldn't save the download.")
            val problem = check(target)
            if (problem != null) {
                target.delete()
                InstallState.Failed(problem)
            } else {
                InstallState.Ready(target)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            part.delete()
            throw e
        } catch (e: Exception) {
            part.delete()
            InstallState.Failed("The download stopped. Check the internet and try again.")
        } finally {
            connection.disconnect()
        }
    }

    /** Checks the downloaded file against the installed app before Android is asked to install it. */
    private fun check(file: File): String? {
        val pm = app.packageManager
        // Android 9 and 10 only read a file's signature when the older flag is set as well.
        @Suppress("DEPRECATION")
        val flags = PackageManager.GET_SIGNATURES or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else 0
        val archive = pm.getPackageArchiveInfo(file.path, flags)
        val installed = pm.getPackageInfo(app.packageName, flags)
        return UpdateRules.problem(
            packageName = archive?.packageName,
            versionCode = archive?.let(::codeOf) ?: 0L,
            sameSigner = archive != null && signers(archive) == signers(installed) && signers(installed).isNotEmpty(),
            signerKnown = archive == null || signers(archive).isNotEmpty(),
            installedPackage = app.packageName,
            installedCode = codeOf(installed),
        )
    }

    private fun codeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()

    private fun signers(info: PackageInfo): Set<String> {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo
            when {
                signing == null -> @Suppress("DEPRECATION") info.signatures
                signing.hasMultipleSigners() -> signing.apkContentsSigners
                else -> signing.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION") info.signatures
        }
        return raw?.map { it.toCharsString() }?.toSet() ?: emptySet()
    }

    /** True when Android lets GeoImage open the installer (the "install unknown apps" switch). */
    fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || app.packageManager.canRequestPackageInstalls()

    /** The phone's settings page where the user can let GeoImage install updates. */
    fun allowInstallsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))

    /** Android's installer for the downloaded file. The user confirms the install there. */
    fun installIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
