package io.github.kashish1809.geoimage.data

import java.util.concurrent.atomic.AtomicBoolean
import java.io.IOException
import java.io.FileNotFoundException
import android.util.AtomicFile
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class MediaType { PHOTO, VIDEO }

/** One photo or video taken in the app, used by the gallery and the reports screen. */
data class CaptureRecord(
    val id: Long,
    val uri: String,
    val type: MediaType,
    val timestamp: Long,
    val latitude: Double?,
    val longitude: Double?,
    val title: String,
    val address: String,
    val note: String,
    /** True when a person gave the place, instead of the phone's GPS or the photo itself. */
    val byHand: Boolean = false,
) {
    /** The place name, or words to show in its place. */
    val placeLabel: String get() = title.ifBlank { "No address" }

    /** Just the first part of the place, usually the city, for where the whole name has no room. */
    val shortPlace: String get() = title.split(',').firstOrNull { it.isNotBlank() }?.trim() ?: "No address"
}

/**
 * Keeps the capture log in a small JSON file in app storage. There is one for the whole app: the
 * file is always written from the list in memory, so two copies would undo each other's changes.
 */
class RecordStore private constructor(context: Context) {
    private val file = File(context.applicationContext.filesDir, "captures.json")
    // Written to storage in full before it takes the old file's place, so a flat battery can't empty it.
    private val log = AtomicFile(file)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<List<CaptureRecord>> = _state.asStateFlow()

    /** True while the GeoImage folders are being scanned, so two scans don't run at once. */
    val importing = AtomicBoolean(false)

    @Synchronized
    fun add(record: CaptureRecord): CaptureRecord {
        // A folder scan may have found the file first. The app knows more about it, so that wins.
        val media = mediaIdOf(record.uri)
        val listed = if (media == null) null else _state.value.firstOrNull { mediaIdOf(it.uri) == media }
        if (listed != null) {
            val merged = record.copy(id = listed.id)
            _state.value = _state.value.map { if (it.id == listed.id) merged else it }
            persist()
            return merged
        }
        // Ids come from the clock. The gallery needs each one to be different.
        var id = record.id
        while (_state.value.any { it.id == id }) id++
        val added = record.copy(id = id)
        _state.value = _state.value + added
        persist()
        return added
    }

    /** Adds many at once, writing the log a single time. Returns how many were added. */
    @Synchronized
    fun addAll(records: List<CaptureRecord>): Int {
        if (records.isEmpty()) return 0
        val used = _state.value.mapTo(HashSet()) { it.id }
        // A photo saved while a scan ran is on the list already; don't add it a second time.
        val present = _state.value.mapNotNullTo(HashSet()) { mediaIdOf(it.uri) }
        val fresh = records.filter { r -> mediaIdOf(r.uri).let { it == null || it !in present } }
        if (fresh.isEmpty()) return 0
        val added = fresh.map { r ->
            var id = r.id
            while (!used.add(id)) id++
            r.copy(id = id)
        }
        _state.value = _state.value + added
        persist()
        return added.size
    }

    /**
     * MediaStore numbers of files the person took off the list but kept on the phone, so a scan of the
     * GeoImage folder doesn't put them back.
     */
    private val forgottenFile = AtomicFile(File(context.applicationContext.filesDir, "forgotten_media.json"))

    /** When this copy of the app was installed. MediaStore numbers saved by another install mean nothing here. */
    private val installTime: Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
    }.getOrDefault(0L)
    private val forgotten: MutableSet<Long> = loadForgotten()

    @Synchronized
    fun forgottenMedia(): Set<Long> = forgotten.toSet()

    /** Takes a capture off the list but leaves the file, and remembers not to bring it back. */
    @Synchronized
    fun forget(record: CaptureRecord) {
        mediaIdOf(record.uri)?.let { id ->
            if (forgotten.add(id)) saveForgotten()
        }
        remove(record.id)
    }

    private fun saveForgotten() {
        forgottenFile.save(JSONObject().put("install", installTime).put("ids", JSONArray(forgotten.toList())).toString())
    }

    /**
     * Reads the list back, but only when this install wrote it. An older list without the install time, or one a backup
     * brought back from another install, could hide photos that were never taken off, so it is dropped.
     */
    private fun loadForgotten(): MutableSet<Long> {
        val text = try {
            forgottenFile.readFully().decodeToString()
        } catch (e: Exception) {
            return HashSet()
        }
        val ids = runCatching {
            val o = JSONObject(text)
            if (o.getLong("install") != installTime) null
            else o.getJSONArray("ids").let { array -> (0 until array.length()).mapTo(HashSet()) { array.getLong(it) } }
        }.getOrNull()
        if (ids == null) runCatching { forgottenFile.delete() }
        return ids ?: HashSet()
    }

    @Synchronized
    fun remove(id: Long) {
        _state.value = _state.value.filterNot { it.id == id }
        persist()
    }

    /** Takes many captures off the list at once, writing the log a single time. Returns how many were removed. */
    @Synchronized
    fun removeAll(ids: Set<Long>): Int {
        if (ids.isEmpty()) return 0
        val before = _state.value
        val left = before.filterNot { it.id in ids }
        val removed = before.size - left.size
        if (removed == 0) return 0
        _state.value = left
        persist()
        return removed
    }

    /** Gives a capture a new place, for example one the person picked on the map. */
    @Synchronized
    fun setPosition(id: Long, latitude: Double, longitude: Double) {
        val current = _state.value
        if (current.none { it.id == id }) return
        _state.value = current.map { if (it.id == id) it.copy(latitude = latitude, longitude = longitude) else it }
        persist()
    }

    fun find(id: Long): CaptureRecord? = _state.value.firstOrNull { it.id == id }

    private fun load(): List<CaptureRecord> {
        val array = try {
            JSONArray(log.readFully().decodeToString())
        } catch (e: FileNotFoundException) {
            return emptyList()
        } catch (e: Exception) {
            // Set the unreadable log aside instead of writing over it with the next capture.
            runCatching { file.copyTo(File(file.parentFile, "${file.name}.damaged"), overwrite = true) }
            return emptyList()
        }
        // One damaged entry must not hide all the others.
        return withoutRepeats((0 until array.length()).mapNotNull { i -> runCatching { read(array.getJSONObject(i)) }.getOrNull() })
    }

    private fun read(o: JSONObject) = CaptureRecord(
        id = o.getLong("id"),
        uri = o.getString("uri"),
        type = runCatching { MediaType.valueOf(o.getString("type")) }.getOrDefault(MediaType.PHOTO),
        timestamp = o.getLong("timestamp"),
        latitude = if (o.isNull("latitude")) null else o.getDouble("latitude"),
        longitude = if (o.isNull("longitude")) null else o.getDouble("longitude"),
        title = o.optString("title"),
        address = o.optString("address"),
        note = o.optString("note"),
        byHand = o.optBoolean("byHand"),
    )

    private fun persist() {
        val array = JSONArray()
        _state.value.forEach { r ->
            array.put(
                JSONObject()
                    .put("id", r.id)
                    .put("uri", r.uri)
                    .put("type", r.type.name)
                    .put("timestamp", r.timestamp)
                    .put("latitude", r.latitude ?: JSONObject.NULL)
                    .put("longitude", r.longitude ?: JSONObject.NULL)
                    .put("title", r.title)
                    .put("address", r.address)
                    .put("note", r.note)
                    .apply { if (r.byHand) put("byHand", true) }
            )
        }
        log.save(array.toString())
    }

    companion object {
        @Volatile private var instance: RecordStore? = null

        fun get(context: Context): RecordStore =
            instance ?: synchronized(this) { instance ?: RecordStore(context).also { instance = it } }
    }
}

/**
 * Replaces the file's contents, or leaves the old ones when it can't, for example on a full phone.
 * The list in memory is still right then, and the next change writes it again.
 */
private fun AtomicFile.save(text: String) {
    val out = try {
        startWrite()
    } catch (e: IOException) {
        return
    }
    try {
        out.write(text.toByteArray())
        finishWrite(out)
    } catch (e: IOException) {
        failWrite(out)
    }
}

/**
 * Lists each file once. Up to 1.3 a new video could be on the list twice, because a scan of its folder
 * had already found it. The later entry stays, unless only the earlier one has a place name.
 */
internal fun withoutRepeats(records: List<CaptureRecord>, mediaId: (String) -> Long? = ::mediaIdOf): List<CaptureRecord> {
    val best = HashMap<Long, CaptureRecord>()
    for (r in records) {
        val id = mediaId(r.uri) ?: continue
        val other = best[id]
        if (other == null || r.title.isNotBlank() || other.title.isBlank()) best[id] = r
    }
    return records.filter { r -> mediaId(r.uri)?.let { best[it] === r } ?: true }
}

/** The MediaStore number at the end of a capture's address, or null when it isn't a MediaStore address. */
fun mediaIdOf(uri: String): Long? {
    val parsed = runCatching { android.net.Uri.parse(uri) }.getOrNull() ?: return null
    if (parsed.authority != android.provider.MediaStore.AUTHORITY) return null
    return parsed.lastPathSegment?.toLongOrNull()
}
