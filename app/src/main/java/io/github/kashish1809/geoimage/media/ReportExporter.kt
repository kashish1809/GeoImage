package io.github.kashish1809.geoimage.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports the capture log as CSV (spreadsheets), KML (Google Earth / maps), KMZ (Google Earth with
 * the photos inside) or a zip of every photo and video.
 */
object ReportExporter {
    /** Tells Excel the file is UTF-8, so addresses in other scripts aren't garbled. */
    private const val UTF8_MARK = "\uFEFF"

    suspend fun exportCsv(context: Context, records: List<CaptureRecord>): File = withContext(Dispatchers.IO) {
        write(context, "geoimage_report_${MediaSaver.fileStamp(System.currentTimeMillis())}.csv", buildCsv(records))
    }

    internal fun buildCsv(records: List<CaptureRecord>): String {
        val iso = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder(UTF8_MARK + "type,date_time,latitude,longitude,place,address,note,file,address_by_hand\n")
        records.sortedBy { it.timestamp }.forEach { r ->
            sb.append(
                listOf(
                    r.type.name.lowercase(Locale.US),
                    iso.format(Date(r.timestamp)),
                    r.latitude?.let { String.format(Locale.US, "%.6f", it) } ?: "",
                    r.longitude?.let { String.format(Locale.US, "%.6f", it) } ?: "",
                    plainText(r.title),
                    plainText(r.address),
                    plainText(r.note),
                    r.uri,
                    if (r.byHand) "yes" else "",
                ).joinToString(",") { csv(it) }
            ).append('\n')
        }
        return sb.toString()
    }

    suspend fun exportKml(context: Context, records: List<CaptureRecord>): File = withContext(Dispatchers.IO) {
        write(context, "geoimage_report_${MediaSaver.fileStamp(System.currentTimeMillis())}.kml", buildKml(records))
    }

    internal fun buildKml(records: List<CaptureRecord>): String {
        // Include the UTC offset: without one, map apps can read the time as UTC.
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append("""<kml xmlns="http://www.opengis.net/kml/2.2"><Document><name>GeoImage captures</name>""").append('\n')
        records.filter { it.latitude != null && it.longitude != null }.sortedBy { it.timestamp }.forEach { r ->
            sb.append("<Placemark><name>").append(xml(r.placeLabel)).append("</name>")
            sb.append("<description>").append(xml(listOf(r.address, r.note).filter { it.isNotBlank() }.joinToString("\n")))
            sb.append("</description><TimeStamp><when>").append(iso.format(Date(r.timestamp))).append("</when></TimeStamp>")
            sb.append("<Point><coordinates>")
                .append(String.format(Locale.US, "%.6f,%.6f,0", r.longitude, r.latitude))
                .append("</coordinates></Point></Placemark>\n")
        }
        sb.append("</Document></kml>\n")
        return sb.toString()
    }

    /**
     * Writes a zip of every capture's photo or video, plus captures.csv with the log. Captures whose
     * file was deleted or can no longer be read are left out. [onProgress] is told how many files
     * are done out of how many, and may be called from a background thread.
     */
    suspend fun exportZip(
        context: Context,
        records: List<CaptureRecord>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        val file = newExportFile(context, "geoimage_captures_${MediaSaver.fileStamp(System.currentTimeMillis())}.zip")
        val sorted = records.sortedBy { it.timestamp }
        try {
            zipStream(file).use { zip ->
                val used = mutableSetOf("captures.csv")
                onProgress(0, sorted.size)
                sorted.forEachIndexed { index, r ->
                    ensureActive()
                    openCapture(context, r)?.use { input ->
                        val name = uniqueName(safeFileName(displayName(context, r) ?: defaultName(r), defaultName(r)), used)
                        zip.putNextEntry(ZipEntry(name).apply { time = r.timestamp })
                        input.copyTo(zip, COPY_BUFFER)
                        zip.closeEntry()
                    }
                    onProgress(index + 1, sorted.size)
                }
                zip.putNextEntry(ZipEntry("captures.csv"))
                zip.write(buildCsv(records).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        } catch (t: Throwable) {
            file.delete()
            throw t
        }
        file
    }

    /**
     * Writes a KMZ for Google Earth: doc.kml with a placemark for every capture that has a location,
     * and the photos in a files/ folder, shown in each placemark's description. Videos get a
     * placemark without the file, since they would make the KMZ very large.
     */
    suspend fun exportKmz(
        context: Context,
        records: List<CaptureRecord>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        val file = newExportFile(context, "geoimage_captures_${MediaSaver.fileStamp(System.currentTimeMillis())}.kmz")
        val located = records.filter { it.latitude != null && it.longitude != null }.sortedBy { it.timestamp }
        val photos = located.filter { it.type == MediaType.PHOTO }
        try {
            // Find which photos still open first, so doc.kml can be the first entry and only point at
            // files that are really in the KMZ.
            val used = mutableSetOf<String>()
            val names = LinkedHashMap<Long, String>()
            photos.forEach { r ->
                ensureActive()
                val readable = openCapture(context, r)?.use { true } ?: false
                if (readable) {
                    names[r.id] = uniqueName(kmzImageName(displayName(context, r) ?: defaultName(r), defaultName(r)), used)
                }
            }
            zipStream(file).use { zip ->
                // doc.kml goes first, since some readers only look at the first entry.
                zip.putNextEntry(ZipEntry("doc.kml"))
                zip.write(buildKmzKml(located, names, TimeZone.getDefault()).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                val pending = photos.mapNotNull { r -> names[r.id]?.let { r to it } }
                onProgress(0, pending.size)
                pending.forEachIndexed { index, (r, name) ->
                    ensureActive()
                    // A photo deleted in the moments since the check above just shows no picture.
                    openCapture(context, r)?.use { input ->
                        zip.putNextEntry(ZipEntry("files/$name").apply { time = r.timestamp })
                        input.copyTo(zip, COPY_BUFFER)
                        zip.closeEntry()
                    }
                    onProgress(index + 1, pending.size)
                }
            }
        } catch (t: Throwable) {
            file.delete()
            throw t
        }
        file
    }

    /**
     * Builds the doc.kml inside a KMZ. Photos named in [imageNames] (capture id to file name in the
     * files/ folder) are shown in their placemark's description; times are written in [zone].
     */
    internal fun buildKmzKml(records: List<CaptureRecord>, imageNames: Map<Long, String>, zone: TimeZone): String {
        // Include the UTC offset: without one, map apps can read the time as UTC.
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply { timeZone = zone }
        val readable = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.US).apply { timeZone = zone }
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append("""<kml xmlns="http://www.opengis.net/kml/2.2"><Document><name>GeoImage captures</name>""").append('\n')
        records.filter { it.latitude != null && it.longitude != null }.sortedBy { it.timestamp }.forEach { r ->
            // The description is HTML inside CDATA. User text is escaped, so it can't hold "]]>".
            val html = StringBuilder()
            imageNames[r.id]?.takeIf { r.type == MediaType.PHOTO }?.let {
                html.append("<img src=\"files/").append(xml(it)).append("\" width=\"400\"/><br/>")
            }
            html.append("<b>").append(xml(r.placeLabel)).append("</b>")
            if (r.address.isNotBlank()) html.append("<br/>").append(xml(r.address))
            html.append("<br/>").append(if (r.type == MediaType.VIDEO) "Video" else "Photo")
                .append(" · ").append(xml(readable.format(Date(r.timestamp))))
            html.append("<br/>").append(String.format(Locale.US, "%.6f, %.6f", r.latitude, r.longitude))
            if (r.note.isNotBlank()) html.append("<br/>").append(xml(r.note).replace("\n", "<br/>"))

            sb.append("<Placemark><name>").append(xml(r.placeLabel)).append("</name>")
            sb.append("<description><![CDATA[").append(html).append("]]></description>")
            sb.append("<TimeStamp><when>").append(iso.format(Date(r.timestamp))).append("</when></TimeStamp>")
            sb.append("<Point><coordinates>")
                .append(String.format(Locale.US, "%.6f,%.6f,0", r.longitude, r.latitude))
                .append("</coordinates></Point></Placemark>\n")
        }
        sb.append("</Document></kml>\n")
        return sb.toString()
    }

    /** Returns [name], or the same name with _2, _3 … before the extension if it is already in [used]. */
    internal fun uniqueName(name: String, used: MutableSet<String>): String {
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        val base = name.substring(0, dot)
        val ext = name.substring(dot)
        var candidate = name
        var n = 2
        while (!used.add(candidate.lowercase(Locale.ROOT))) candidate = "${base}_${n++}$ext"
        return candidate
    }

    /** Makes a display name safe as a zip entry: no folders or characters other systems refuse. */
    internal fun safeFileName(name: String, fallback: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trimStart('.').take(120)
        return cleaned.ifBlank { fallback }
    }

    /** A photo's name inside a KMZ: plain letters, digits, dots, dashes and underscores, ending in an image extension. */
    internal fun kmzImageName(name: String, fallback: String): String {
        var cleaned = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trimStart('.').take(120)
        if (cleaned.isBlank()) cleaned = fallback
        val lower = cleaned.lowercase(Locale.ROOT)
        if (listOf(".jpg", ".jpeg", ".png", ".webp").none { lower.endsWith(it) }) cleaned += ".jpg"
        return cleaned
    }

    private fun defaultName(r: CaptureRecord): String =
        "GeoImage_${r.id}" + if (r.type == MediaType.VIDEO) ".mp4" else ".jpg"

    /** The file's name as the system shows it, or null if it can't be read. */
    private fun displayName(context: Context, r: CaptureRecord): String? = try {
        context.contentResolver.query(Uri.parse(r.uri), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }

    /** Opens a capture's file, or returns null if it was deleted or access to it was lost. */
    private fun openCapture(context: Context, r: CaptureRecord): InputStream? = try {
        context.contentResolver.openInputStream(Uri.parse(r.uri))
    } catch (e: FileNotFoundException) {
        null
    } catch (e: SecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    /** Photos and videos are already compressed, so the fastest level saves time and loses little. */
    private fun zipStream(file: File) =
        ZipOutputStream(BufferedOutputStream(FileOutputStream(file), COPY_BUFFER)).apply { setLevel(Deflater.BEST_SPEED) }

    private const val COPY_BUFFER = 64 * 1024

    private fun write(context: Context, name: String, content: String): File =
        newExportFile(context, name).apply { writeText(content) }

    /** A file in cacheDir/exports (shared through the FileProvider), after clearing old exports. */
    private fun newExportFile(context: Context, name: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        clearOldExports(dir)
        return File(dir, name)
    }

    /**
     * Removes exports older than an hour. Newer ones stay, because the app they were shared to may
     * still be reading them when the next export is made.
     */
    fun clearOldExports(dir: File, now: Long = System.currentTimeMillis()) {
        dir.listFiles()?.forEach { if (now - it.lastModified() > EXPORT_KEEP_MS) it.delete() }
    }

    private const val EXPORT_KEEP_MS = 60 * 60 * 1000L

    /** Text starting with = + - or @ would run as a formula in a spreadsheet, so mark it as text. */
    private fun plainText(value: String): String = if (value.firstOrNull() in listOf('=', '+', '-', '@')) "'$value" else value

    private fun csv(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + value.replace("\"", "\"\"") + "\"" else value

    private fun xml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
