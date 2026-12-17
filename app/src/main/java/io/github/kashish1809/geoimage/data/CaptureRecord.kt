package io.github.kashish1809.geoimage.data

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
) {
    /** The place name, or words to show in its place. */
    val placeLabel: String get() = title.ifBlank { "No address" }
}

/** Keeps the capture log in a small JSON file in app storage. */
class RecordStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "captures.json")
    private val _state = MutableStateFlow(load())
    val state: StateFlow<List<CaptureRecord>> = _state.asStateFlow()

    @Synchronized
    fun add(record: CaptureRecord): CaptureRecord {
        // Ids come from the clock. The gallery needs each one to be different.
        var id = record.id
        while (_state.value.any { it.id == id }) id++
        val added = record.copy(id = id)
        _state.value = _state.value + added
        persist()
        return added
    }

    @Synchronized
    fun remove(id: Long) {
        _state.value = _state.value.filterNot { it.id == id }
        persist()
    }

    fun find(id: Long): CaptureRecord? = _state.value.firstOrNull { it.id == id }

    private fun load(): List<CaptureRecord> {
        if (!file.exists()) return emptyList()
        val array = try {
            JSONArray(file.readText())
        } catch (e: Exception) {
            // Set the unreadable log aside instead of writing over it with the next capture.
            runCatching { file.copyTo(File(file.parentFile, "${file.name}.damaged"), overwrite = true) }
            return emptyList()
        }
        // One damaged entry must not hide all the others.
        return (0 until array.length()).mapNotNull { i -> runCatching { read(array.getJSONObject(i)) }.getOrNull() }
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
            )
        }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(array.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(array.toString())
            tmp.delete()
        }
    }
}
