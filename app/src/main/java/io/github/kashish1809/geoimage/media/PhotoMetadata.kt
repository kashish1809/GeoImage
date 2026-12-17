package io.github.kashish1809.geoimage.media

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import java.io.InputStream
import java.util.Calendar
import java.util.SimpleTimeZone
import java.util.TimeZone

/** What a picked photo's EXIF says about where and when it was taken. */
data class PhotoMetadata(
    val latitude: Double?,
    val longitude: Double?,
    /** When it was taken, in ms since 1970, or null when the photo does not say. */
    val takenAt: Long?,
    /** The photo's own UTC offset in minutes, when it records one. */
    val offsetMinutes: Int?,
    val orientation: Int,
)

object PhotoMetadataReader {

    fun read(context: Context, uri: Uri): PhotoMetadata {
        val exif = openOriginal(context, uri)?.use { ExifInterface(it) }
        val position = usablePosition(exif?.latLong)
        val offset = parseOffsetMinutes(
            exif?.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)
                ?: exif?.getAttribute(ExifInterface.TAG_OFFSET_TIME)
        )
        val taken = parseExifDateTime(
            exif?.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif?.getAttribute(ExifInterface.TAG_DATETIME),
            offset,
        )
        return PhotoMetadata(
            latitude = position?.first,
            longitude = position?.second,
            takenAt = taken,
            offsetMinutes = offset,
            orientation = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                ?: ExifInterface.ORIENTATION_NORMAL,
        )
    }

    /**
     * Android hides a photo's GPS from apps unless they hold "access media location" and ask for
     * the original file. Try that first and fall back to the plain stream.
     */
    private fun openOriginal(context: Context, uri: Uri): InputStream? {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.authority == MediaStore.AUTHORITY) {
            runCatching { resolver.openInputStream(MediaStore.setRequireOriginal(uri)) }.getOrNull()?.let { return it }
        }
        return runCatching { resolver.openInputStream(uri) }.getOrNull()
    }

    /**
     * The photo's position, or null when it has none. Exactly 0, 0 means the GPS was blanked out
     * or never had a fix, not a photo taken in the Gulf of Guinea.
     */
    fun usablePosition(latLong: DoubleArray?): Pair<Double, Double>? {
        if (latLong == null || latLong.size != 2) return null
        val (latitude, longitude) = latLong
        if (latitude == 0.0 && longitude == 0.0) return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return latitude to longitude
    }

    /** "+05:30" -> 330, "-04:00" -> -240. Null when missing or malformed. */
    fun parseOffsetMinutes(value: String?): Int? {
        val v = value?.trim() ?: return null
        val match = Regex("""^([+-])(\d{2}):(\d{2})$""").matchEntire(v) ?: return null
        val (sign, h, m) = match.destructured
        val minutes = h.toInt() * 60 + m.toInt()
        if (h.toInt() > 14 || m.toInt() > 59) return null
        return if (sign == "-") -minutes else minutes
    }

    /**
     * Parses EXIF "yyyy:MM:dd HH:mm:ss". The time is local to where the photo was taken, so
     * [offsetMinutes] places it in time; without it the phone's own time zone is assumed.
     */
    fun parseExifDateTime(value: String?, offsetMinutes: Int?): Long? {
        val v = value?.trim() ?: return null
        val match = Regex("""^(\d{4}):(\d{2}):(\d{2}) (\d{2}):(\d{2}):(\d{2})""").find(v) ?: return null
        val parts = match.groupValues.drop(1).map { it.toInt() }
        if (parts[0] == 0 || parts[1] !in 1..12 || parts[2] !in 1..31) return null
        val zone = if (offsetMinutes != null) {
            SimpleTimeZone(offsetMinutes * 60_000, "photo")
        } else {
            TimeZone.getDefault()
        }
        return Calendar.getInstance(zone).apply {
            clear()
            set(parts[0], parts[1] - 1, parts[2], parts[3], parts[4], parts[5])
        }.timeInMillis
    }
}
