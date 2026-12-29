package io.github.kashish1809.geoimage.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.kashish1809.geoimage.data.SavedPlace
import io.github.kashish1809.geoimage.location.FoundPlace
import io.github.kashish1809.geoimage.location.ResolvedAddress
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * What is typed or picked on the address page. A lookup fills in the words for new coordinates, but
 * never replaces what was typed.
 */
@Stable
class AddressForm(
    title: String = "",
    address: String = "",
    latitude: Double? = null,
    longitude: Double? = null,
    /** What a lookup gave for these words, if they came from one. */
    found: ResolvedAddress? = null,
) {
    var title by mutableStateOf(title)
        private set
    var address by mutableStateOf(address)
        private set
    var lat by mutableStateOf(latitude?.let(::plainNumber).orEmpty())
        private set
    var lng by mutableStateOf(longitude?.let(::plainNumber).orEmpty())
        private set

    /** True while the address of new coordinates is being looked up. */
    var looking by mutableStateOf(false)
        private set

    /** What the last lookup or pick gave, or null when it found nothing. */
    var found by mutableStateOf(found)
        private set

    /** The words that came from a lookup, so the next one may replace those. */
    private var filled: ResolvedAddress? = found

    /** The coordinates the words belong to. Null asks for a lookup. */
    private var wordsFor: Pair<Double, Double>? =
        if (latitude != null && longitude != null && (title.isNotBlank() || address.isNotBlank())) {
            parseCoordinate(lat)!! to parseCoordinate(lng)!!
        } else {
            null
        }

    val latitude: Double? get() = parseCoordinate(lat)?.takeIf { it in -90.0..90.0 }
    val longitude: Double? get() = parseCoordinate(lng)?.takeIf { it in -180.0..180.0 }
    val hasPosition: Boolean get() = latitude != null && longitude != null
    val hasWords: Boolean get() = title.isNotBlank() || address.isNotBlank()

    private val oneIsMissing: Boolean get() = lat.isBlank() != lng.isBlank()
    val latitudeWrong: Boolean get() = oneIsMissing || (lat.isNotBlank() && latitude == null)
    val longitudeWrong: Boolean get() = oneIsMissing || (lng.isNotBlank() && longitude == null)

    /** True when there is something to use, and no coordinate that can't be read. */
    val usable: Boolean get() = !latitudeWrong && !longitudeWrong && (hasPosition || hasWords)

    fun typeTitle(text: String) {
        title = text.take(MAX_TITLE)
    }

    fun typeAddress(text: String) {
        address = text.take(MAX_ADDRESS)
    }

    /** Map apps copy both numbers together, so a paste into either box fills both. */
    fun typeLatitude(text: String) {
        if (!pastedPair(lat, text)) lat = text
    }

    fun typeLongitude(text: String) {
        if (!pastedPair(lng, text)) lng = text
    }

    private fun pastedPair(old: String, new: String): Boolean {
        val pair = (if (new.length > old.length + 1) splitCoordinates(new) else null) ?: return false
        lat = pair.first
        lng = pair.second
        return true
    }

    /** Uses a place from a search or from the pin on the map, instead of all that was there. */
    fun use(latitude: Double, longitude: Double, address: ResolvedAddress?) {
        lat = plainNumber(latitude)
        lng = plainNumber(longitude)
        // Words typed by hand are kept when nobody knows an address for the new place.
        if (address != null || title == filled?.title) title = address?.title.orEmpty().take(MAX_TITLE)
        if (address != null || this.address == filled?.fullAddress) this.address = address?.fullAddress.orEmpty().take(MAX_ADDRESS)
        filled = address
        found = address
        looking = false
        // Without an answer, the lookup is tried again.
        wordsFor = if (address != null) here() else null
    }

    fun use(place: FoundPlace) = use(place.latitude, place.longitude, place.address)

    fun use(place: SavedPlace) {
        lat = place.latitude?.let(::plainNumber).orEmpty()
        lng = place.longitude?.let(::plainNumber).orEmpty()
        title = place.title
        address = place.address
        val words = ResolvedAddress(place.title, place.address, place.countryCode)
        filled = words
        found = words
        looking = false
        wordsFor = here()
    }

    private fun here(): Pair<Double, Double>? {
        val a = latitude ?: return null
        val b = longitude ?: return null
        return a to b
    }

    /** Looks up the address after the coordinates change, once the typing has stopped. */
    suspend fun fillWords(lookUp: suspend (Double, Double) -> ResolvedAddress?) {
        looking = false
        val at = here() ?: return
        if (at == wordsFor) return
        looking = true
        found = null
        delay(TYPING_PAUSE_MS)
        val answer = lookUp(at.first, at.second)
        if (title.isBlank() || title == filled?.title) title = answer?.title.orEmpty().take(MAX_TITLE)
        if (address.isBlank() || address == filled?.fullAddress) address = answer?.fullAddress.orEmpty().take(MAX_ADDRESS)
        filled = answer
        found = answer
        wordsFor = at
        looking = false
    }

    // Words still being looked up belong to the place before this one, so they aren't used.
    val titleToUse: String get() = if (looking && title == filled?.title) "" else title.trim()
    val addressToUse: String get() = if (looking && address == filled?.fullAddress) "" else address.trim()

    fun toSaved(id: Long, name: String) =
        SavedPlace(id, name.trim().take(SavedPlace.MAX_NAME), titleToUse, addressToUse, latitude, longitude, found?.countryCode)

    companion object {
        const val MAX_TITLE = 120
        const val MAX_ADDRESS = 300
        private const val TYPING_PAUSE_MS = 700L

        fun of(place: SavedPlace) = AddressForm().apply { use(place) }
    }
}

/** A coordinate without an exponent or a long tail of digits. */
internal fun plainNumber(value: Double): String =
    String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
