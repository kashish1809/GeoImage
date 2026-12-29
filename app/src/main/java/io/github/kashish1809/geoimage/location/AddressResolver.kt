package io.github.kashish1809.geoimage.location

import android.content.Context
import io.github.kashish1809.geoimage.map.GoogleUsage
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedAddress(
    /** "City, State, Country" */
    val title: String,
    /** Full street address, without a leading plus code. */
    val fullAddress: String,
    val countryCode: String?,
)

/** A place found by its name. */
data class FoundPlace(
    val latitude: Double,
    val longitude: Double,
    val address: ResolvedAddress,
    /** A name the address doesn't hold, such as a landmark's. */
    val label: String = "",
) {
    /** The landmark, or the first part of the address, usually the place itself. */
    val name: String get() = label.ifBlank { address.fullAddress.substringBefore(',') }.ifBlank { address.title }

    /** The rest of the address, without what [name] already says. */
    val detail: String get() = if (label.isBlank()) address.fullAddress.substringAfter(',', "").trim() else address.fullAddress
}

/**
 * Reverse geocoding with Android's built-in Geocoder (no API key needed), or with Google's
 * Geocoding API when the user has picked Google Maps and entered their own key.
 */
class AddressResolver(context: Context) {
    private val appContext = context.applicationContext
    private val usage = GoogleUsage.get(context)
    private val plusCodePrefix =
        Regex("^[23456789CFGHJMPQRVWX]{2,8}\\+[23456789CFGHJMPQRVWX]{0,3},?\\s*", RegexOption.IGNORE_CASE)

    // Recent answers, so photos stamped in a batch at one place, or the camera coming back to a
    // spot, don't look the same address up again. Places about 11 m apart share an entry.
    private val recent = object : LinkedHashMap<String, ResolvedAddress>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ResolvedAddress>?) = size > CACHE_SIZE
    }

    suspend fun resolve(latitude: Double, longitude: Double, googleKey: String? = null): ResolvedAddress? {
        // The geocoder throws on coordinates that can't exist, which a damaged photo can contain.
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        val cacheKey = String.format(Locale.US, "%.4f,%.4f,%s", latitude, longitude, if (googleKey.isNullOrBlank()) "" else "g")
        synchronized(recent) { recent[cacheKey] }?.let { return it }
        return lookUp(latitude, longitude, googleKey)?.also { found -> synchronized(recent) { recent[cacheKey] = found } }
    }

    private suspend fun lookUp(latitude: Double, longitude: Double, googleKey: String?): ResolvedAddress? {
        if (!googleKey.isNullOrBlank()) {
            // If Google can't answer (no network, key refused), the phone's own lookup still can.
            fromGoogle(googleKey, latitude, longitude)?.let { return it }
        }
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(appContext, Locale.getDefault())
        val address = withTimeoutOrNull(10_000L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                resolveAsync(geocoder, latitude, longitude)
            } else {
                resolveBlocking(geocoder, latitude, longitude)
            }
        } ?: return null
        return toResolved(address)
    }

    /** Places called [text], best first. Empty when there are none, null when nobody could be asked. */
    suspend fun search(text: String, googleKey: String? = null): List<FoundPlace>? {
        if (!googleKey.isNullOrBlank()) {
            askGoogle(googleKey, "address=" + URLEncoder.encode(text, "UTF-8"))?.let { body ->
                if (googleStatus(body).first in ANSWERED) return runCatching { parseGooglePlaces(body) }.getOrDefault(emptyList())
            }
        }
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(appContext, Locale.getDefault())
        val answers = withTimeoutOrNull(10_000L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) searchAsync(geocoder, text) else searchBlocking(geocoder, text)
        } ?: return null
        return answers.filter { it.hasLatitude() && it.hasLongitude() }
            .map { FoundPlace(it.latitude, it.longitude, toResolved(it), landmark(it)) }
            .filter { it.name.isNotBlank() }
            .distinctBy { it.address.fullAddress }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun searchAsync(geocoder: Geocoder, text: String): List<Address>? =
        suspendCancellableCoroutine { cont ->
            geocoder.getFromLocationName(text, MAX_FOUND, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    if (cont.isActive) cont.resume(addresses)
                }

                override fun onError(errorMessage: String?) {
                    if (cont.isActive) cont.resume(null)
                }
            })
        }

    private suspend fun searchBlocking(geocoder: Geocoder, text: String): List<Address>? =
        withContext(Dispatchers.IO) {
            try {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(text, MAX_FOUND).orEmpty()
            } catch (e: Exception) {
                null
            }
        }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun resolveAsync(geocoder: Geocoder, lat: Double, lng: Double): Address? =
        suspendCancellableCoroutine { cont ->
            geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                }

                override fun onError(errorMessage: String?) {
                    if (cont.isActive) cont.resume(null)
                }
            })
        }

    private suspend fun resolveBlocking(geocoder: Geocoder, lat: Double, lng: Double): Address? =
        withContext(Dispatchers.IO) {
            try {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
            } catch (e: Exception) {
                null
            }
        }

    /** Null when Google accepts [key] for addresses; otherwise what is wrong, in a sentence. */
    suspend fun checkGoogleKey(key: String): String? {
        val body = askGoogle(key, latLng(28.6139, 77.2090)) ?: return "Maps work, but the address check couldn't reach Google. Try again."
        val (status, message) = googleStatus(body)
        if (status in ANSWERED) return null
        return "Maps work, but addresses don't. Turn on the Geocoding API for this key. Google said: ${message.ifBlank { status }}"
    }

    private suspend fun fromGoogle(key: String, lat: Double, lng: Double): ResolvedAddress? = runCatching {
        parseGoogle(askGoogle(key, latLng(lat, lng)) ?: return null)
            ?.let { it.copy(fullAddress = it.fullAddress.replace(plusCodePrefix, "").trim()) }
    }.getOrNull()

    private fun latLng(lat: Double, lng: Double) = "latlng=" + String.format(Locale.US, "%.6f,%.6f", lat, lng)

    /** Google's answer for one lookup, by position or by name in [question], or null when there was none. */
    private suspend fun askGoogle(key: String, question: String): String? =
        withContext(Dispatchers.IO) {
            val url = "https://maps.googleapis.com/maps/api/geocode/json" +
                "?" + question +
                "&language=" + URLEncoder.encode(Locale.getDefault().toLanguageTag(), "UTF-8") +
                "&key=" + URLEncoder.encode(key.trim(), "UTF-8")
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
            }
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                val body = connection.inputStream.use { it.readBytes().decodeToString() }
                // Google also says "OK" at this level when it refuses, for example without the Geocoding API.
                if (googleStatus(body).first in ANSWERED) usage.countAddress()
                body
            } catch (e: Exception) {
                null
            } finally {
                connection.disconnect()
            }
        }

    /** The place's own name when the address doesn't say it, but not a house number or a plus code. */
    private fun landmark(a: Address): String {
        val name = a.featureName?.trim().orEmpty()
        val address = (0..a.maxAddressLineIndex).mapNotNull { a.getAddressLine(it) }.joinToString(", ")
        return name.takeIf { n -> n.length > 3 && '+' !in n && n.none(Char::isDigit) && !address.contains(n, ignoreCase = true) }.orEmpty()
    }

    private fun toResolved(a: Address): ResolvedAddress {
        val city = a.locality ?: a.subAdminArea ?: a.subLocality
        val title = listOfNotNull(city, a.adminArea, a.countryName)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
        val lines = (0..a.maxAddressLineIndex).mapNotNull { a.getAddressLine(it) }
        val full = lines.joinToString(", ").replace(plusCodePrefix, "").trim()
        return ResolvedAddress(
            title = title.ifBlank { a.featureName ?: "" },
            fullAddress = full,
            countryCode = a.countryCode,
        )
    }
}

/**
 * Reads the first street-level result from a Geocoding API answer. Results that are only a plus
 * code are skipped, since the stamp shows its own plus code.
 */
internal fun parseGoogle(json: String): ResolvedAddress? {
    val root = JSONObject(json)
    if (root.optString("status") != "OK") return null
    val results = root.optJSONArray("results") ?: return null
    for (i in 0 until results.length()) {
        val result = results.getJSONObject(i)
        val types = result.optJSONArray("types")
        val typeList = (0 until (types?.length() ?: 0)).map { types!!.getString(it) }
        if ("plus_code" in typeList) continue
        return readGoogleResult(result) ?: continue
    }
    return null
}

/** Every place in a Geocoding API answer to a search by name. */
internal fun parseGooglePlaces(json: String): List<FoundPlace> {
    val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
    return (0 until results.length()).mapNotNull { i ->
        val result = results.getJSONObject(i)
        val at = result.optJSONObject("geometry")?.optJSONObject("location") ?: return@mapNotNull null
        readGoogleResult(result)?.let { FoundPlace(at.getDouble("lat"), at.getDouble("lng"), it) }
    }.take(MAX_FOUND)
}

private fun readGoogleResult(result: JSONObject): ResolvedAddress? {
    val parts = result.optJSONArray("address_components") ?: return null
    var city: String? = null
    var district: String? = null
    var area: String? = null
    var state: String? = null
    var country: String? = null
    var countryCode: String? = null
    for (j in 0 until parts.length()) {
        val part = parts.getJSONObject(j)
        val kinds = part.optJSONArray("types") ?: continue
        val kindList = (0 until kinds.length()).map { kinds.getString(it) }
        val long = part.optString("long_name").takeIf { it.isNotBlank() }
        when {
            "locality" in kindList -> city = city ?: long
            "administrative_area_level_2" in kindList -> district = district ?: long
            "sublocality" in kindList || "sublocality_level_1" in kindList -> area = area ?: long
            "administrative_area_level_1" in kindList -> state = state ?: long
            "country" in kindList -> {
                country = long
                countryCode = part.optString("short_name").takeIf { it.isNotBlank() }
            }
        }
    }
    val title = listOfNotNull(city ?: district ?: area, state, country)
        .distinct()
        .joinToString(", ")
    val full = result.optString("formatted_address")
    if (title.isBlank() && full.isBlank()) return null
    return ResolvedAddress(title = title.ifBlank { full }, fullAddress = full, countryCode = countryCode)
}

/** Google's status word for a lookup, and its explanation when it gave one. */
internal fun googleStatus(json: String): Pair<String, String> = runCatching {
    val root = JSONObject(json)
    root.optString("status") to root.optString("error_message")
}.getOrDefault("" to "")

/** The answers that count as a lookup, even when there is no address at that spot. */
private val ANSWERED = setOf("OK", "ZERO_RESULTS")

/** The most places a search by name shows. */
private const val MAX_FOUND = 5

/** How many recent addresses [AddressResolver] remembers. */
private const val CACHE_SIZE = 32
