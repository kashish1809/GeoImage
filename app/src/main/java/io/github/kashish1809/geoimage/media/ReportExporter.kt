package io.github.kashish1809.geoimage.media

import android.content.Context
import io.github.kashish1809.geoimage.data.CaptureRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Exports the capture log as CSV (spreadsheets) or KML (Google Earth / maps). */
object ReportExporter {
    /** Tells Excel the file is UTF-8, so addresses in other scripts aren't garbled. */
    private const val UTF8_MARK = "\uFEFF"

    suspend fun exportCsv(context: Context, records: List<CaptureRecord>): File = withContext(Dispatchers.IO) {
        write(context, "geoimage_report_${MediaSaver.fileStamp(System.currentTimeMillis())}.csv", buildCsv(records))
    }

    internal fun buildCsv(records: List<CaptureRecord>): String {
        val iso = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder(UTF8_MARK + "type,date_time,latitude,longitude,place,address,note,file\n")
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

    private fun write(context: Context, name: String, content: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        clearOldExports(dir)
        return File(dir, name).apply { writeText(content) }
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
