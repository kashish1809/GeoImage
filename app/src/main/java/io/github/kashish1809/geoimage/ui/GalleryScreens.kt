@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.kashish1809.geoimage.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import io.github.kashish1809.geoimage.ui.theme.Muted

@Composable
fun GalleryScreen(vm: MainViewModel, onBack: () -> Unit, onOpen: (CaptureRecord) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by vm.records.collectAsStateWithLifecycle()
    val sorted = remember(records) { records.sortedByDescending { it.timestamp } }
    var stamping by remember { mutableStateOf(false) }
    var stampDone by remember { mutableIntStateOf(0) }
    var stampTotal by remember { mutableIntStateOf(0) }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        stamping = true
        stampDone = 0
        stampTotal = uris.size
        scope.launch {
            var last: CaptureRecord? = null
            var failed = 0
            for (uri in uris) {
                val record = vm.stampExistingPhoto(uri)
                if (record != null) last = record else failed++
                stampDone++
            }
            stamping = false
            when {
                // One photo: open it, as before.
                uris.size == 1 && last != null -> {
                    if (last.latitude == null) {
                        Toast.makeText(context, "This photo has no saved location, so the stamp has none", Toast.LENGTH_LONG).show()
                    }
                    onOpen(last)
                }
                last == null -> Toast.makeText(context, "Those photos could not be opened", Toast.LENGTH_SHORT).show()
                else -> {
                    val saved = uris.size - failed
                    val note = if (failed > 0) ", $failed could not be opened" else ""
                    Toast.makeText(context, "Stamped $saved photos$note", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    // Android 10+ hides a photo's GPS unless the app may read media location, so ask first.
    val askMediaLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pickPhoto.launch(arrayOf("image/*"))
    }
    fun startStamping() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            !context.hasPermission(Manifest.permission.ACCESS_MEDIA_LOCATION)
        ) {
            askMediaLocation.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
        } else {
            pickPhoto.launch(arrayOf("image/*"))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My captures") },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = { startStamping() }, enabled = !stamping) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Stamp photos from your gallery")
                    }
                },
            )
        }
    ) { padding ->
        if (stamping) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(
                        if (stampTotal > 1) "Adding the stamp… ${minOf(stampDone + 1, stampTotal)} of $stampTotal" else "Adding the stamp…",
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            return@Scaffold
        }
        if (sorted.isEmpty()) {
            EmptyState(
                "No photos yet. Take one, or tap the photo button above to stamp photos from your gallery.",
                Modifier.padding(padding),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(sorted, key = { it.id }) { record ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .background(Color.DarkGray)
                            .clickable { onOpen(record) }
                    ) {
                        AsyncImage(
                            model = record.uri,
                            contentDescription = record.placeLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (record.type == MediaType.VIDEO) {
                            Icon(
                                Icons.Filled.PlayCircle,
                                contentDescription = "Video",
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(36.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ViewerScreen(vm: MainViewModel, recordId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by vm.records.collectAsStateWithLifecycle()
    val record = records.firstOrNull { it.id == recordId }
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(record?.placeLabel.orEmpty()) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    if (record != null) {
                        IconButton(onClick = { shareRecord(context, record) }) {
                            Icon(Icons.Filled.Share, contentDescription = "Share")
                        }
                        if (record.latitude != null && record.longitude != null) {
                            IconButton(onClick = { openInMaps(context, record.latitude, record.longitude, record.placeLabel) }) {
                                Icon(Icons.Filled.Map, contentDescription = "Show on map")
                            }
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                },
            )
        }
    ) { padding ->
        if (record == null) {
            EmptyState("This capture is no longer available.", Modifier.padding(padding))
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.Black)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clickable(enabled = record.type == MediaType.VIDEO) { openVideo(context, record) },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = record.uri,
                    contentDescription = record.placeLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                if (record.type == MediaType.VIDEO) {
                    Icon(Icons.Filled.PlayCircle, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(72.dp))
                }
            }
            Column(Modifier.padding(16.dp)) {
                Text(formatTime(record.timestamp), style = MaterialTheme.typography.bodyMedium)
                if (record.address.isNotBlank()) Text(record.address, style = MaterialTheme.typography.bodySmall, color = Muted)
                if (record.latitude != null && record.longitude != null) {
                    Text(
                        String.format(Locale.US, "%.6f, %.6f", record.latitude, record.longitude),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
        }
    }

    if (confirmDelete && record != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this ${if (record.type == MediaType.VIDEO) "video" else "photo"}?") },
            text = { Text("It will be removed from your phone's storage. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        if (vm.delete(record)) {
                            onBack()
                        } else {
                            Toast.makeText(context, "Couldn't delete it. It may have been moved or removed already.", Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        confirmDelete = false
                        vm.forget(record)
                        onBack()
                    }) { Text("Remove from list only") }
                    TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                }
            },
        )
    }
}

@Composable
fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Muted, textAlign = TextAlign.Center)
    }
}

fun formatTime(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp))
