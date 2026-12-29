package io.github.kashish1809.geoimage.media

import android.graphics.Bitmap
import android.net.Uri
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.location.ResolvedAddress
import io.github.kashish1809.geoimage.stamp.StampData
import io.github.kashish1809.geoimage.stamp.StampFormatter
import io.github.kashish1809.geoimage.stamp.StampPlacement

/** The place on a photo's stamp, as it was looked up or typed. [found] is what the lookup gave. */
data class PhotoPlace(
    val latitude: Double,
    val longitude: Double,
    val title: String = "",
    val address: String = "",
    val found: ResolvedAddress? = null,
) {
    /** True while there is no address yet, and none was looked up. */
    val needsLookup: Boolean get() = title.isBlank() && address.isBlank() && found == null

    fun toAddress() = ResolvedAddress(title.trim(), address.trim(), found?.countryCode)

    fun with(answer: ResolvedAddress) = copy(title = answer.title, address = answer.fullAddress, found = answer)
}

/**
 * A photo from the gallery being stamped by hand. Nothing is written until it is saved, and
 * [settings] is its own copy, so changing the design here leaves the camera's stamp alone.
 */
data class StampDraft(
    /** More than one when several photos without a location get the same stamp. */
    val uris: List<Uri>,
    /** The first photo, upright and small enough to show. */
    val photo: Bitmap,
    val settings: AppSettings,
    val place: PhotoPlace?,
    /** When the photo says it was taken, and its UTC offset in minutes. */
    val photoTime: Long?,
    val offsetMinutes: Int?,
    /** A date and time picked by hand, used instead of the photo's own. */
    val chosenTime: Long? = null,
    val placement: StampPlacement = StampPlacement(),
) {
    val time: Long? get() = chosenTime ?: photoTime

    fun stampData(): StampData = StampFormatter.buildForPhoto(
        settings, place?.latitude, place?.longitude, place?.toAddress(), time, offsetMinutes,
    )
}
