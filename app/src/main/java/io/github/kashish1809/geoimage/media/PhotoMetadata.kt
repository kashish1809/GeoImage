package io.github.kashish1809.geoimage.media

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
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
        val exif = readExif(context, uri)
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
     * Reads the photo's EXIF, trying the ways in that keep its GPS first. Android hides a photo's
     * GPS unless the app holds "access media location" and opens the original through MediaStore,
     * but the file picker hands out a document address instead, so it is turned into the
     * MediaStore address first. The first copy that has a position wins.
     */
    private fun readExif(context: Context, uri: Uri): ExifInterface? {
        var fallback: ExifInterface? = null
        for (candidate in originalsFirst(context, uri)) {
            val exif = open(context, candidate) ?: continue
            if (usablePosition(exif.latLong) != null) return exif
            if (fallback == null) fallback = exif
        }
        return fallback
    }

    private fun originalsFirst(context: Context, uri: Uri): List<Uri> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return listOf(uri)
        val media = if (uri.authority == MediaStore.AUTHORITY) {
            uri
        } else {
            // A photo picked from the phone's own images, through the file picker.
            runCatching { MediaStore.getMediaUri(context, uri) }.getOrNull()
        }
        return listOfNotNull(media?.let { MediaStore.setRequireOriginal(it) }, uri, media).distinct()
    }

    /** A file descriptor lets ExifInterface jump around the file, which HEIC photos need. */
    private fun open(context: Context, uri: Uri): ExifInterface? {
        val resolver = context.contentResolver
        runCatching { resolver.openFileDescriptor(uri, "r")?.use { ExifInterface(it.fileDescriptor) } }
            .getOrNull()?.let { return it }
        return runCatching { resolver.openInputStream(uri)?.use { ExifInterface(it) } }.getOrNull()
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
