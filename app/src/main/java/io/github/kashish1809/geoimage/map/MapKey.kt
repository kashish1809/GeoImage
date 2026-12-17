package io.github.kashish1809.geoimage.map

import io.github.kashish1809.geoimage.data.MapType
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Which map thumbnail to show. Coordinates are rounded to 0.0001 degrees (about 11 m) so the
 * thumbnail isn't rebuilt for tiny GPS movements.
 */
data class MapKey(
    private val latSteps: Long,
    private val lngSteps: Long,
    val zoom: Int,
    val type: MapType,
    /** Null for OpenStreetMap; otherwise the Google key, so a new key fetches a new map. */
    val googleKey: String? = null,
) {
    val latitude: Double get() = latSteps / STEPS_PER_DEGREE
    val longitude: Double get() = lngSteps / STEPS_PER_DEGREE

    /** True when the other point is outside this thumbnail, or close to its edge. */
    fun isFarFrom(other: MapKey): Boolean =
        abs(latSteps - other.latSteps) > FAR_STEPS || abs(lngSteps - other.lngSteps) > FAR_STEPS

    companion object {
        private const val STEPS_PER_DEGREE = 1e4
        private const val FAR_STEPS = 15L

        fun of(latitude: Double, longitude: Double, zoom: Int, type: MapType, googleKey: String? = null) = MapKey(
            (latitude * STEPS_PER_DEGREE).roundToLong(),
            (longitude * STEPS_PER_DEGREE).roundToLong(),
            zoom,
            type,
            googleKey,
        )
    }
}
