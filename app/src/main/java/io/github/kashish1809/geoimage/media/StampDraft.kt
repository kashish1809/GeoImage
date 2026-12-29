package io.github.kashish1809.geoimage.media

import android.graphics.Bitmap
import android.net.Uri
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.location.ResolvedAddress
import io.github.kashish1809.geoimage.stamp.StampData
import io.github.kashish1809.geoimage.stamp.StampFormatter
import io.github.kashish1809.geoimage.stamp.StampPlacement
import kotlin.math.abs

/**
 * The place on a photo's stamp, as it was looked up or typed. [found] is what the lookup gave. The
 * coordinates are null when only an address was given.
 */
data class PhotoPlace(
    val latitude: Double?,
    val longitude: Double?,
    val title: String = "",
    val address: String = "",
    val found: ResolvedAddress? = null,
) {
    /** True while there is no address yet, and none was looked up. */
    val needsLookup: Boolean get() = latitude != null && longitude != null && title.isBlank() && address.isBlank() && found == null

    fun toAddress() = ResolvedAddress(title.trim(), address.trim(), found?.countryCode)

    fun with(answer: ResolvedAddress) = copy(title = answer.title, address = answer.fullAddress, found = answer)

    /** True when a person gave this place: it isn't where [own], the photo's own place, says it was taken. */
    fun differsFrom(own: PhotoPlace?): Boolean {
        fun far(a: Double?, b: Double?) = if (a == null || b == null) a != b else abs(a - b) > SAME_SPOT
        if (own == null || far(latitude, own.latitude) || far(longitude, own.longitude)) return true
        // The same spot with other words than the photo came with, or than were looked up for it.
        val plain = title == found?.title.orEmpty() && address == found?.fullAddress.orEmpty()
        return !plain && (title != own.title || address != own.address)
    }

    private companion object {
        /** About a metre, more than what is lost when coordinates are shown with six decimals. */
        const val SAME_SPOT = 0.00001
    }
}

/**
 * A photo from the gallery being stamped by hand. Nothing is written until it is saved, and
 * [settings] is its own copy, so changing the design here leaves the camera's stamp alone.
 */
data class StampDraft(
    /** More than one when several photos get the same address. */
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
    /** Where the photo itself says it was taken, or null when it doesn't or there are several photos. */
    val ownPlace: PhotoPlace? = null,
    /** True when [ownPlace] was itself given by a person earlier. */
    val ownByHand: Boolean = false,
    /** The photo from before it was stamped, to put the new stamp on instead. */
    val clean: Uri? = null,
    /** True for a photo that already carries a GeoImage stamp, with no copy from before it. */
    val stampedBefore: Boolean = false,
) {
    /** True when a person gave the place on the stamp. */
    val byHand: Boolean get() = place != null && (ownByHand || place.differsFrom(ownPlace))

    /** The settings as drawn: an address without coordinates has no map. */
    val drawn: AppSettings get() = if (place != null && place.latitude == null) settings.copy(showMap = false) else settings

    val time: Long? get() = chosenTime ?: photoTime

    fun stampData(): StampData = StampFormatter.buildForPhoto(
        settings, place?.latitude, place?.longitude, place?.toAddress(), time, offsetMinutes,
    )
}
