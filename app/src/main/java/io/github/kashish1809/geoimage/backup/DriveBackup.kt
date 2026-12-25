package io.github.kashish1809.geoimage.backup

import java.util.concurrent.ExecutionException
import java.io.InputStream
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.ApiException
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
import org.json.JSONException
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
    /** Why uploads are stuck, when it is something the user can fix. */
    val problem: DriveError? = null,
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
        // A line cut short, for example by a flat battery, must not run into the first new one.
        val cutShort = runCatching { file.exists() && file.length() > 0 && !file.readText().endsWith("\n") }.getOrDefault(false)
        file.appendText((if (cutShort) "\n" else "") + fresh.joinToString("") { it.encode() + "\n" })
        refresh()
    }

    @Synchronized
    fun entries(): List<Entry> =
        runCatching { file.readLines().mapNotNull(Entry::decode) }.getOrDefault(emptyList())

    @Synchronized
    fun remove(id: Long, uploaded: Boolean) {
        val left = entries().filterNot { it.id == id }
        write(left)
        setSession(id, null)
        if (uploaded) {
            prefs.edit()
                .putInt("uploaded", prefs.getInt("uploaded", 0) + 1)
                .putLong("lastUploadAt", System.currentTimeMillis())
                .apply()
        }
        refresh()
    }

    /** Lets the other captures go first when this one keeps failing. */
    @Synchronized
    fun moveToBack(id: Long) {
        val (stuck, others) = entries().partition { it.id == id }
        write(others + stuck)
    }

    private fun write(entries: List<Entry>) = file.writeText(entries.joinToString("") { it.encode() + "\n" })

    /** Where a started upload can be carried on, or null. */
    fun session(id: Long): String? = prefs.getString("session_$id", null)

    fun setSession(id: Long, address: String?) = prefs.edit().putString("session_$id", address).apply()

    @Synchronized
    fun clear() {
        val sessions = prefs.all.keys.filter { it.startsWith("session_") }
        prefs.edit().apply { sessions.forEach { remove(it) } }.remove("problem").apply()
        file.delete()
        refresh()
    }

    fun setNeedsSignIn(value: Boolean) {
        prefs.edit().putBoolean("needsSignIn", value).apply()
        refresh()
    }

    fun setProblem(error: DriveError?) {
        prefs.edit().putString("problem", error?.name).apply()
        refresh()
    }

    private fun refresh() {
        _state.value = readState()
    }

    private fun readState() = DriveState(
        // Lines that can't be read are left out here, and dropped the next time the list is written.
        waiting = runCatching { if (file.exists()) file.readLines().count { Entry.decode(it) != null } else 0 }.getOrDefault(0),
        uploaded = prefs.getInt("uploaded", 0),
        needsSignIn = prefs.getBoolean("needsSignIn", false),
        lastUploadAt = prefs.getLong("lastUploadAt", 0L).takeIf { it > 0 },
        problem = DriveError.entries.firstOrNull { it.name == prefs.getString("problem", null) },
    )

    /** One capture to upload: its log id, where the file is, and whether it's a video. */
    data class Entry(val id: Long, val uri: String, val video: Boolean) {
        fun encode() = "$id|${if (video) "v" else "p"}|$uri"

        companion object {
            private val RUN_ON = Regex("""\d\|[pv]\|""")

            fun decode(line: String): Entry? {
                val parts = line.split('|', limit = 3)
                if (parts.size != 3) return null
                // A half written line can run into the next one, which leaves the next entry's "|p|" or "|v|"
                // inside the address. A bar on its own can be part of a real address.
                val uri = parts[2].trim()
                if (uri.isEmpty() || ':' !in uri || RUN_ON.containsMatchIn(uri)) return null
                return Entry(parts[0].toLongOrNull() ?: return null, uri, parts[1] == "v")
            }
        }
    }

    companion object {
        @Volatile private var instance: DriveQueue? = null

        fun get(context: Context): DriveQueue =
            instance ?: synchronized(this) { instance ?: DriveQueue(context).also { instance = it } }

        private const val WORK_NAME = "drive_upload"

        /**
         * Uploads what is waiting, now or as soon as there is a suitable connection. With [startOver],
         * earlier work is replaced, so a changed Wi-Fi choice or a new sign-in counts straight away.
         */
        fun schedule(context: Context, wifiOnly: Boolean, startOver: Boolean = false) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val work = OneTimeWorkRequestBuilder<DriveUploadWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            // A run already going picks new captures up; a later one makes sure none are missed.
            val policy = if (startOver) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.APPEND_OR_REPLACE
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, work)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}

/** Why Drive turned a request down. [text] is shown in Settings, for the ones the user can do something about. */
enum class DriveError(val text: String = "") {
    SIGN_IN,
    /** Too many requests at once, or Google has a problem of its own. Trying again later works. */
    BUSY,
    NOT_FOUND,
    FULL("Your Google storage is full."),
    NOT_SET_UP("Google hasn't been set up for GeoImage yet. See Help, Google Drive uploads."),
    REFUSED("Google Drive refused the upload.");

    companion object {
        /** Reads Google's answer: the HTTP [code], and the reason inside the [body]. */
        fun of(code: Int, body: String): DriveError {
            val reason = runCatching {
                JSONObject(body).getJSONObject("error").getJSONArray("errors").getJSONObject(0).getString("reason")
            }.getOrDefault("")
            return when {
                code == 401 -> SIGN_IN
                code == 404 -> NOT_FOUND
                code == 429 || code >= 500 -> BUSY
                reason == "storageQuotaExceeded" -> FULL
                reason == "accessNotConfigured" -> NOT_SET_UP
                reason == "insufficientPermissions" -> SIGN_IN
                reason.endsWith("imitExceeded") -> BUSY
                else -> REFUSED
            }
        }
    }
}

class DriveException(val error: DriveError) : Exception(error.name)

/** Uploads waiting captures to the GeoImage folder in the user's Google Drive, one at a time. */
class DriveUploadWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    // A replaced run can still be finishing its last bytes. Waiting for it keeps a file from being sent twice.
    override fun doWork(): Result = synchronized(ONE_AT_A_TIME) { if (isStopped) Result.retry() else upload() }

    private fun upload(): Result {
        val queue = DriveQueue.get(applicationContext)
        val token = try {
            val result = Tasks.await(
                Identity.getAuthorizationClient(applicationContext).authorize(DriveAuth.request()),
                30, TimeUnit.SECONDS,
            )
            if (result.hasResolution()) {
                // Only the user can sign in again, from Settings, so waiting captures stay queued.
                queue.setNeedsSignIn(true)
                return Result.success()
            }
            result.accessToken ?: return Result.retry()
        } catch (e: Exception) {
            return when (((e as? ExecutionException)?.cause as? ApiException)?.statusCode) {
                CommonStatusCodes.SIGN_IN_REQUIRED, CommonStatusCodes.INVALID_ACCOUNT, CommonStatusCodes.RESOLUTION_REQUIRED -> {
                    queue.setNeedsSignIn(true)
                    Result.success()
                }
                CommonStatusCodes.DEVELOPER_ERROR -> {
                    queue.setProblem(DriveError.NOT_SET_UP)
                    Result.retry()
                }
                // No connection, or Google Play services was busy.
                else -> Result.retry()
            }
        }
        queue.setNeedsSignIn(false)
        val drive = DriveApi(token)
        val skipped = HashSet<Long>()
        var folderChecked = false
        while (!isStopped) {
            val entry = queue.entries().firstOrNull { it.id !in skipped } ?: return Result.success()
            // True while the folder is looked up or made, so an error there isn't blamed on this one file.
            var atFolder = true
            try {
                if (!folderChecked) {
                    // Drive takes uploads into a folder that is in the trash, and deletes them with it later.
                    queue.folderId?.let { if (!drive.folderInUse(it)) queue.folderId = null }
                    folderChecked = true
                }
                val folder = queue.folderId
                    ?: (drive.findFolder(FOLDER_NAME) ?: drive.createFolder(FOLDER_NAME)).also { queue.folderId = it }
                atFolder = false
                when (drive.upload(applicationContext, queue, entry, folder) { isStopped }) {
                    DriveApi.Outcome.DONE -> {
                        queue.remove(entry.id, uploaded = true)
                        queue.setProblem(null)
                    }
                    DriveApi.Outcome.GONE -> queue.remove(entry.id, uploaded = false)
                    // Kept in the list, in case GeoImage is allowed to read it again later.
                    DriveApi.Outcome.NO_ACCESS -> skipped += entry.id
                }
            } catch (e: DriveException) {
                when (e.error) {
                    DriveError.SIGN_IN -> {
                        queue.setNeedsSignIn(true)
                        return Result.retry()
                    }
                    DriveError.BUSY -> return Result.retry()
                    // The folder was deleted for good: the next run makes a new one.
                    DriveError.NOT_FOUND -> {
                        queue.folderId = null
                        return Result.retry()
                    }
                    DriveError.FULL, DriveError.NOT_SET_UP -> {
                        queue.setProblem(e.error)
                        return Result.retry()
                    }
                    // Something about this one file; the others may still go through.
                    DriveError.REFUSED -> {
                        queue.setProblem(e.error)
                        skipped += entry.id
                    }
                }
            } catch (e: IOException) {
                // No connection, most likely. If it keeps happening, let the other captures go first.
                if (!isStopped && runAttemptCount >= 3) queue.moveToBack(entry.id)
                return Result.retry()
            } catch (e: JSONException) {
                // Drive's answer about the folder couldn't be read. Trying again later may work.
                if (atFolder) return Result.retry()
                skipped += entry.id
            } catch (e: RuntimeException) {
                // A file that can't be opened or a broken address. Skip it so the rest still go up.
                if (atFolder) return Result.retry()
                skipped += entry.id
            }
        }
        return Result.retry()
    }

    private companion object {
        const val FOLDER_NAME = "GeoImage"
        val ONE_AT_A_TIME = Any()
    }
}

/** The few Google Drive calls GeoImage makes, over plain HTTPS. */
class DriveApi(private val token: String, private val base: String = "https://www.googleapis.com") {
    enum class Outcome { DONE, GONE, NO_ACCESS }

    /** False when the folder was deleted or is in the trash. */
    fun folderInUse(id: String): Boolean = try {
        !JSONObject(get("$base/drive/v3/files/${Uri.encode(id)}?fields=trashed")).optBoolean("trashed")
    } catch (e: DriveException) {
        if (e.error != DriveError.NOT_FOUND) throw e
        false
    }

    /** A folder GeoImage made earlier, for example before it was reinstalled. */
    fun findFolder(name: String): String? {
        val query = "name = '$name' and mimeType = '$FOLDER_TYPE' and trashed = false"
        val found = JSONObject(get("$base/drive/v3/files?pageSize=1&fields=files(id)&q=${Uri.encode(query)}"))
        return found.optJSONArray("files")?.optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() }
    }

    fun createFolder(name: String): String {
        val body = JSONObject().put("name", name).put("mimeType", FOLDER_TYPE).toString()
        val connection = open("$base/drive/v3/files?fields=id", "POST")
        connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        connection.doOutput = true
        try {
            connection.outputStream.use { it.write(body.toByteArray()) }
            return JSONObject(answer(connection)).getString("id")
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Sends one file with Drive's resumable upload. Android stops background work after about ten
     * minutes, so a large video carries on from where it got to the next time.
     */
    fun upload(context: Context, queue: DriveQueue, entry: DriveQueue.Entry, folderId: String, stopped: () -> Boolean): Outcome {
        val uri = Uri.parse(entry.uri)
        val size = try {
            sizeOf(context, uri) ?: return Outcome.GONE
        } catch (e: SecurityException) {
            return Outcome.NO_ACCESS
        }
        val mime = if (entry.video) "video/mp4" else "image/jpeg"

        var session = queue.session(entry.id)
        var sent = 0L
        if (session != null) {
            when (val state = progressOf(session, size)) {
                is Progress.Finished -> return Outcome.DONE
                is Progress.Partly -> sent = state.sent
                is Progress.Expired -> session = null
            }
        }
        val address = session ?: startUpload(context, entry, uri, folderId, mime, size).also { queue.setSession(entry.id, it) }

        val put = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = false
            doOutput = true
            setRequestProperty("Content-Type", mime)
            if (sent > 0) setRequestProperty("Content-Range", "bytes $sent-${size - 1}/$size")
            setFixedLengthStreamingMode(size - sent)
        }
        try {
            val input = try {
                context.contentResolver.openInputStream(uri)
            } catch (e: FileNotFoundException) {
                null
            } catch (e: SecurityException) {
                // GeoImage may no longer read it, for example after photo access was taken back.
                return Outcome.NO_ACCESS
            } ?: return Outcome.GONE
            input.use { from ->
                skipFully(from, sent)
                val to = put.outputStream
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    // Android ended this run, or uploads were turned off or limited to Wi-Fi.
                    if (stopped()) throw IOException("Stopped")
                    val n = from.read(buffer)
                    if (n < 0) break
                    to.write(buffer, 0, n)
                }
                to.close()
            }
            val code = put.responseCode
            if (code == 200 || code == 201) return Outcome.DONE
            if (code == 404 || code == 410) {
                // The upload address ran out. A new one is asked for on the next try.
                queue.setSession(entry.id, null)
                throw IOException("Upload address expired")
            }
            throw DriveException(DriveError.of(code, errorText(put)))
        } finally {
            put.disconnect()
        }
    }

    private fun startUpload(context: Context, entry: DriveQueue.Entry, uri: Uri, folderId: String, mime: String, size: Long): String {
        val name = nameOf(context, uri) ?: "GeoImage_${entry.id}.${if (entry.video) "mp4" else "jpg"}"
        val meta = JSONObject().put("name", name).put("parents", org.json.JSONArray().put(folderId)).toString()
        val start = open("$base/upload/drive/v3/files?uploadType=resumable", "POST")
        start.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        start.setRequestProperty("X-Upload-Content-Type", mime)
        start.setRequestProperty("X-Upload-Content-Length", size.toString())
        start.doOutput = true
        try {
            start.outputStream.use { it.write(meta.toByteArray()) }
            val code = start.responseCode
            if (code !in 200..299) throw DriveException(DriveError.of(code, errorText(start)))
            return start.getHeaderField("Location") ?: throw IOException("Drive gave no upload address")
        } finally {
            start.disconnect()
        }
    }

    private sealed interface Progress {
        data object Finished : Progress
        data object Expired : Progress
        class Partly(val sent: Long) : Progress
    }

    /** Asks Drive how much of an earlier upload arrived. */
    private fun progressOf(session: String, size: Long): Progress {
        val ask = (URL(session).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = false
            doOutput = true
            setRequestProperty("Content-Range", "bytes */$size")
            setFixedLengthStreamingMode(0)
        }
        try {
            ask.outputStream.close()
            return when (val code = ask.responseCode) {
                200, 201 -> Progress.Finished
                RESUME -> Progress.Partly(sentBytes(ask.getHeaderField("Range")).coerceAtMost(size))
                in 500..599, 429 -> throw IOException("Drive answered $code")
                else -> Progress.Expired
            }
        } finally {
            ask.disconnect()
        }
    }

    private fun skipFully(input: InputStream, count: Long) {
        val buffer = ByteArray(64 * 1024)
        var left = count
        while (left > 0) {
            val n = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
            if (n < 0) throw IOException("The file is shorter than before")
            left -= n
        }
    }

    private fun get(url: String): String {
        val connection = open(url, "GET")
        try {
            return answer(connection)
        } finally {
            connection.disconnect()
        }
    }

    private fun answer(connection: HttpURLConnection): String {
        val code = connection.responseCode
        if (code !in 200..299) throw DriveException(DriveError.of(code, errorText(connection)))
        return connection.inputStream.use { it.readBytes().decodeToString() }
    }

    private fun errorText(connection: HttpURLConnection): String =
        runCatching { connection.errorStream?.use { it.readBytes().decodeToString() } }.getOrNull().orEmpty()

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
            null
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

    companion object {
        private const val FOLDER_TYPE = "application/vnd.google-apps.folder"

        /** Drive's "send the rest" answer. */
        private const val RESUME = 308

        /** How many bytes Drive has, from its Range header: "bytes=0-524287" is 524288. None means 0. */
        internal fun sentBytes(range: String?): Long =
            range?.substringAfterLast('-', "")?.trim()?.toLongOrNull()?.plus(1) ?: 0L
    }
}
