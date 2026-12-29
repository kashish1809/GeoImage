package io.github.kashish1809.geoimage.media

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType

/**
 * Finds the photos and videos already in GeoImage's own folders, such as those saved before the app
 * was reinstalled, so they can go back on the capture list.
 *
 * After a reinstall Android no longer counts those files as GeoImage's, so reading them needs the
 * "photos and videos" permission. Without it the folders look empty to the app.
 */
object FolderImport {

    /**
     * The permissions to ask for. Android 14 also lets the person allow only some photos. From Android 10,
     * reading where a photo was taken needs "media location" too, or Android hides the GPS.
     */
    fun permissions(): Array<String> {
        val read = readPermissions()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) read + Manifest.permission.ACCESS_MEDIA_LOCATION else read
    }

    /** Just the permissions to read photos and videos, asked on their own before media location. */
    fun readPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    /** True on Android 14 and newer when the person allowed only some photos, so there may be more to add. */
    fun hasOnlyPartAccess(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED

    /** The copy without the stamp that "Keep a copy without the stamp" saves next to each photo. It isn't a capture of its own. */
    fun isUnstampedCopy(fileName: String?): Boolean =
        fileName.orEmpty().substringBeforeLast('.').endsWith("_original", ignoreCase = true)

    /** True when GeoImage may read photos it didn't save itself, all of them or the ones the person picked. */
    fun hasAccess(context: Context): Boolean {
        fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                granted(Manifest.permission.READ_MEDIA_IMAGES) ||
                    granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> granted(Manifest.permission.READ_MEDIA_IMAGES)
            else -> granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    /** One file found in a GeoImage folder. */
    data class Found(val mediaId: Long, val uri: Uri, val type: MediaType, val dateTaken: Long?, val dateAdded: Long)

    /** Every photo and video in Pictures/<folder> and Movies/<folder> for each folder name given. */
    fun find(context: Context, folders: Collection<String>): List<Found> {
        val names = folders.map { it.trim().trim('/') }.filter { it.isNotEmpty() }.distinct()
        if (names.isEmpty()) return emptyList()
        return query(context, MediaType.PHOTO, Environment.DIRECTORY_PICTURES, names) +
            query(context, MediaType.VIDEO, Environment.DIRECTORY_MOVIES, names)
    }

    private fun query(context: Context, type: MediaType, root: String, folders: List<String>): List<Found> {
        val collection = when {
            type == MediaType.VIDEO && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            type == MediaType.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            else -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val (selection, args) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android keeps the folder with a slash at the end, like "Pictures/GeoImage/".
            val paths = folders.flatMap { listOf("$root/$it/", "$root/$it") }
            "${MediaStore.MediaColumns.RELATIVE_PATH} IN (${paths.joinToString { "?" }})" to paths.toTypedArray()
        } else {
            @Suppress("DEPRECATION")
            val column = MediaStore.MediaColumns.DATA
            // An underscore in a folder name would otherwise stand for any letter.
            folders.joinToString(" OR ") { "$column LIKE ? ESCAPE '\\'" } to
                folders.map { "%/$root/${it.replace("_", "\\_")}/%" }.toTypedArray()
        }
        val taken = if (type == MediaType.VIDEO) MediaStore.Video.VideoColumns.DATE_TAKEN else MediaStore.Images.ImageColumns.DATE_TAKEN
        val projection = arrayOf(MediaStore.MediaColumns._ID, taken, MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.DISPLAY_NAME)
        val found = ArrayList<Found>()
        runCatching {
            context.contentResolver.query(collection, projection, selection, args, null)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val takenCol = c.getColumnIndexOrThrow(taken)
                val addedCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                while (c.moveToNext()) {
                    if (isUnstampedCopy(c.getString(nameCol))) continue
                    val id = c.getLong(idCol)
                    found += Found(
                        mediaId = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        type = type,
                        dateTaken = if (c.isNull(takenCol)) null else c.getLong(takenCol).takeIf { it > 0 },
                        dateAdded = c.getLong(addedCol) * 1000L,
                    )
                }
            }
        }
        return found
    }

    /**
     * Which of these MediaStore numbers still have a file, or null when Android couldn't be asked.
     * Asked in groups, since a query has a limit on how many values it takes.
     */
    fun existingIds(context: Context, ids: Collection<Long>): Set<Long>? {
        val files = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }
        val present = HashSet<Long>()
        return try {
            for (group in ids.distinct().chunked(400)) {
                val selection = "${MediaStore.MediaColumns._ID} IN (${group.joinToString { "?" }})"
                val cursor = context.contentResolver.query(
                    files, arrayOf(MediaStore.MediaColumns._ID), selection, group.map { it.toString() }.toTypedArray(), null,
                ) ?: return null
                cursor.use { c -> while (c.moveToNext()) present += c.getLong(0) }
            }
            present
        } catch (e: Exception) {
            null
        }
    }

    /** Builds a capture from what the file itself says: where and when it was taken, the place and the note. */
    fun toRecord(context: Context, found: Found): CaptureRecord = when (found.type) {
        MediaType.PHOTO -> photoRecord(context, found)
        MediaType.VIDEO -> videoRecord(context, found)
    }

    private fun photoRecord(context: Context, found: Found): CaptureRecord {
        val meta = runCatching { PhotoMetadataReader.read(context, found.uri) }.getOrNull()
        val exif = runCatching {
            context.contentResolver.openInputStream(found.uri)?.use { ExifInterface(it) }
        }.getOrNull()
        // Newer photos carry their words in full. Older ones only have the two ordinary fields.
        val words = PlaceTextXmp.decode(exif?.getAttribute(ExifInterface.TAG_XMP))
        val (title, address) = if (words != null) words.title to words.address else
            splitDescription(exif?.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION).orEmpty())
        val time = meta?.takenAt ?: found.dateTaken ?: found.dateAdded
        return CaptureRecord(
            id = time,
            uri = found.uri.toString(),
            type = MediaType.PHOTO,
            timestamp = time,
            latitude = meta?.latitude,
            longitude = meta?.longitude,
            title = title,
            address = address,
            note = words?.note ?: exif?.getAttribute(ExifInterface.TAG_USER_COMMENT).orEmpty().trim(),
            byHand = words?.byHand == true,
        )
    }

    private fun videoRecord(context: Context, found: Found): CaptureRecord {
        val position = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                val source = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    runCatching { MediaStore.setRequireOriginal(found.uri) }.getOrDefault(found.uri)
                } else {
                    found.uri
                }
                retriever.setDataSource(context, source)
                parseIso6709(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION))
            } finally {
                retriever.release()
            }
        }.getOrNull()
        val time = found.dateTaken ?: found.dateAdded
        return CaptureRecord(
            id = time,
            uri = found.uri.toString(),
            type = MediaType.VIDEO,
            timestamp = time,
            latitude = position?.first,
            longitude = position?.second,
            title = "",
            address = "",
            note = "",
        )
    }

    /**
     * GeoImage writes the place and the address into the photo as one line, "Place, street, town".
     * The place is usually "City, State, Country" and the address ends with the same country, so the
     * title runs up to the first mention of it. Otherwise the first part is the title.
     */
    fun splitDescription(description: String): Pair<String, String> {
        val text = description.trim()
        if (text.isEmpty()) return "" to ""
        val parts = text.split(", ").map { it.trim() }
        val country = parts.dropLast(1).indexOf(parts.last())
        val titleParts = if (country >= 0) country + 1 else 1
        return parts.take(titleParts).joinToString(", ") to parts.drop(titleParts).joinToString(", ")
    }

    /** Reads a video's position, written like "+12.9716+077.5946/" or "+12.97-077.59+920.0/". */
    fun parseIso6709(value: String?): Pair<Double, Double>? {
        val match = Regex("""([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""").find(value ?: return null) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0 || (lat == 0.0 && lon == 0.0)) return null
        return lat to lon
    }
}
