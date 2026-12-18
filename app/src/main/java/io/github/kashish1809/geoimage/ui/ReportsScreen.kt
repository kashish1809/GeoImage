@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.kashish1809.geoimage.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import kotlinx.coroutines.launch
import java.util.Locale
import io.github.kashish1809.geoimage.ui.theme.Muted
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import io.github.kashish1809.geoimage.ui.theme.LocalHighlight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import io.github.kashish1809.geoimage.route.Route
import io.github.kashish1809.geoimage.route.RouteNames

/** Log of every capture with place and time, exportable as CSV or KML. */
@Composable
fun ReportsScreen(vm: MainViewModel, onBack: () -> Unit, onOpen: (CaptureRecord) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by vm.records.collectAsStateWithLifecycle()
    val sorted = remember(records) { records.sortedByDescending { it.timestamp } }
    val photos = records.count { it.type == MediaType.PHOTO }
    val videos = records.count { it.type == MediaType.VIDEO }
    val places = records.mapNotNull { it.title.takeIf { t -> t.isNotBlank() } }.distinct().size
    val placed = records.count { it.latitude != null && it.longitude != null }
    val routes by vm.routes.collectAsStateWithLifecycle()
    val drawnRoutes = routes.count { it.points.size >= 2 }
    var showMap by rememberSaveable { mutableStateOf(false) }
    var focusId by rememberSaveable { mutableStateOf<Long?>(null) }
    val focus = routes.firstOrNull { it.id == focusId }
    var deleting by remember { mutableStateOf<Route?>(null) }
    val canMap = placed > 0 || drawnRoutes > 0
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reports") },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    if (canMap) {
                        IconButton(onClick = {
                            showMap = !showMap
                            focusId = null
                        }) {
                            Icon(
                                if (showMap) Icons.AutoMirrored.Outlined.List else Icons.Outlined.Map,
                                contentDescription = if (showMap) "Show as list" else "Show on a map",
                            )
                        }
                    }
                },
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Stat("Photos", photos)
                Stat("Videos", videos)
                Stat("Places", places)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    enabled = records.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            runCatching { vm.exportCsv() }
                                .onSuccess { shareFile(context, it, "text/csv") }
                                .onFailure { Toast.makeText(context, "Export failed: ${it.message}", Toast.LENGTH_LONG).show() }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Export CSV") }
                OutlinedButton(
                    enabled = records.any { it.latitude != null },
                    onClick = {
                        scope.launch {
                            runCatching { vm.exportKml() }
                                .onSuccess { shareFile(context, it, "application/vnd.google-earth.kml+xml") }
                                .onFailure { Toast.makeText(context, "Export failed: ${it.message}", Toast.LENGTH_LONG).show() }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Export KML") }
            }
            if (showMap && canMap) {
                Text(
                    when {
                        focus != null -> "${RouteNames.title(focus)}: ${RouteNames.summary(focus)}"
                        drawnRoutes == 0 -> "$placed of ${records.size} on the map. Tap a pin to open it."
                        else -> "$placed of ${records.size} captures and $drawnRoutes ${if (drawnRoutes == 1) "route" else "routes"} on the map."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
                CapturesMap(
                    records = sorted,
                    pinColor = LocalHighlight.current,
                    dark = dark,
                    onOpen = onOpen,
                    routes = routes,
                    focus = focus,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
            } else if (sorted.isEmpty() && routes.isEmpty()) {
                EmptyState("Your captures and where they were taken will be listed here.")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                ) {
                    if (routes.isNotEmpty()) {
                        item(key = "routes") { SectionTitle("Routes") }
                        items(routes, key = { "route_${it.id}" }) { route ->
                            RouteRow(
                                route = route,
                                onShow = {
                                    focusId = route.id
                                    showMap = true
                                },
                                onShare = {
                                    scope.launch {
                                        runCatching { vm.exportGpx(route) }
                                            .onSuccess { shareFile(context, it, "application/gpx+xml") }
                                            .onFailure { Toast.makeText(context, "Export failed: ${it.message}", Toast.LENGTH_LONG).show() }
                                    }
                                },
                                onDelete = { deleting = route },
                            )
                        }
                        if (sorted.isNotEmpty()) item(key = "captures") { SectionTitle("Captures") }
                    }
                    items(sorted, key = { it.id }) { record -> ReportRow(record) { onOpen(record) } }
                }
            }
        }
    }
    deleting?.let { route ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this route?") },
            text = { Text("${RouteNames.title(route)} will be removed from GeoImage. Files you already shared stay where they are.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteRoute(route)
                    if (focusId == route.id) focusId = null
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
}

/** One recorded route: when, how far and how long, with buttons to share it as GPX or delete it. */
@Composable
private fun RouteRow(route: Route, onShow: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(enabled = route.points.size >= 2, onClick = onShow)) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Route, contentDescription = null, tint = if (route.recording) LocalHighlight.current else Muted)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(RouteNames.title(route), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (route.recording) "Recording · ${RouteNames.summary(route)}" else RouteNames.summary(route),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (route.recording) LocalHighlight.current else Muted,
                )
            }
            IconButton(onClick = onShare, enabled = route.points.isNotEmpty()) {
                Icon(Icons.Outlined.Share, contentDescription = "Share as GPX")
            }
            IconButton(onClick = onDelete, enabled = !route.recording) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete route")
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}

@Composable
private fun ReportRow(record: CaptureRecord, onClick: () -> Unit) {
    Card(modifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = record.uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.DarkGray),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    (if (record.type == MediaType.VIDEO) "Video · " else "Photo · ") + record.placeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(formatTime(record.timestamp), style = MaterialTheme.typography.bodySmall)
                if (record.latitude != null && record.longitude != null) {
                    Text(
                        String.format(Locale.US, "%.5f, %.5f", record.latitude, record.longitude),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
                if (record.address.isNotBlank()) {
                    Text(record.address, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
