package io.github.kashish1809.geoimage.media

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.mediaIdOf
import java.io.File

/**
 * Finds a photo as it was before GeoImage stamped it, so an address added later goes on the clean
 * photo and not over the old stamp. That is the copy "Keep a copy without the stamp" saves next to
 * the photo, or the one kept here for a photo taken while there was no location.
 */
class UnstampedCopies(private val context: Context) {
    // Android never backs this folder up, and no other app can see it.
    private val dir = File(context.noBackupFilesDir, "unstamped")

    /** Writes [raw] down before it is stamped. [keep] gives it its place once the photo is saved. */
    fun hold(raw: Bitmap, quality: Int): File? = runCatching {
        dir.mkdirs()
        val file = File(dir, "$HELD${System.nanoTime()}.jpg")
        val written = file.outputStream().use { raw.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        if (written) file else null.also { file.delete() }
    }.getOrNull()

    fun keep(held: File, record: CaptureRecord) {
        val id = mediaIdOf(record.uri)
        if (id == null || !held.renameTo(File(dir, "$id.jpg"))) held.delete()
    }

    /** The photo in [uri] without its stamp, or null when there is no such copy. */
    fun of(uri: Uri): Uri? {
        val id = mediaIdOf(uri.toString()) ?: return null
        val own = File(dir, "$id.jpg")
        return if (own.exists()) Uri.fromFile(own) else runCatching { besideIt(uri) }.getOrNull()
    }

    private fun besideIt(uri: Uri): Uri? {
        val resolver = context.contentResolver
        @Suppress("DEPRECATION")
        val where = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns.DATA
        val (name, folder) = resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, where), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) to c.getString(1) else null
        } ?: return null
        val clean = name.substringBeforeLast('.') + "_original.jpg"
        // Before Android 10 the column holds the whole path of the file, not just its folder.
        val wanted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) folder else File(File(folder).parentFile, clean).path
        val images = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        return resolver.query(
            images,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND $where = ?",
            arrayOf(clean, wanted),
            null,
        )?.use { c -> if (c.moveToFirst()) Uri.withAppendedPath(images, c.getLong(0).toString()) else null }
    }

    /** Drops the copies of photos that are no longer on the list, and the oldest when there are many. */
    fun tidy(records: List<CaptureRecord>) {
        val files = dir.listFiles().orEmpty()
        val listed = records.mapNotNullTo(HashSet()) { mediaIdOf(it.uri)?.toString() }
        val now = System.currentTimeMillis()
        val (held, kept) = files.partition { it.name.startsWith(HELD) }
        held.filter { now - it.lastModified() > HELD_MS }.forEach { it.delete() }
        val (stay, gone) = kept.partition { it.nameWithoutExtension in listed }
        // A photo saved this moment may not be in [records] yet.
        gone.filter { now - it.lastModified() > JUST_SAVED_MS }.forEach { it.delete() }
        stay.sortedByDescending { it.lastModified() }.drop(MAX_KEPT).forEach { it.delete() }
    }

    private companion object {
        const val HELD = "held_"
        const val HELD_MS = 60 * 60 * 1000L
        const val JUST_SAVED_MS = 60 * 1000L
        const val MAX_KEPT = 60
    }
}
