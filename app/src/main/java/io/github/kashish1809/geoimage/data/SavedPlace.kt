package io.github.kashish1809.geoimage.data

import org.json.JSONArray
import org.json.JSONObject

/** An address kept in Settings under the user's own [name], such as "Head office". */
data class SavedPlace(
    val id: Long,
    val name: String,
    val title: String,
    val address: String,
    /** Null when only the words were saved. */
    val latitude: Double? = null,
    val longitude: Double? = null,
    val countryCode: String? = null,
) {
    /** True when [words] is somewhere in the name, place or address. */
    fun matches(words: String): Boolean =
        words.isBlank() || listOf(name, title, address).any { it.contains(words.trim(), ignoreCase = true) }

    companion object {
        const val MAX_NAME = 60

        fun encode(places: List<SavedPlace>): String = JSONArray().apply {
            places.forEach { p ->
                put(
                    JSONObject().put("id", p.id).put("name", p.name).put("title", p.title).put("address", p.address)
                        .put("latitude", p.latitude ?: JSONObject.NULL).put("longitude", p.longitude ?: JSONObject.NULL)
                        .put("country", p.countryCode ?: JSONObject.NULL)
                )
            }
        }.toString()

        /** One damaged entry doesn't hide the others. */
        fun decode(text: String?): List<SavedPlace> {
            val array = runCatching { JSONArray(text.orEmpty()) }.getOrNull() ?: return emptyList()
            return (0 until array.length()).mapNotNull { i ->
                runCatching {
                    val o = array.getJSONObject(i)
                    SavedPlace(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        title = o.optString("title"),
                        address = o.optString("address"),
                        latitude = if (o.isNull("latitude")) null else o.getDouble("latitude"),
                        longitude = if (o.isNull("longitude")) null else o.getDouble("longitude"),
                        countryCode = if (o.isNull("country")) null else o.getString("country"),
                    )
                }.getOrNull()
            }
        }

        /** [places] with [place] added, or changed when it is on the list already. */
        fun put(places: List<SavedPlace>, place: SavedPlace): List<SavedPlace> =
            if (places.any { it.id == place.id }) places.map { if (it.id == place.id) place else it } else places + place
    }
}
