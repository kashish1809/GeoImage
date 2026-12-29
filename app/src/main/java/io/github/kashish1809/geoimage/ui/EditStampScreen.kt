@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.kashish1809.geoimage.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.media.PhotoPlace
import io.github.kashish1809.geoimage.media.StampDraft
import io.github.kashish1809.geoimage.stamp.StampFormatter
import io.github.kashish1809.geoimage.stamp.StampPlacement
import io.github.kashish1809.geoimage.stamp.StampRenderer
import io.github.kashish1809.geoimage.stamp.StampTemplate
import io.github.kashish1809.geoimage.ui.theme.Muted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.ui.text.style.TextAlign
import java.util.Calendar
import java.util.Locale
import java.util.SimpleTimeZone
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Adds an address to a photo: first where it was taken, then how the stamp looks and where it
 * sits. Every photo starts the same way, whether or not it knows where it was taken. Nothing is
 * written until Save, and the photo itself is never changed.
 *
 * [onDone] gets the saved capture to open, or null to go back, with a message when several photos
 * were picked.
 */
@Composable
fun EditStampScreen(vm: MainViewModel, onDone: (saved: CaptureRecord?, message: String?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val open by vm.draft.collectAsStateWithLifecycle()
    val progress by vm.stampProgress.collectAsStateWithLifecycle()
    val animateStamp by remember(vm) { vm.settings.map { it.stampAnimation } }.collectAsStateWithLifecycle(true)
    val logo by vm.logo.collectAsStateWithLifecycle()
    var editPlace by remember { mutableStateOf(true) }
    // Closing the address before it was given once leaves the photo as it is.
    var placed by remember { mutableStateOf(false) }
    var askSave by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }

    fun leave() {
        vm.closeDraft()
        onDone(null, null)
    }
    fun save() {
        if (saving) return
        saving = true
        askSave = false
        scope.launch {
            val count = vm.draft.value?.uris?.size ?: 0
            val result = vm.saveDraft()
            saving = false
            when {
                result == null || result.stamped == 0 -> Toast.makeText(context, "The photo could not be saved", Toast.LENGTH_LONG).show()
                count == 1 && result.stamped == 1 && result.failed == 0 -> onDone(result.last, null)
                else -> onDone(null, result.summary())
            }
        }
    }
    // Keeps the last photo on screen for the moment between saving it and the next screen.
    var shown by remember { mutableStateOf(open) }
    if (open != null) shown = open
    val draft = shown ?: return
    fun back() {
        if (!saving) askSave = true
    }
    BackHandler(enabled = !editPlace) { back() }

    val change: ((AppSettings) -> AppSettings) -> Unit = { edit -> vm.editDraft { it.copy(settings = edit(it.settings)) } }
    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                if (!vm.setDraftLogo(uri)) Toast.makeText(context, "That picture could not be opened", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val place = draft.place
    val s = draft.settings
    val map by produceState<Bitmap?>(null, place?.latitude, place?.longitude, s.showMap, s.mapTypeInUse, s.mapZoom) {
        val lat = place?.latitude
        val lng = place?.longitude
        value = if (lat != null && lng != null && s.showMap) vm.draftMap(lat, lng, s) else null
    }
    val activeLogo = logo.takeIf { s.useLogo }

    if (editPlace && open != null) {
        PhotoAddressPage(
            vm = vm,
            draft = draft,
            onClose = { if (placed) editPlace = false else leave() },
            onSave = { newPlace, time, note ->
                placed = true
                editPlace = false
                vm.editDraft { it.copy(place = newPlace, chosenTime = time, settings = it.settings.copy(note = note)) }
            },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (draft.uris.size == 1) "Edit stamp" else "Edit stamp, ${draft.uris.size} photos", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton { back() } },
                actions = {
                    Button(onClick = { save() }, enabled = place != null && !saving, modifier = Modifier.padding(end = 8.dp)) { Text("Save") }
                },
            )
        },
    ) { padding ->
        val now = progress
        if (saving && now != null) {
            StampingProgress(now, animateStamp, Modifier.padding(padding))
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding)) {
            PhotoWithStamp(
                draft = draft,
                map = map,
                logo = activeLogo,
                onMove = { move -> vm.editDraft { it.copy(placement = move(it.placement)) } },
                modifier = Modifier.weight(1.2f).fillMaxWidth(),
            )
            if (place == null) return@Column
            Text(
                if (draft.stampedBefore) {
                    "This photo already has a stamp, so the new one starts clear of it. Drag it to move it, pinch to resize it."
                } else {
                    "Drag the stamp to move it. Pinch to resize it."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 16.dp, vertical = 6.dp),
            )
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                listOf("Design", "Size and position", "Address", "Details", "Style", "Logo").forEachIndexed { i, title ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                when (tab) {
                    0 -> {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StampTemplate.entries.forEach { template ->
                                DesignCard(template, s, map, activeLogo, selected = s.template == template, data = draft.stampData()) {
                                    change { it.copy(template = template) }
                                }
                            }
                        }
                    }
                    1 -> PlacementTab(draft.placement) { next -> vm.editDraft { it.copy(placement = next) } }
                    2 -> LocationTab(draft, place) { editPlace = true }
                    3 -> DetailsTab(s, change, live = false)
                    4 -> StyleTab(s, change, placement = false)
                    else -> LogoTab(
                        s, logo, change,
                        onPickLogo = { pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onRemoveLogo = null,
                    )
                }
            }
        }
    }

    if (askSave) {
        val one = draft.uris.size == 1
        AlertDialog(
            onDismissRequest = { askSave = false },
            title = { Text(if (one) "Save this photo?" else "Save these photos?") },
            text = { Text("If you discard, the stamp you made is lost. The original ${if (one) "photo is" else "photos are"} not changed.") },
            confirmButton = { TextButton(onClick = { save() }) { Text("Save") } },
            dismissButton = {
                TextButton(onClick = {
                    askSave = false
                    leave()
                }) { Text("Discard") }
            },
        )
    }
}

/** The photo with its stamp as it will be saved. A drag moves the stamp and a pinch resizes it. */
@Composable
private fun PhotoWithStamp(
    draft: StampDraft,
    map: Bitmap?,
    logo: Bitmap?,
    onMove: ((StampPlacement) -> StampPlacement) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        val photo = draft.photo
        val fit = minOf(constraints.maxWidth / photo.width.toFloat(), constraints.maxHeight / photo.height.toFloat())
        val frameW = (photo.width * fit).roundToInt().coerceAtLeast(1)
        val frameH = (photo.height * fit).roundToInt().coerceAtLeast(1)
        val data = remember(draft.settings, draft.place, draft.time) { draft.stampData() }
        val options = remember(draft.drawn) { draft.drawn.toStampOptions() }
        val placement = draft.placement
        val piece by produceState<StampRenderer.Piece?>(
            null, data, options, map, logo, placement.scale, placement.y == null, frameW, frameH, draft.place == null,
        ) {
            value = if (draft.place == null) null else withContext(Dispatchers.Default) {
                StampRenderer.piece(frameW, frameH, data, options, map, logo, placement)
            }
        }
        val drawn by rememberUpdatedState(piece)
        val move by rememberUpdatedState(onMove)
        val density = LocalDensity.current
        with(density) {
            Box(
                Modifier
                    .size(frameW.toDp(), frameH.toDp())
                    .clipToBounds()
                    .pointerInput(frameW, frameH) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val p = drawn ?: return@detectTransformGestures
                            move { it.moved(pan.x, pan.y, zoom, p.box.resized(it.scale / p.scale)) }
                        }
                    },
                contentAlignment = AbsoluteAlignment.TopLeft,
            ) {
                Image(photo.asImageBitmap(), contentDescription = "Your photo", contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                piece?.let { p ->
                    // Stretched while a pinch runs ahead of the drawing, then redrawn sharp.
                    val box = p.box.resized(placement.scale / p.scale)
                    Image(
                        p.bitmap.asImageBitmap(),
                        contentDescription = "Stamp",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .absoluteOffset { IntOffset(placement.leftIn(box).roundToInt(), placement.topIn(box).roundToInt()) }
                            .size(box.stampW.toDp(), box.stampH.toDp()),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlacementTab(placement: StampPlacement, onChange: (StampPlacement) -> Unit) {
    Text("Size: ${(placement.scale * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
    Slider(
        value = placement.scale,
        onValueChange = { onChange(placement.copy(scale = it)) },
        valueRange = StampPlacement.MIN_SCALE..1f,
    )
    ChoiceRow("Up and down", listOf(0f, 0.5f, 1f), placement.y, { if (it == 0f) "Top" else if (it == 1f) "Bottom" else "Middle" }) {
        onChange(placement.copy(y = it))
    }
    ChoiceRow("Side to side, when it is smaller than the photo", listOf(0f, 0.5f, 1f), placement.x, { if (it == 0f) "Left" else if (it == 1f) "Right" else "Center" }) {
        onChange(placement.copy(x = it))
    }
    TextButton(onClick = { onChange(StampPlacement()) }, enabled = placement != StampPlacement()) { Text("Reset size and position") }
}

@Composable
private fun LocationTab(draft: StampDraft, place: PhotoPlace, onEdit: () -> Unit) {
    if (place.title.isNotBlank()) Text(place.title, style = MaterialTheme.typography.titleMedium)
    if (place.address.isNotBlank()) Text(place.address)
    if (place.latitude != null && place.longitude != null) {
        Text(String.format(Locale.US, "%.6f, %.6f", place.latitude, place.longitude), color = Muted)
    }
    draft.time?.let { Text(StampFormatter.formatDateTime(it, draft.settings, draft.offsetMinutes), color = Muted) }
    Spacer(Modifier.height(8.dp))
    Button(onClick = onEdit) { Text("Change address") }
}

/** Where the photo was taken, when, and a note for its stamp. */
@Composable
private fun PhotoAddressPage(
    vm: MainViewModel,
    draft: StampDraft,
    onClose: () -> Unit,
    onSave: (place: PhotoPlace, time: Long?, note: String) -> Unit,
) {
    val context = LocalContext.current
    val form = remember {
        val before = draft.place
        AddressForm(before?.title.orEmpty(), before?.address.orEmpty(), before?.latitude, before?.longitude, before?.found)
    }
    var note by remember { mutableStateOf(draft.settings.note) }
    var time by remember { mutableStateOf(draft.chosenTime) }
    val several = draft.uris.size > 1
    AddressPage(
        vm = vm,
        form = form,
        title = if (several) "Add address, ${draft.uris.size} photos" else "Add address",
        saveLabel = "Next",
        canSave = form.usable,
        onClose = onClose,
        onSave = {
            onSave(PhotoPlace(form.latitude, form.longitude, form.titleToUse, form.addressToUse, form.found), time, note.trim())
        },
        hint = "Without latitude and longitude, the stamp has no map.".takeIf { !form.hasPosition },
        extras = {
            val shownTime = time ?: draft.photoTime.takeIf { !several }
            WideButton(
                shownTime?.let { StampFormatter.formatDateTime(it, draft.settings, draft.offsetMinutes) }
                    ?: if (several) "Date and time from each photo" else "Add date and time",
                Icons.Outlined.CalendarMonth,
            ) { pickDateTime(context, time ?: draft.photoTime, draft.offsetMinutes, draft.settings.use24Hour) { time = it } }
            OutlinedTextField(
                value = note, onValueChange = { note = it.take(120) },
                label = { Text("Note") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

/** Asks for a date and then a time, in the photo's own time zone when it records one. */
private fun pickDateTime(context: Context, start: Long?, offsetMinutes: Int?, use24Hour: Boolean, onPick: (Long) -> Unit) {
    val zone: TimeZone = offsetMinutes?.let { SimpleTimeZone(it * 60_000, "photo") } ?: TimeZone.getDefault()
    val at = Calendar.getInstance(zone).apply { if (start != null) timeInMillis = start }
    DatePickerDialog(context, { _, year, month, day ->
        TimePickerDialog(context, { _, hour, minute ->
            at.set(year, month, day, hour, minute, 0)
            at.set(Calendar.MILLISECOND, 0)
            onPick(at.timeInMillis)
        }, at.get(Calendar.HOUR_OF_DAY), at.get(Calendar.MINUTE), use24Hour).show()
    }, at.get(Calendar.YEAR), at.get(Calendar.MONTH), at.get(Calendar.DAY_OF_MONTH)).show()
}
