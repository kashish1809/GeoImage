@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.kashish1809.geoimage.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.SavedPlace
import io.github.kashish1809.geoimage.ui.theme.Muted

/**
 * The page where an address is typed, searched for, picked with a pin or loaded from the saved
 * ones. The camera, the photo editor and Settings all use it, each with its own [top] and [extras].
 */
@Composable
fun AddressPage(
    vm: MainViewModel,
    form: AddressForm,
    title: String,
    saveLabel: String,
    canSave: Boolean,
    onClose: () -> Unit,
    onSave: () -> Unit,
    /** False on the page that edits a saved address, which is saved already. */
    offerSaved: Boolean = true,
    /** Told after anything about the address is changed by hand. */
    onEdited: () -> Unit = {},
    hint: String? = null,
    top: @Composable ColumnScope.() -> Unit = {},
    extras: @Composable ColumnScope.() -> Unit = {},
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val location by vm.location.collectAsStateWithLifecycle()
    val search = rememberPlaceSearch(vm)
    var pinning by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }

    LaunchedEffect(form.latitude, form.longitude) { form.fillWords(vm::lookUpAddress) }

    if (pinning) {
        PinMapPage(
            vm = vm,
            latitude = form.latitude,
            longitude = form.longitude,
            dark = true,
            onBack = { pinning = false },
            onUse = { lat, lng, address ->
                form.use(lat, lng, address)
                onEdited()
                pinning = false
            },
        )
        return
    }

    BackHandler { if (search.state != PlaceSearch.State.Idle) search.clear() else onClose() }
    fun startSearch() {
        keyboard?.hide()
        search.start(form.title)
    }
    fun openPin() {
        keyboard?.hide()
        search.clear()
        pinning = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") } },
                actions = { TextButton(onClick = onSave, enabled = canSave) { Text(saveLabel) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            top()
            if (offerSaved) {
                WideButton("Load my address", Icons.Outlined.Bookmarks, filled = true) { loading = true }
            }
            OutlinedTextField(
                value = form.title,
                onValueChange = {
                    form.typeTitle(it)
                    search.clear()
                    onEdited()
                },
                label = { Text("Place") },
                placeholder = { Text("Search for a place") },
                singleLine = true,
                trailingIcon = {
                    Row {
                        IconButton(onClick = { startSearch() }, enabled = form.title.isNotBlank()) {
                            Icon(Icons.Filled.Search, contentDescription = "Search for this place")
                        }
                        IconButton(onClick = { openPin() }) {
                            Icon(Icons.Filled.LocationOn, contentDescription = "Put a pin on the map", tint = PinRed)
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { startSearch() }),
                modifier = Modifier.fillMaxWidth(),
            )
            SearchResults(
                search,
                saved = if (offerSaved) settings.savedPlaces else emptyList(),
                onPickSaved = {
                    form.use(it)
                    search.clear()
                    onEdited()
                },
                onUsePin = { openPin() },
            ) {
                form.use(it)
                search.clear()
                onEdited()
            }
            OutlinedTextField(
                value = form.address,
                onValueChange = {
                    form.typeAddress(it)
                    onEdited()
                },
                label = { Text("Full address") },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Some number keyboards have no minus, which southern and western places need.
                val numbers = KeyboardOptions(keyboardType = KeyboardType.Text, autoCorrectEnabled = false)
                OutlinedTextField(
                    value = form.lat,
                    onValueChange = {
                        form.typeLatitude(it)
                        onEdited()
                    },
                    label = { Text("Latitude") }, singleLine = true, isError = form.latitudeWrong,
                    keyboardOptions = numbers,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = form.lng,
                    onValueChange = {
                        form.typeLongitude(it)
                        onEdited()
                    },
                    label = { Text("Longitude") }, singleLine = true, isError = form.longitudeWrong,
                    keyboardOptions = numbers,
                    modifier = Modifier.weight(1f),
                )
            }
            val line = when {
                form.looking -> "Looking up the address…"
                form.latitudeWrong || form.longitudeWrong -> "Latitude is from -90 to 90 and longitude from -180 to 180. Both are needed."
                else -> hint
            }
            if (line != null) Text(line, style = MaterialTheme.typography.bodySmall, color = Muted)
            val lat = form.latitude
            val lng = form.longitude
            if (lat != null && lng != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClickLabel = "Move the pin") { openPin() },
                ) {
                    SmallMap(vm, lat, lng, 512, Modifier.fillMaxSize())
                    Text(
                        "© OpenStreetMap",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        modifier = Modifier.align(Alignment.BottomEnd).background(Color(0xB3FFFFFF)).padding(horizontal = 4.dp),
                    )
                }
            }
            WideButton("Fill from current location", Icons.Filled.MyLocation, enabled = location != null) {
                location?.let {
                    form.use(it.latitude, it.longitude, vm.currentAddress())
                    onEdited()
                }
            }
            extras()
            if (offerSaved) {
                WideButton("Save to my addresses", Icons.Outlined.BookmarkAdd, enabled = form.usable && !form.looking) { naming = true }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (loading) {
        LoadAddressSheet(vm, settings.savedPlaces, onDismiss = { loading = false }) {
            form.use(it)
            search.clear()
            onEdited()
            loading = false
        }
    }
    if (naming) {
        SaveAddressDialog(vm, form.toSaved(0, ""), settings.savedPlaces, onDismiss = { naming = false }) { name ->
            naming = false
            vm.savePlace(form.toSaved(0, name))
        }
    }
}

/** The camera's Address page: the user's own address on every stamp, or the live location. */
@Composable
fun OwnAddressScreen(vm: MainViewModel, onBack: () -> Unit) {
    val start = remember { vm.settings.value }
    val form = remember { AddressForm(start.manualTitle, start.manualAddress, start.manualLat, start.manualLng) }
    var enabled by remember { mutableStateOf(start.manualEnabled) }
    AddressPage(
        vm = vm,
        form = form,
        title = "Address",
        saveLabel = "Save",
        canSave = !enabled || !(form.latitudeWrong || form.longitudeWrong),
        onClose = onBack,
        onSave = {
            vm.updateSettings {
                it.copy(
                    manualEnabled = enabled,
                    manualTitle = form.titleToUse,
                    manualAddress = form.addressToUse,
                    manualLat = form.latitude.takeIf { form.hasPosition },
                    manualLng = form.longitude.takeIf { form.hasPosition },
                )
            }
            onBack()
        },
        // Filling in an address means wanting to use it.
        onEdited = { enabled = true },
        hint = "Leave latitude and longitude empty to keep using GPS coordinates.",
        top = {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                SwitchRow(
                    "Use my own address",
                    checked = enabled,
                    icon = Icons.Outlined.Place,
                    subtitle = if (enabled) "The stamp uses the address below" else "The stamp uses your live GPS location",
                ) { enabled = it }
            }
        },
    )
}

@Composable
internal fun WideButton(text: String, icon: ImageVector, enabled: Boolean = true, filled: Boolean = false, onClick: () -> Unit) {
    val inside: @Composable () -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text)
    }
    if (filled) {
        Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) { inside() }
    } else {
        OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) { inside() }
    }
}

/** A still map of a place with a pin, or a plain box while it loads and when there is none. */
@Composable
private fun SmallMap(vm: MainViewModel, latitude: Double?, longitude: Double?, sizePx: Int, modifier: Modifier) {
    val picture by produceState<Bitmap?>(null, latitude, longitude, sizePx) {
        value = if (latitude != null && longitude != null) vm.smallMap(latitude, longitude, sizePx) else null
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val map = picture
        if (map != null) {
            Image(map.asImageBitmap(), contentDescription = "Map of the place", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Outlined.Place, contentDescription = null, tint = Muted)
        }
    }
}

/** A saved address with a small map, its name, place and address. */
@Composable
fun SavedPlaceCard(
    vm: MainViewModel,
    place: SavedPlace,
    selected: Boolean = false,
    onClick: () -> Unit,
    end: @Composable () -> Unit = {},
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallMap(vm, place.latitude, place.longitude, 320, Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(place.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (place.title.isNotBlank()) {
                    Text(place.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (place.address.isNotBlank()) {
                    Text(place.address, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            end()
        }
    }
}

/** Every saved address with its preview. One is picked, then used. */
@Composable
private fun LoadAddressSheet(vm: MainViewModel, places: List<SavedPlace>, onDismiss: () -> Unit, onUse: (SavedPlace) -> Unit) {
    var words by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(places.singleOrNull()?.id) }
    val shown = places.filter { it.matches(words) }
    val choice = shown.firstOrNull { it.id == picked }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        DarkNavigationBar()
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Text("Load my address", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            if (places.isEmpty()) {
                Text(
                    "You have no saved addresses yet. Fill in an address, then tap Save to my addresses and give it a name.",
                    color = Muted,
                )
                Spacer(Modifier.height(16.dp))
                return@Column
            }
            OutlinedTextField(
                value = words,
                onValueChange = { words = it },
                label = { Text("Search my addresses") },
                singleLine = true,
                trailingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (shown.isEmpty()) item { Text("None of your addresses match.", color = Muted) }
                items(shown, key = { it.id }) { place ->
                    SavedPlaceCard(vm, place, selected = place.id == picked, onClick = { picked = place.id }) {
                        RadioButton(selected = place.id == picked, onClick = null)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            WideButton(
                if (choice == null) "Pick an address" else "Use ${choice.name}",
                Icons.Filled.Check,
                enabled = choice != null,
                filled = true,
            ) { choice?.let(onUse) }
        }
    }
}

/** The sheet is a window of its own, and older Android gives those a white bar under the back button. */
@Composable
private fun DarkNavigationBar() {
    val view = LocalView.current
    val panel = MaterialTheme.colorScheme.surfaceContainerLow.toArgb()
    SideEffect {
        val window = generateSequence(view.parent) { it.parent }.filterIsInstance<DialogWindowProvider>().firstOrNull()?.window
            ?: return@SideEffect
        @Suppress("DEPRECATION")
        window.navigationBarColor = panel
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
    }
}

/** Asks what to call an address. A name that is already used replaces that address. */
@Composable
private fun SaveAddressDialog(vm: MainViewModel, place: SavedPlace, saved: List<SavedPlace>, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    val taken = saved.any { it.name.equals(name.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save address") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(SavedPlace.MAX_NAME) },
                    label = { Text("Name") },
                    placeholder = { Text("Such as Head office") },
                    singleLine = true,
                    supportingText = if (taken) ({ Text("You already have this name. Saving replaces that address.") }) else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallMap(vm, place.latitude, place.longitude, 320, Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        if (place.title.isNotBlank()) Text(place.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (place.address.isNotBlank()) {
                            Text(place.address, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
