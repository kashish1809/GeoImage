package io.github.kashish1809.geoimage.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedAddress(
    /** "City, State, Country" */
    val title: String,
    /** Full street address, without a leading plus code. */
    val fullAddress: String,
    val countryCode: String?,
)

/** Reverse geocoding with Android's built-in Geocoder (no API key needed). */
class AddressResolver(context: Context) {
    private val appContext = context.applicationContext
    private val plusCodePrefix =
        Regex("^[23456789CFGHJMPQRVWX]{2,8}\\+[23456789CFGHJMPQRVWX]{0,3},?\\s*", RegexOption.IGNORE_CASE)

    suspend fun resolve(latitude: Double, longitude: Double): ResolvedAddress? {
        // The geocoder throws on coordinates that can't exist, which a damaged photo can contain.
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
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
