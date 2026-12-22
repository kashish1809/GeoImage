package io.github.kashish1809.geoimage.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import java.io.File
import java.util.Locale

/** The most captures that can go to another app in one go. */
const val MAX_SHARED = 300

fun shareRecord(context: Context, record: CaptureRecord) {
    val mime = if (record.type == MediaType.VIDEO) "video/mp4" else "image/jpeg"
    shareUri(context, Uri.parse(record.uri), mime, "Share ${record.type.name.lowercase(Locale.US)}")
}

/** Shares several captures in one go. Photos and videos can be mixed. */
fun shareRecords(context: Context, records: List<CaptureRecord>, title: String = "Share ${records.size} captures") {
    if (records.size == 1) return shareRecord(context, records.first())
    if (records.size > MAX_SHARED) {
        // Android can't hand over a list this long, and closes the app that tries.
        Toast.makeText(
            context,
            "That's too many to send at once. Pick up to $MAX_SHARED, or use Reports, Export for one zip file.",
            Toast.LENGTH_LONG,
        ).show()
        return
    }
    val uris = ArrayList(records.map { Uri.parse(it.uri) })
    val mime = when {
        records.all { it.type == MediaType.PHOTO } -> "image/jpeg"
        records.all { it.type == MediaType.VIDEO } -> "video/mp4"
        else -> "*/*"
    }
    val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = mime
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startSafely(context, Intent.createChooser(send, title))
}

fun shareFile(context: Context, file: File, mime: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    shareUri(context, uri, mime, "Share report")
}

fun shareUri(context: Context, uri: Uri, mime: String, title: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startSafely(context, Intent.createChooser(send, title))
}

fun openVideo(context: Context, record: CaptureRecord) {
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(record.uri), "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startSafely(context, view)
}

fun openInMaps(context: Context, lat: Double, lng: Double, label: String) {
    // The label goes in brackets, so brackets inside it would cut it short.
    val name = label.replace(Regex("[()]"), " ")
    val query = Uri.encode("$lat,$lng($name)")
    startSafely(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$query")))
}

internal fun startSafely(context: Context, intent: Intent) {
    try {
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No app found to open this", Toast.LENGTH_SHORT).show()
    } catch (e: RuntimeException) {
        // Android refuses when a file was deleted in another app, or GeoImage may no longer read it.
        Toast.makeText(context, "Couldn't open this. A file may have been deleted or moved.", Toast.LENGTH_LONG).show()
    }
}
