package io.github.kashish1809.geoimage.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.location.Location
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.OutputOptions
import androidx.exifinterface.media.ExifInterface
import io.github.kashish1809.geoimage.stamp.StampFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

/** Location and text written into a file's metadata. */
data class GeoTag(
    val latitude: Double?,
    val longitude: Double?,
    val altitude: Double?,
    val description: String,
    val note: String,
    /** Direction the camera faced, degrees from magnetic north. */
    val heading: Float? = null,
    /** The same words as [description] and [note], kept apart and in any language. */
    val place: PlaceText? = null,
)

/** Saves photos and videos to the shared Pictures / Movies folders. */
object MediaSaver {

    fun fileStamp(time: Long): String = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(time))

    /** Writes [bitmap] as JPEG with EXIF GPS + date into Pictures/[folder]. */
    suspend fun savePhoto(
        context: Context,
        bitmap: Bitmap,
        folder: String,
        displayName: String,
        geo: GeoTag?,
        timestamp: Long?,
        jpegQuality: Int = 95,
        takenHere: Boolean = true,
    ): Uri = withContext(Dispatchers.IO) {
        val tmp = File(context.cacheDir, "pending_${System.nanoTime()}.jpg")
        try {
            FileOutputStream(tmp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(50, 100), it) }
            writeExif(tmp, geo, timestamp, takenHere)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                insertWithMediaStore(context, tmp, folder, displayName, timestamp)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), folder)
                dir.mkdirs()
                val target = File(dir, displayName)
                try {
                    tmp.copyTo(target, overwrite = true)
                } catch (e: Exception) {
                    // Half a photo would show up as a broken one in the gallery.
                    target.delete()
                    throw e
                }
                scanFile(context, target, "image/jpeg")
            }
        } finally {
            tmp.delete()
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun insertWithMediaStore(context: Context, file: File, folder: String, name: String, timestamp: Long?): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (timestamp != null) put(MediaStore.Images.ImageColumns.DATE_TAKEN, timestamp)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$folder")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: error("Could not create the photo in the gallery")
        try {
            val out = resolver.openOutputStream(uri) ?: error("Could not open the photo for writing")
            out.use { stream -> file.inputStream().use { it.copyTo(stream) } }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    private fun writeExif(file: File, geo: GeoTag?, timestamp: Long?, takenHere: Boolean) {
        val exif = ExifInterface(file.absolutePath)
        if (geo != null) {
            if (geo.latitude != null && geo.longitude != null) exif.setLatLong(geo.latitude, geo.longitude)
            geo.altitude?.let { exif.setAltitude(it) }
            geo.heading?.let {
                exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION, "${Math.round(it * 100)}/100")
                exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF, "M")
            }
            if (geo.description.isNotBlank()) exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, geo.description)
            if (geo.note.isNotBlank()) exif.setAttribute(ExifInterface.TAG_USER_COMMENT, geo.note)
            geo.place?.let { exif.setAttribute(ExifInterface.TAG_XMP, PlaceTextXmp.encode(it)) }
        }
        if (timestamp != null) {
            val dateTime = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date(timestamp))
            val offset = StampFormatter.offsetString(timestamp)
            exif.setAttribute(ExifInterface.TAG_DATETIME, dateTime)
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, dateTime)
            exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, dateTime)
            exif.setAttribute(ExifInterface.TAG_OFFSET_TIME, offset)
            exif.setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, offset)
        }
        exif.setAttribute(ExifInterface.TAG_SOFTWARE, "GeoImage")
        // A picked photo may come from another camera.
        if (takenHere) {
            exif.setAttribute(ExifInterface.TAG_MAKE, Build.MANUFACTURER)
            exif.setAttribute(ExifInterface.TAG_MODEL, Build.MODEL)
        }
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        exif.saveAttributes()
    }

    /** Output target for a video in Movies/[folder]; [location] is written into the MP4. */
    fun videoOutput(context: Context, folder: String, displayName: String, location: Location?): OutputOptions =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$folder")
            }
            val builder = MediaStoreOutputOptions.Builder(
                context.contentResolver,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            ).setContentValues(values)
            if (location != null) builder.setLocation(location)
            builder.build()
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), folder)
            dir.mkdirs()
            val builder = FileOutputOptions.Builder(File(dir, displayName))
            if (location != null) builder.setLocation(location)
            builder.build()
        }

    /** Turns a finished recording's uri into a shareable content:// uri. */
    suspend fun finalizeVideoUri(context: Context, uri: Uri): Uri =
        if (uri.scheme == "file") {
            val file = File(requireNotNull(uri.path))
            scanFile(context, file, "video/mp4")
        } else {
            uri
        }

    private suspend fun scanFile(context: Context, file: File, mime: String): Uri =
        suspendCancellableCoroutine { cont ->
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime)) { _, uri ->
                if (cont.isActive) cont.resume(uri ?: Uri.fromFile(file))
            }
        }
}
