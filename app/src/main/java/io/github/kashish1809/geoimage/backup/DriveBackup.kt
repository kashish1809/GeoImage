package io.github.kashish1809.geoimage.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import io.github.kashish1809.geoimage.BuildConfig
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/** Where uploading to Google Drive stands, for the Settings screen. */
data class DriveState(
    val waiting: Int = 0,
    val uploaded: Int = 0,
    /** Google needs the user to sign in again before uploads can carry on. */
    val needsSignIn: Boolean = false,
    val lastUploadAt: Long? = null,
)

/** The one Google permission GeoImage asks for: its own files in the user's Drive, nothing else. */
object DriveAuth {
    const val SCOPE = "https://www.googleapis.com/auth/drive.file"

    fun request(): AuthorizationRequest =
        AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()
}

/**
 * Captures waiting to go to Google Drive. Kept in a small file in app storage, so the list
 * survives the app being closed or the phone restarting.
 */
class DriveQueue private constructor(context: Context) {
    private val app = context.applicationContext
    private val file = File(app.filesDir, "drive_queue.txt")
    private val prefs = app.getSharedPreferences("geoimage_drive", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(readState())
    val state: StateFlow<DriveState> = _state.asStateFlow()

    /** The GeoImage folder in the user's Drive, once it has been made. */
    var folderId: String?
        get() = prefs.getString("folderId", null)
        set(value) = prefs.edit().putString("folderId", value).apply()

    @Synchronized
    fun add(records: List<CaptureRecord>) {
        if (records.isEmpty()) return
        val have = entries().map { it.id }.toHashSet()
        val fresh = records.filter { it.id !in have }.map { Entry(it.id, it.uri, it.type == MediaType.VIDEO) }
        if (fresh.isEmpty()) return
        file.appendText(fresh.joinToString("") { it.encode() + "\n" })
        refresh()
    }

    @Synchronized
    fun entries(): List<Entry> =
        runCatching { file.readLines().mapNotNull(Entry::decode) }.getOrDefault(emptyList())

    @Synchronized
    fun remove(id: Long, uploaded: Boolean) {
        val left = entries().filterNot { it.id == id }
        file.writeText(left.joinToString("") { it.encode() + "\n" })
        if (uploaded) {
            prefs.edit()
                .putInt("uploaded", prefs.getInt("uploaded", 0) + 1)
                .putLong("lastUploadAt", System.currentTimeMillis())
                .apply()
        }
        refresh()
    }

    @Synchronized
    fun clear() {
        file.delete()
        refresh()
    }

    fun setNeedsSignIn(value: Boolean) {
        prefs.edit().putBoolean("needsSignIn", value).apply()
        refresh()
    }

    private fun refresh() {
        _state.value = readState()
    }

    private fun readState() = DriveState(
        waiting = runCatching { if (file.exists()) file.readLines().count { it.isNotBlank() } else 0 }.getOrDefault(0),
        uploaded = prefs.getInt("uploaded", 0),
        needsSignIn = prefs.getBoolean("needsSignIn", false),
        lastUploadAt = prefs.getLong("lastUploadAt", 0L).takeIf { it > 0 },
    )

    /** One capture to upload: its log id, where the file is, and whether it's a video. */
    data class Entry(val id: Long, val uri: String, val video: Boolean) {
        fun encode() = "$id|${if (video) "v" else "p"}|$uri"

        companion object {
            fun decode(line: String): Entry? {
                val parts = line.split('|', limit = 3)
                if (parts.size != 3) return null
                return Entry(parts[0].toLongOrNull() ?: return null, parts[2], parts[1] == "v")
            }
        }
    }

    companion object {
        @Volatile private var instance: DriveQueue? = null

        fun get(context: Context): DriveQueue =
            instance ?: synchronized(this) { instance ?: DriveQueue(context).also { instance = it } }

        private const val WORK_NAME = "drive_upload"

        /** Uploads what is waiting, now or as soon as there is a suitable connection. */
        fun schedule(context: Context, wifiOnly: Boolean) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val work = OneTimeWorkRequestBuilder<DriveUploadWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            // A run already going picks new captures up; a later one makes sure none are missed.
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, work)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}

/** Uploads waiting captures to the GeoImage folder in the user's Google Drive, one at a time. */
class DriveUploadWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val queue = DriveQueue.get(applicationContext)
        val token = try {
            val result = Tasks.await(
                Identity.getAuthorizationClient(applicationContext).authorize(DriveAuth.request()),
                30, TimeUnit.SECONDS,
            )
            if (result.hasResolution()) null else result.accessToken
        } catch (e: Exception) {
            null
        }
        if (token == null) {
            // Only the user can sign in again, from Settings, so waiting captures stay queued.
            queue.setNeedsSignIn(true)
            return Result.success()
        }
        queue.setNeedsSignIn(false)
        val drive = DriveApi(token)
        var newFolders = 0
        while (!isStopped) {
            val entry = queue.entries().firstOrNull() ?: return Result.success()
            try {
                val folder = queue.folderId ?: drive.createFolder(FOLDER_NAME).also { queue.folderId = it }
                val outcome = drive.upload(applicationContext, entry, folder)
                when (outcome) {
                    DriveApi.Outcome.DONE -> queue.remove(entry.id, uploaded = true)
                    DriveApi.Outcome.GONE -> queue.remove(entry.id, uploaded = false)
                    // The folder was deleted in Drive: make a new one and try again.
                    DriveApi.Outcome.NO_FOLDER -> {
                        queue.folderId = null
                        if (++newFolders > 2) return Result.retry()
                    }
                    DriveApi.Outcome.SIGNED_OUT -> {
                        queue.setNeedsSignIn(true)
                        return Result.retry()
                    }
                }
            } catch (e: IOException) {
                // No connection, or Google is busy: WorkManager tries again later.
                return Result.retry()
            }
        }
        return Result.retry()
    }

    private companion object {
        const val FOLDER_NAME = "GeoImage"
    }
}

/** The few Google Drive calls GeoImage makes, over plain HTTPS. */
class DriveApi(private val token: String) {
    enum class Outcome { DONE, GONE, NO_FOLDER, SIGNED_OUT }

    fun createFolder(name: String): String {
        val body = JSONObject().put("name", name).put("mimeType", "application/vnd.google-apps.folder").toString()
        val connection = open("https://www.googleapis.com/drive/v3/files?fields=id", "POST")
        connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        connection.doOutput = true
        try {
            connection.outputStream.use { it.write(body.toByteArray()) }
            if (connection.responseCode !in 200..299) throw IOException("Drive answered ${connection.responseCode}")
            val text = connection.inputStream.use { it.readBytes().decodeToString() }
            return JSONObject(text).getString("id")
        } finally {
            connection.disconnect()
        }
    }

    /** Sends one file with Drive's resumable upload, which suits large videos too. */
    fun upload(context: Context, entry: DriveQueue.Entry, folderId: String): Outcome {
        val uri = Uri.parse(entry.uri)
        val resolver = context.contentResolver
        val size = sizeOf(context, uri) ?: return Outcome.GONE
        val mime = if (entry.video) "video/mp4" else "image/jpeg"
        val name = nameOf(context, uri) ?: "GeoImage_${entry.id}.${if (entry.video) "mp4" else "jpg"}"

        val meta = JSONObject().put("name", name).put("parents", org.json.JSONArray().put(folderId)).toString()
        val start = open("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable", "POST")
        start.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        start.setRequestProperty("X-Upload-Content-Type", mime)
        start.setRequestProperty("X-Upload-Content-Length", size.toString())
        start.doOutput = true
        val session = try {
            start.outputStream.use { it.write(meta.toByteArray()) }
            when (start.responseCode) {
                in 200..299 -> start.getHeaderField("Location") ?: throw IOException("Drive gave no upload address")
                401, 403 -> return Outcome.SIGNED_OUT
                404 -> return Outcome.NO_FOLDER
                else -> throw IOException("Drive answered ${start.responseCode}")
            }
        } finally {
            start.disconnect()
        }

        val put = (URL(session).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            connectTimeout = 20_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", mime)
            setFixedLengthStreamingMode(size)
        }
        try {
            val input = try {
                resolver.openInputStream(uri)
            } catch (e: FileNotFoundException) {
                null
            } ?: return Outcome.GONE
            input.use { from -> put.outputStream.use { to -> from.copyTo(to, 64 * 1024) } }
            return when (put.responseCode) {
                200, 201 -> Outcome.DONE
                401, 403 -> Outcome.SIGNED_OUT
                else -> throw IOException("Drive answered ${put.responseCode}")
            }
        } finally {
            put.disconnect()
        }
    }

    private fun open(url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("User-Agent", "GeoImage/${BuildConfig.VERSION_NAME}")
        }

    /** The file's size, or null when it no longer exists. */
    private fun sizeOf(context: Context, uri: Uri): Long? {
        val length = try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
        } catch (e: FileNotFoundException) {
            return null
        } catch (e: SecurityException) {
            return null
        } ?: return null
        if (length >= 0) return length
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
            }
        }.getOrNull()
    }

    private fun nameOf(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
        }
    }.getOrNull()
}
