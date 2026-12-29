@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package io.github.kashish1809.geoimage.ui

import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.mutableIntStateOf
import io.github.kashish1809.geoimage.media.FolderImport
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.activity.result.IntentSenderRequest
import android.app.Activity
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import android.Manifest
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.outlined.Compare
import coil.compose.AsyncImage
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import io.github.kashish1809.geoimage.ui.theme.Muted

@Composable
fun GalleryScreen(vm: MainViewModel, onBack: () -> Unit, onOpen: (CaptureRecord) -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by vm.records.collectAsStateWithLifecycle()
    val sorted = remember(records) { records.sortedByDescending { it.timestamp } }
    val progress by vm.stampProgress.collectAsStateWithLifecycle()
    val stamping = progress != null
    val animateStamp by remember(vm) { vm.settings.map { it.stampAnimation } }.collectAsStateWithLifecycle(true)
    // Long-press a capture to start picking several; tap to add or remove more.
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()
    BackHandler(enabled = selecting) { selected = emptySet() }
    // Drop picks whose capture is gone.
    LaunchedEffect(records) {
        val ids = records.mapTo(HashSet()) { it.id }
        if (selected.any { it !in ids }) selected = selected.filterTo(HashSet()) { it in ids }
    }

    // Photos saved before a reinstall are still in the GeoImage folder, but Android only lets the app
    // see them with the photos and videos permission. With it, they go back on the list.
    var folderAccess by remember { mutableStateOf(FolderImport.hasAccess(context)) }
    // Only part of the photos on Android 14 and newer, so the card stays to offer the rest.
    var partAccess by remember { mutableStateOf(FolderImport.hasOnlyPartAccess(context)) }
    // Counts returns to the screen, so a scan runs again after access was changed in Android's settings.
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        folderAccess = FolderImport.hasAccess(context)
        partAccess = FolderImport.hasOnlyPartAccess(context)
        resumes++
    }
    val promptDismissed by remember(vm) { vm.settings.map { it.folderPromptDismissed } }.collectAsStateWithLifecycle(true)
    LaunchedEffect(folderAccess, resumes) {
        if (folderAccess) {
            val added = vm.importFolder() ?: 0
            if (added > 0) {
                Toast.makeText(context, "Added $added earlier ${if (added == 1) "capture" else "captures"} from your GeoImage folder", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val askFolderAccess = rememberEarlierPhotosAccess { granted ->
        folderAccess = granted
        partAccess = FolderImport.hasOnlyPartAccess(context)
        resumes++
    }

    // Android asks before GeoImage deletes a file it didn't save itself, such as one from before a reinstall.
    // Kept as ids that survive Android closing the app while it asks, so the list is still cleaned up after.
    var waitingToDelete by rememberSaveable { mutableStateOf(longArrayOf()) }
    val confirmSystemDelete = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val ids = waitingToDelete
        waitingToDelete = longArrayOf()
        if (result.resultCode == Activity.RESULT_OK) {
            val waiting = ids.toList().mapNotNull { vm.record(it) }
            scope.launch {
                val dropped = vm.dropDeleted(waiting)
                Toast.makeText(context, "Deleted $dropped", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Several photos were picked: the same address for all of them, or each photo's own.
    var askHow by remember { mutableStateOf<List<Uri>>(emptyList()) }
    fun addAddress(uris: List<Uri>) {
        scope.launch { if (vm.openDraft(uris)) onEdit() else vm.galleryMessage.value = "This photo could not be opened." }
    }
    // The editor leaves its message here too, for when several photos were picked.
    val stampMessage by vm.galleryMessage.collectAsStateWithLifecycle()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.size == 1) addAddress(uris) else askHow = uris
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
            if (selecting) {
                TopAppBar(
                    title = { Text("${selected.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = { selected = emptySet() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Stop selecting")
                        }
                    },
                    actions = {
                        IconButton(onClick = { selected = sorted.mapTo(HashSet()) { it.id } }) {
                            Icon(Icons.Filled.SelectAll, contentDescription = "Select all")
                        }
                        IconButton(onClick = { shareRecords(context, sorted.filter { it.id in selected }) }) {
                            Icon(Icons.Filled.Share, contentDescription = "Share selected")
                        }
                        IconButton(onClick = { confirmDeleteSelected = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete selected")
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = { Text("My captures") },
                    navigationIcon = { BackButton(onBack) },
                    actions = {
                        IconButton(onClick = { startStamping() }, enabled = !stamping) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Add address to photos from your gallery")
                        }
                    },
                )
            }
        }
    ) { padding ->
        progress?.let {
            StampingProgress(it, animateStamp, Modifier.padding(padding))
            return@Scaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
        if ((!folderAccess || partAccess) && !promptDismissed && !selecting) {
            EarlierPhotosPrompt(
                partOnly = folderAccess && partAccess,
                onAllow = askFolderAccess,
                onDismiss = { vm.updateSettings { it.copy(folderPromptDismissed = true) } },
            )
        }
        if (sorted.isEmpty()) {
            EmptyState(
                "No photos yet. Take one, or tap the photo button above to stamp photos from your gallery.",
                Modifier.weight(1f),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(sorted, key = { it.id }) { record ->
                    val isPicked = record.id in selected
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .background(Color.DarkGray)
                            .combinedClickable(
                                onClick = {
                                    if (selecting) {
                                        selected = if (isPicked) selected - record.id else selected + record.id
                                    } else {
                                        onOpen(record)
                                    }
                                },
                                onLongClick = { selected = selected + record.id },
                            )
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
                        if (selecting) {
                            if (isPicked) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .border(3.dp, Color.White)
                                        .background(Color(0x55000000))
                                )
                            }
                            Icon(
                                if (isPicked) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                                contentDescription = if (isPicked) "Selected" else "Not selected",
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(22.dp),
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (askHow.isNotEmpty()) {
        val picked = askHow
        AlertDialog(
            onDismissRequest = { askHow = emptyList() },
            title = { Text("Stamp ${picked.size} photos") },
            text = {
                Column {
                    SettingRow("Add one address to all", Icons.Filled.AddLocationAlt, subtitle = "You pick the address next", onClick = {
                        askHow = emptyList()
                        addAddress(picked)
                    })
                    SettingRow("Use each photo's own location", Icons.Filled.Map, subtitle = "Photos without one are left alone", onClick = {
                        askHow = emptyList()
                        scope.launch { vm.galleryMessage.value = vm.stampPickedPhotos(picked).summary() }
                    })
                }
            },
            confirmButton = { TextButton(onClick = { askHow = emptyList() }) { Text("Cancel") } },
        )
    }
    stampMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { vm.galleryMessage.value = null },
            title = { Text("Stamp photos") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { vm.galleryMessage.value = null }) { Text("OK") } },
        )
    }
    if (confirmDeleteSelected) {
        val count = selected.size
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            title = { Text("Delete $count ${if (count == 1) "capture" else "captures"}?") },
            text = { Text("They will be removed from your phone, not just from GeoImage.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteSelected = false
                    val picked = sorted.filter { it.id in selected }
                    scope.launch {
                        val failed = picked.filterNot { vm.delete(it) }
                        selected = emptySet()
                        // Files from before a reinstall need Android's own yes to delete.
                        val request = vm.deleteRequest(failed)
                        if (request != null) {
                            waitingToDelete = failed.map { it.id }.toLongArray()
                            confirmSystemDelete.launch(IntentSenderRequest.Builder(request).build())
                            if (picked.size > failed.size) {
                                Toast.makeText(context, "Deleted ${picked.size - failed.size}", Toast.LENGTH_SHORT).show()
                            }
                            return@launch
                        }
                        val message = if (failed.isEmpty()) {
                            "Deleted ${picked.size}"
                        } else {
                            "Deleted ${picked.size - failed.size}. ${failed.size} could not be deleted"
                        }
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteSelected = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun ViewerScreen(
    vm: MainViewModel,
    recordId: Long,
    onBack: () -> Unit,
    onTakeAfter: (CaptureRecord) -> Unit = {},
    onAddAddress: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by vm.records.collectAsStateWithLifecycle()
    // The same order as the gallery, newest first, so a swipe left goes to the next older capture.
    val sorted = remember(records) { records.sortedByDescending { it.timestamp } }
    val startIndex = remember { sorted.indexOfFirst { it.id == recordId } }
    val pagerState = rememberPagerState(initialPage = startIndex.coerceAtLeast(0)) { sorted.size }
    // If the list loads after the screen opens, move to the capture that was tapped once it's there.
    var positioned by rememberSaveable { mutableStateOf(startIndex >= 0) }
    LaunchedEffect(sorted) {
        if (!positioned) {
            val i = sorted.indexOfFirst { it.id == recordId }
            if (i >= 0) {
                pagerState.scrollToPage(i)
                positioned = true
            }
        }
    }
    val record = if (positioned) sorted.getOrNull(pagerState.currentPage) else null
    var confirmDelete by remember { mutableStateOf(false) }
    // Android asks before GeoImage deletes a file it didn't save itself, such as one from before a reinstall.
    // Kept as an id that survives Android closing the app while it asks, so the list is still cleaned up after.
    var waitingToDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    val confirmSystemDelete = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val waiting = waitingToDelete?.let { vm.record(it) }
        waitingToDelete = null
        if (result.resultCode == Activity.RESULT_OK && waiting != null) {
            scope.launch { if (vm.dropDeleted(listOf(waiting)) > 0) onBack() }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                // The buttons leave little room. The whole place name is under the photo.
                title = {
                    Text(
                        record?.shortPlace.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    if (record != null) {
                        if (record.type == MediaType.PHOTO) {
                            IconButton(onClick = { onTakeAfter(record) }) {
                                Icon(Icons.Outlined.Compare, contentDescription = "Take an after photo")
                            }
                        }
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
        if (record == null || sorted.isEmpty()) {
            EmptyState("This capture is no longer available.", Modifier.padding(padding))
            return@Scaffold
        }
        HorizontalPager(
            state = pagerState,
            key = { sorted.getOrNull(it)?.id ?: it.toLong() },
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.Black),
        ) { index ->
            val item = sorted.getOrNull(index) ?: return@HorizontalPager
            ViewerPage(item, position = "${index + 1} of ${sorted.size}") {
                scope.launch {
                    if (vm.openDraft(listOf(Uri.parse(item.uri)), item)) {
                        onAddAddress()
                    } else {
                        Toast.makeText(context, "This photo could not be opened", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    if (confirmDelete && record != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this ${if (record.type == MediaType.VIDEO) "video" else "photo"}?") },
            text = {
                Text(
                    "Delete from phone removes the file for good. Remove from list only keeps the file " +
                        "in your phone's gallery and takes it off this list.",
                )
            },
            // Three choices don't fit side by side, so they stack, each on its own line.
            confirmButton = {
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = {
                        confirmDelete = false
                        scope.launch {
                            val request = if (vm.delete(record)) null else vm.deleteRequest(listOf(record))
                            if (request == null && vm.record(record.id) == null) {
                                onBack()
                            } else if (request != null) {
                                waitingToDelete = record.id
                                confirmSystemDelete.launch(IntentSenderRequest.Builder(request).build())
                            } else {
                                Toast.makeText(context, "Couldn't delete it. It may have been moved or removed already.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }) { Text("Delete from phone", color = MaterialTheme.colorScheme.error) }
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

/** A small card at the top of the gallery offering to show photos GeoImage saved before a reinstall. */
@Composable
private fun EarlierPhotosPrompt(partOnly: Boolean, onAllow: () -> Unit, onDismiss: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp)) {
            Text(if (partOnly) "Show all your earlier photos" else "Show your earlier photos", style = MaterialTheme.typography.titleSmall)
            Text(
                if (partOnly) {
                    "GeoImage can only see the photos you picked. Allow all photos to show everything in your GeoImage folder."
                } else {
                    "Photos GeoImage saved earlier, such as before an update or reinstall, are still in your GeoImage folder. " +
                        "Allow access to photos and videos to show them here."
                },
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp, end = 8.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Not now") }
                TextButton(onClick = onAllow) { Text("Show them") }
            }
        }
    }
}

/** One capture in the viewer: the picture on top and its time, address and coordinates under it. */
@Composable
private fun ViewerPage(record: CaptureRecord, position: String, onAddAddress: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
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
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatTime(record.timestamp), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(position, style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            // Many addresses already end with the place, so it isn't said twice.
            if (record.title.isNotBlank() && !record.address.contains(record.title, ignoreCase = true)) {
                Text(record.title, style = MaterialTheme.typography.bodyMedium)
            }
            if (record.address.isNotBlank()) Text(record.address, style = MaterialTheme.typography.bodySmall, color = Muted)
            if (record.latitude != null && record.longitude != null) {
                Text(
                    String.format(Locale.US, "%.6f, %.6f", record.latitude, record.longitude),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
            if (record.byHand) Text("Address added by hand", style = MaterialTheme.typography.bodySmall, color = Muted)
            if (record.type == MediaType.PHOTO) {
                Spacer(Modifier.height(12.dp))
                WideButton("Add address", Icons.Filled.AddLocationAlt, onClick = onAddAddress)
            }
        }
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
