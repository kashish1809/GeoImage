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

    suspend fun exportCsv(context: Context, records: List<CaptureRecord>): File = withContext(Dispatchers.IO) {
        val iso = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder("type,date_time,latitude,longitude,place,address,note,file\n")
        records.sortedBy { it.timestamp }.forEach { r ->
            sb.append(
                listOf(
                    r.type.name.lowercase(Locale.US),
                    iso.format(Date(r.timestamp)),
                    r.latitude?.let { String.format(Locale.US, "%.6f", it) } ?: "",
                    r.longitude?.let { String.format(Locale.US, "%.6f", it) } ?: "",
                    r.title,
                    r.address,
                    r.note,
                    r.uri,
                ).joinToString(",") { csv(it) }
            ).append('\n')
        }
        write(context, "geoimage_report_${MediaSaver.fileStamp(System.currentTimeMillis())}.csv", sb.toString())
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
        dir.listFiles()?.forEach { it.delete() }
        return File(dir, name).apply { writeText(content) }
    }

    private fun csv(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + value.replace("\"", "\"\"") + "\"" else value

    private fun xml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
