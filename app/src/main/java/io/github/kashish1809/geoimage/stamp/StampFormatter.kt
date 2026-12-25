package io.github.kashish1809.geoimage.stamp

import io.github.kashish1809.geoimage.location.Altitude
import io.github.kashish1809.geoimage.location.GridCoordinates
import android.location.Location
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.data.CoordinateFormat
import io.github.kashish1809.geoimage.location.PlusCode
import io.github.kashish1809.geoimage.location.ResolvedAddress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.SimpleTimeZone
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

object StampFormatter {

    /**
     * Stamp text for right now. Set [forFile] when it is written into a photo, where words like
     * "Waiting for GPS" would stay for good.
     */
    fun build(
        s: AppSettings,
        location: Location?,
        address: ResolvedAddress?,
        now: Long,
        heading: Float? = null,
        forFile: Boolean = false,
        weather: String = "",
    ): StampData {
        val manual = s.manualEnabled
        val lat = if (manual && s.manualLat != null) s.manualLat else location?.latitude
        val lng = if (manual && s.manualLng != null) s.manualLng else location?.longitude
        val hasCoords = lat != null && lng != null

        val title = if (manual) {
            s.manualTitle.ifBlank { "Custom location" }
        } else {
            placeTitle(address, hasCoords, forFile)
        }
        val addressText = if (manual) s.manualAddress else address?.fullAddress.orEmpty()

        return StampData(
            title = title,
            flag = if (manual) "" else flagEmoji(address?.countryCode),
            address = addressText,
            plusCode = if (hasCoords) PlusCode.shortCode(lat!!, lng!!) else "",
            coordinates = if (hasCoords) formatCoordinates(lat!!, lng!!, s.coordinateFormat) else "",
            dateTime = formatDateTime(now, s),
            note = s.note,
            latitude = lat,
            longitude = lng,
            waitingForLocation = !hasCoords && !forFile,
            details = if (manual) "" else formatDetails(
                altitude = location?.takeIf { s.showAltitude }?.let(Altitude::metres),
                accuracyMeters = location?.takeIf { s.showAccuracy && it.hasAccuracy() }?.accuracy,
                heading = heading?.takeIf { s.showHeading },
            ),
            fields = fieldLines(s),
            weather = weather,
        )
    }

    /** The user's own stamp lines that are turned on and filled in. */
    fun fieldLines(s: AppSettings): List<String> = s.customFields.map { it.line }.filter { it.isNotBlank() }

    /** "Altitude 34 m  •  Accuracy ±5 m  •  Facing 245° SW"; parts that are null are left out. */
    fun formatDetails(altitude: Double?, accuracyMeters: Float?, heading: Float? = null): String = listOfNotNull(
        altitude?.let { String.format(Locale.US, "Altitude %d m", Math.round(it)) },
        accuracyMeters?.let { String.format(Locale.US, "Accuracy ±%d m", Math.round(it)) },
        heading?.let { formatHeading(it) },
    ).joinToString("  •  ")

    /** "Facing 245° SW". */
    fun formatHeading(degrees: Float): String {
        val d = Math.round(((degrees % 360f) + 360f) % 360f) % 360
        val points = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val point = points[Math.round(d / 45f) % 8]
        return "Facing $d° $point"
    }

    /** The place name for the log and the photo's description, or "" when it isn't known. */
    fun placeName(s: AppSettings, address: ResolvedAddress?): String =
        if (s.manualEnabled) s.manualTitle else address?.title.orEmpty()

    internal fun placeTitle(address: ResolvedAddress?, hasCoords: Boolean, forFile: Boolean): String = when {
        address != null && address.title.isNotBlank() -> address.title
        hasCoords -> if (forFile) "Address not available" else "Locating address…"
        else -> if (forFile) "Location not available" else "Waiting for GPS…"
    }

    /**
     * Stamp text for a photo taken earlier, from its own location and time. [offsetMinutes] is
     * the photo's UTC offset when it records one; otherwise the phone's time zone is used.
     */
    fun buildForPhoto(
        s: AppSettings,
        latitude: Double?,
        longitude: Double?,
        address: ResolvedAddress?,
        takenAt: Long?,
        offsetMinutes: Int?,
    ): StampData {
        val hasCoords = latitude != null && longitude != null
        val title = when {
            address != null && address.title.isNotBlank() -> address.title
            hasCoords -> "Location from photo"
            else -> "Location unknown"
        }
        return StampData(
            title = title,
            flag = flagEmoji(address?.countryCode),
            address = address?.fullAddress.orEmpty(),
            plusCode = if (hasCoords) PlusCode.shortCode(latitude!!, longitude!!) else "",
            coordinates = if (hasCoords) formatCoordinates(latitude!!, longitude!!, s.coordinateFormat) else "",
            dateTime = if (takenAt != null) formatDateTime(takenAt, s, offsetMinutes) else "",
            note = s.note,
            latitude = latitude,
            longitude = longitude,
            waitingForLocation = false,
            fields = fieldLines(s),
        )
    }

    fun formatCoordinates(lat: Double, lng: Double, format: CoordinateFormat): String = when (format) {
        CoordinateFormat.DECIMAL -> String.format(Locale.US, "Lat %.5f° Long %.5f°", lat, lng)
        CoordinateFormat.DMS -> "${dms(lat, 'N', 'S')}  ${dms(lng, 'E', 'W')}"
        // Near the poles there is no grid, so the plain numbers are shown instead.
        CoordinateFormat.UTM -> GridCoordinates.utmText(lat, lng) ?: formatCoordinates(lat, lng, CoordinateFormat.DECIMAL)
        CoordinateFormat.MGRS -> GridCoordinates.mgrs(lat, lng)?.let { "MGRS $it" } ?: formatCoordinates(lat, lng, CoordinateFormat.DECIMAL)
    }

    private fun dms(value: Double, positive: Char, negative: Char): String {
        // Round once, in tenths of a second, so 59.96" carries into the minute instead of printing as 60.0".
        val tenths = (abs(value) * 36_000).roundToLong()
        val degrees = tenths / 36_000
        val minutes = tenths / 600 % 60
        val seconds = tenths % 600 / 10.0
        val hemisphere = if (value >= 0) positive else negative
        return String.format(Locale.US, "%d°%02d'%04.1f\"%c", degrees, minutes, seconds, hemisphere)
    }

    fun formatDateTime(now: Long, s: AppSettings, offsetMinutes: Int? = null): String {
        val time = if (s.use24Hour) "HH:mm" else "hh:mm a"
        val formatter = SimpleDateFormat("EEEE, ${s.dateFormat.pattern} $time", Locale.getDefault())
        if (offsetMinutes == null) return "${formatter.format(Date(now))} ${gmtOffset(now)}"
        formatter.timeZone = SimpleTimeZone(offsetMinutes * 60_000, "photo")
        return "${formatter.format(Date(now))} GMT ${formatOffset(offsetMinutes)}"
    }

    /** e.g. "GMT +05:30" */
    fun gmtOffset(now: Long): String = "GMT ${offsetString(now)}"

    /** e.g. "+05:30" */
    fun offsetString(now: Long): String = formatOffset(TimeZone.getDefault().getOffset(now) / 60_000)

    /** 330 -> "+05:30" */
    fun formatOffset(offsetMinutes: Int): String {
        val sign = if (offsetMinutes >= 0) '+' else '-'
        val m = abs(offsetMinutes)
        return String.format(Locale.US, "%c%02d:%02d", sign, m / 60, m % 60)
    }

    fun flagEmoji(countryCode: String?): String {
        val code = countryCode?.uppercase(Locale.US) ?: return ""
        if (code.length != 2 || !code.all { it in 'A'..'Z' }) return ""
        val first = 0x1F1E6 + (code[0] - 'A')
        val second = 0x1F1E6 + (code[1] - 'A')
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }
}
