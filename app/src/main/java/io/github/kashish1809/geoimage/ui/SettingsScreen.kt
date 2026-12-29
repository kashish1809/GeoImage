@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.kashish1809.geoimage.ui

import io.github.kashish1809.geoimage.data.MapType
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.runtime.DisposableEffect
import io.github.kashish1809.geoimage.media.FolderImport
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import android.widget.Toast
import io.github.kashish1809.geoimage.ui.theme.LocalHighlight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import java.util.Locale
import io.github.kashish1809.geoimage.map.GoogleFreeTier
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.outlined.Payments
import android.app.Activity
import androidx.activity.result.IntentSenderRequest
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DriveFolderUpload
import androidx.compose.material.icons.outlined.Wifi
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import io.github.kashish1809.geoimage.backup.DriveAuth
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kashish1809.geoimage.BuildConfig
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.data.CoordinateFormat
import io.github.kashish1809.geoimage.data.CustomField
import io.github.kashish1809.geoimage.data.DateFormatOption
import io.github.kashish1809.geoimage.data.MapSource
import io.github.kashish1809.geoimage.data.PhotoQuality
import io.github.kashish1809.geoimage.data.TemperatureUnit
import io.github.kashish1809.geoimage.data.VideoQuality
import io.github.kashish1809.geoimage.map.MapThumbnailProvider
import io.github.kashish1809.geoimage.stamp.LogoPlacement
import io.github.kashish1809.geoimage.stamp.LogoSize
import io.github.kashish1809.geoimage.ui.theme.Muted
import io.github.kashish1809.geoimage.update.UpdateCheck
import io.github.kashish1809.geoimage.weather.OpenMeteo
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The pages inside Settings. [MAIN] is a short list of sections; each section opens its own page,
 * and a few of those open one more page. [parent] is where Back goes from each one.
 */
private enum class SettingsPage(val title: String) {
    MAIN("Settings"),
    STAMP("Stamp"),
    MAP("Map"),
    CAMERA("Camera"),
    ADDRESSES("My addresses"),
    ADDRESS_EDIT("Address"),
    SAVING("Saving"),
    BACKUP("Backup"),
    UPDATES("Updates"),
    ABOUT("Help and about"),
    THEME("Theme"),
    SIGN("Your sign"),
    FIELDS("Custom fields"),
    GOOGLE_KEY("Google Maps key");

    /** The page Back returns to. Written as a getter because an enum entry can't name a later one while it's being built. */
    val parent: SettingsPage
        get() = when (this) {
            MAIN -> MAIN
            SIGN, FIELDS -> STAMP
            GOOGLE_KEY -> MAP
            ADDRESS_EDIT -> ADDRESSES
            else -> MAIN
        }
}

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenHelp: () -> Unit = {}) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
    // On the one-page layout every section is on the first page, so Back always returns there.
    val backTo = if (s.settingsClassic && page != SettingsPage.ADDRESS_EDIT) SettingsPage.MAIN else page.parent
    // The saved address being changed, or 0 for a new one.
    var editing by rememberSaveable { mutableStateOf(0L) }
    val goBack = { if (page == SettingsPage.MAIN) onBack() else page = backTo }
    BackHandler(enabled = page != SettingsPage.MAIN) { page = backTo }
    val open: (SettingsPage) -> Unit = { page = it }
    if (page == SettingsPage.ADDRESS_EDIT) {
        SavedAddressPage(vm, s.savedPlaces.firstOrNull { it.id == editing }) { page = SettingsPage.ADDRESSES }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(page.title) },
                navigationIcon = { BackButton(goBack) },
                actions = {
                    if (page == SettingsPage.MAIN) {
                        LayoutSwitch(classic = s.settingsClassic) { v -> vm.updateSettings { it.copy(settingsClassic = v) } }
                    }
                    if (page == SettingsPage.ADDRESSES) {
                        IconButton(onClick = {
                            editing = 0L
                            page = SettingsPage.ADDRESS_EDIT
                        }) { Icon(Icons.Outlined.Add, contentDescription = "Add an address") }
                    }
                },
            )
        }
    ) { padding ->
        // A fresh scroll position for each page, so a new page always opens at its top.
        key(page) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                when (page) {
                    SettingsPage.MAIN ->
                        if (s.settingsClassic) ClassicPage(s, vm, open, onOpenHelp) else MainPage(s, vm, open)
                    SettingsPage.STAMP -> StampPage(s, vm, open)
                    SettingsPage.MAP -> MapPage(s, vm, open)
                    SettingsPage.CAMERA -> CameraPage(s, vm)
                    SettingsPage.ADDRESSES -> SavedAddresses(vm, s.savedPlaces) {
                        editing = it.id
                        page = SettingsPage.ADDRESS_EDIT
                    }
                    SettingsPage.ADDRESS_EDIT -> Unit
                    SettingsPage.SAVING -> SavingPage(s, vm)
                    SettingsPage.BACKUP -> BackupPage(s, vm, onOpenHelp)
                    SettingsPage.UPDATES -> UpdatesPage(s, vm)
                    SettingsPage.ABOUT -> AboutPage(s, onOpenHelp)
                    SettingsPage.SIGN -> SignPage(s, vm)
                    SettingsPage.FIELDS -> FieldsPage(s, vm)
                    SettingsPage.THEME -> {
                        Spacer(Modifier.height(8.dp))
                        ThemeSettings(s, vm)
                    }
                    SettingsPage.GOOGLE_KEY -> {
                        Spacer(Modifier.height(12.dp))
                        GoogleKeyField(vm, s.googleApiKey, onOpenHelp)
                    }
                }
            }
        }
    }
}

/**
 * Two small buttons at the top right of Settings: sections (the tidy first page with one row per section)
 * or everything on one page, the way Settings looked before.
 */
@Composable
private fun LayoutSwitch(classic: Boolean, onChange: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.padding(end = 8.dp)) {
        SegmentedButton(
            selected = !classic,
            onClick = { onChange(false) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            icon = {},
        ) { Icon(Icons.Outlined.GridView, contentDescription = "Show settings in sections", modifier = Modifier.size(18.dp)) }
        SegmentedButton(
            selected = classic,
            onClick = { onChange(true) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            icon = {},
        ) { Icon(Icons.AutoMirrored.Outlined.ViewList, contentDescription = "Show all settings on one page", modifier = Modifier.size(18.dp)) }
    }
}

/** Every section one after another on a single page, each under its own heading. */
@Composable
private fun ClassicPage(s: AppSettings, vm: MainViewModel, open: (SettingsPage) -> Unit, onOpenHelp: () -> Unit) {
    SectionHeading("Stamp")
    StampPage(s, vm, open)
    SectionHeading("Map")
    MapPage(s, vm, open)
    SectionHeading("Camera")
    CameraPage(s, vm)
    SectionHeading("Addresses")
    SettingsGroup("Saved") { MyAddressesRow(s, open) }
    SectionHeading("Saving")
    SavingPage(s, vm)
    SectionHeading("Backup")
    BackupPage(s, vm, onOpenHelp)
    SectionHeading("Look")
    Spacer(Modifier.height(8.dp))
    ThemeSettings(s, vm)
    SectionHeading("Updates")
    UpdatesPage(s, vm)
    SectionHeading("Help and about")
    AboutPage(s, onOpenHelp)
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(top = 24.dp, bottom = 4.dp),
    )
}

/** The first page: one row per section, each with a short line saying how it's set now. */
@Composable
private fun MainPage(s: AppSettings, vm: MainViewModel, open: (SettingsPage) -> Unit) {
    val drive by vm.driveState.collectAsStateWithLifecycle()

    SettingsGroup("Photos") {
        NavRow("Stamp", Icons.Outlined.Approval, subtitle = "Date format, coordinates, sign and fields") {
            open(SettingsPage.STAMP)
        }
        NavRow("Map", Icons.Outlined.Map, subtitle = mapSummary(s)) { open(SettingsPage.MAP) }
        NavRow("Camera", Icons.Outlined.PhotoCamera, subtitle = "Volume shutter, shutter sound, level line") {
            open(SettingsPage.CAMERA)
        }
        MyAddressesRow(s, open)
        NavRow(
            "Saving",
            Icons.Outlined.Folder,
            subtitle = "${s.photoQuality.label.substringBefore(" (")} quality · Pictures/${s.folderName}",
        ) { open(SettingsPage.SAVING) }
    }

    SettingsGroup("App") {
        NavRow(
            "Backup",
            Icons.Outlined.Backup,
            subtitle = when {
                !s.autoUploadDrive -> "Drive auto upload off"
                drive.needsSignIn -> "Drive auto upload: sign in again"
                drive.waiting > 0 -> "Drive auto upload on · ${drive.waiting} waiting"
                else -> "Drive auto upload on"
            },
        ) { open(SettingsPage.BACKUP) }
        NavRow(
            "Look",
            Icons.Outlined.Palette,
            subtitle = "${s.appPalette.label} colours, ${s.appFont.label.substringBefore(" (").lowercase()} font",
        ) { open(SettingsPage.THEME) }
        NavRow(
            "Updates",
            Icons.Outlined.SystemUpdate,
            subtitle = "Version ${BuildConfig.VERSION_NAME} · " + if (s.autoCheckUpdates) "checks daily" else "auto check off",
        ) { open(SettingsPage.UPDATES) }
        NavRow("Help and about", Icons.Outlined.Info, subtitle = "Guides, version and credits") {
            open(SettingsPage.ABOUT)
        }
    }
}

@Composable
private fun MyAddressesRow(s: AppSettings, open: (SettingsPage) -> Unit) {
    val count = s.savedPlaces.size
    NavRow(
        "My addresses",
        Icons.Outlined.Bookmarks,
        subtitle = if (count == 0) "Save places you use often" else "$count saved",
    ) { open(SettingsPage.ADDRESSES) }
}

/** A short line for the Map row: where maps come from and which kind is used, like "OpenStreetMap · Road". */
private fun mapSummary(s: AppSettings): String = when {
    s.mapSource == MapSource.GOOGLE && s.googleApiKey.isBlank() -> "Google Maps · key not added yet"
    else -> "${s.mapSource.label.substringBefore(" (")} · ${s.mapTypeInUse.label}"
}

/** What goes on the stamp, and how dates and coordinates are written. */
@Composable
private fun StampPage(s: AppSettings, vm: MainViewModel, open: (SettingsPage) -> Unit) {
    val logo by vm.logo.collectAsStateWithLifecycle()
    fun update(change: AppSettings.() -> AppSettings) = vm.updateSettings { it.change() }

    SettingsGroup("On the stamp") {
        SettingRow(
            "Your sign",
            Icons.Outlined.Image,
            subtitle = when {
                logo == null -> "Add a logo or road sign to the stamp"
                s.useLogo -> "On, ${s.logoPlacement.label.lowercase()}"
                else -> "Off"
            },
            onClick = { open(SettingsPage.SIGN) },
        ) {
            Switch(checked = s.useLogo && logo != null, enabled = logo != null, onCheckedChange = { v -> update { copy(useLogo = v) } })
        }
        val shownFields = s.customFields.count { it.line.isNotBlank() }
        NavRow(
            "Custom fields",
            Icons.Outlined.Badge,
            subtitle = if (shownFields == 0) "Project, site, employee ID and more" else "$shownFields on the stamp",
        ) { open(SettingsPage.FIELDS) }
        SwitchRow(
            "GeoImage watermark",
            s.showBrand,
            Icons.Outlined.Approval,
            subtitle = "The GeoImage logo and name on each stamp",
        ) { v -> update { copy(showBrand = v) } }
        SwitchRow(
            "Weather",
            s.showWeather,
            Icons.Outlined.WbCloudy,
            subtitle = "Temperature, sky, wind and humidity",
        ) { v -> update { copy(showWeather = v) } }
        if (s.showWeather) {
            ChoiceSettingRow("Units", TemperatureUnit.entries, s.temperatureUnit, { it.label }, Icons.Outlined.Thermostat) {
                update { copy(temperatureUnit = it) }
            }
        }
    }

    SettingsGroup("Format") {
        ChoiceSettingRow("Date format", DateFormatOption.entries, s.dateFormat, { it.label }, Icons.Outlined.CalendarMonth) {
            update { copy(dateFormat = it) }
        }
        SwitchRow("24-hour clock", s.use24Hour, Icons.Outlined.Schedule) { v -> update { copy(use24Hour = v) } }
        ChoiceSettingRow("Coordinates", CoordinateFormat.entries, s.coordinateFormat, { it.label }, Icons.Outlined.MyLocation) {
            update { copy(coordinateFormat = it) }
        }
    }
}

/** Where the map and address come from (with the Google key and its usage), and how the map looks. */
@Composable
private fun MapPage(s: AppSettings, vm: MainViewModel, open: (SettingsPage) -> Unit) {
    fun update(change: AppSettings.() -> AppSettings) = vm.updateSettings { it.change() }
    var mapTypeOpen by remember { mutableStateOf(false) }

    SettingsGroup("Source") {
        ChoiceSettingRow("Map and address from", MapSource.entries, s.mapSource, { it.label }, Icons.Outlined.Public) {
            update { copy(mapSource = it) }
        }
        if (s.mapSource == MapSource.GOOGLE) {
            NavRow(
                "Google Maps key",
                Icons.Outlined.Key,
                subtitle = if (s.googleApiKey.isBlank()) "Not added yet, so OpenStreetMap is used" else "Saved on this phone",
            ) { open(SettingsPage.GOOGLE_KEY) }
            if (s.googleApiKey.isNotBlank()) GoogleUsageRows(s, vm)
        }
    }

    SettingsGroup("Map on the stamp") {
        SettingRow("Map type", Icons.Outlined.Layers, subtitle = s.mapTypeInUse.label, onClick = { mapTypeOpen = true })
        // The free terrain map isn't drawn any closer than this.
        val closest = if (s.mapTypeInUse == MapType.TERRAIN && s.googleKeyInUse == null) MapThumbnailProvider.TERRAIN_MAX_ZOOM else 19
        val zoom = s.mapZoom.coerceAtMost(closest)
        SettingRow("Zoom", Icons.Outlined.ZoomIn, subtitle = "$zoom, ${zoomHint(zoom)}")
        Slider(
            value = zoom.toFloat(),
            onValueChange = { v -> update { copy(mapZoom = v.roundToInt()) } },
            valueRange = 12f..closest.toFloat(),
            steps = closest - 12 - 1,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    if (mapTypeOpen) MapTypeDialog(vm, s) { mapTypeOpen = false }
}

/** How the camera behaves while taking pictures. */
@Composable
private fun CameraPage(s: AppSettings, vm: MainViewModel) {
    fun update(change: AppSettings.() -> AppSettings) = vm.updateSettings { it.change() }

    SettingsGroup("While shooting") {
        SwitchRow("Volume buttons take the picture", s.volumeShutter, Icons.Outlined.PhotoCamera) { v -> update { copy(volumeShutter = v) } }
        SwitchRow("Shutter sound", s.shutterSound, Icons.AutoMirrored.Outlined.VolumeUp) { v -> update { copy(shutterSound = v) } }
        SwitchRow("Level line", s.showLevel, Icons.Outlined.Straighten, subtitle = "Shows when the phone is tilted") { v ->
            update { copy(showLevel = v) }
        }
    }
}

/** Photo and video quality, and what is kept where. */
@Composable
private fun SavingPage(s: AppSettings, vm: MainViewModel) {
    fun update(change: AppSettings.() -> AppSettings) = vm.updateSettings { it.change() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    fun scanFolder() {
        scanning = true
        scope.launch {
            val added = vm.importFolder()
            scanning = false
            val text = when (added) {
                null -> "GeoImage is already looking in your folder. Check Preview in a moment."
                0 -> "No earlier photos to add"
                else -> "Added $added earlier ${if (added == 1) "capture" else "captures"}"
            }
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }
    val askFolderAccess = rememberEarlierPhotosAccess { granted ->
        if (granted) {
            scanFolder()
        } else {
            Toast.makeText(context, "GeoImage can't show those photos without access to photos and videos.", Toast.LENGTH_LONG).show()
        }
    }

    SettingsGroup("Quality") {
        ChoiceSettingRow("Photo quality", PhotoQuality.entries, s.photoQuality, { it.label }, Icons.Outlined.HighQuality) {
            update { copy(photoQuality = it) }
        }
        ChoiceSettingRow("Video quality", VideoQuality.entries, s.videoQuality, { it.label }, Icons.Outlined.Videocam) {
            update { copy(videoQuality = it) }
        }
    }

    SettingsGroup("Files") {
        SwitchRow(
            "Keep a copy without the stamp",
            s.keepOriginal,
            Icons.Outlined.PhotoLibrary,
        ) { v -> update { copy(keepOriginal = v) } }
        SwitchRow(
            "Stamp animation",
            s.stampAnimation,
            Icons.Outlined.Approval,
            subtitle = "Plays while photos from your gallery are stamped",
        ) { v -> update { copy(stampAnimation = v) } }
        SettingRow("Folder", Icons.Outlined.Folder, subtitle = "Pictures/${s.folderName} and Movies/${s.folderName}")
        SettingRow(
            "Show earlier photos",
            Icons.Outlined.PhotoLibrary,
            subtitle = if (scanning) "Looking in your GeoImage folder…" else "Adds photos from your GeoImage folder that aren't in Preview, such as those from before a reinstall",
            enabled = !scanning,
            onClick = {
                askFolderAccess()
            },
        )
    }
}

/**
 * Backing up by hand, and automatic uploads to Google Drive. The Google sign-in launcher lives
 * here, so this page must stay on screen while the sign-in runs.
 */
@Composable
private fun BackupPage(s: AppSettings, vm: MainViewModel, onOpenHelp: () -> Unit) {
    val context = LocalContext.current
    val records by vm.records.collectAsStateWithLifecycle()
    val drive by vm.driveState.collectAsStateWithLifecycle()
    var signingIn by remember { mutableStateOf(false) }

    fun signInFailed(e: Exception?) {
        signingIn = false
        val code = (e as? ApiException)?.statusCode
        // Google answers "developer error" when this app's key fingerprint isn't registered yet.
        val text = if (code == CommonStatusCodes.DEVELOPER_ERROR) {
            "Google sign-in isn't set up for this copy of GeoImage yet. See Help, Google Drive uploads."
        } else {
            "Couldn't sign in to Google${e?.message?.let { ": $it" } ?: ""}"
        }
        Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        signingIn = false
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        try {
            val auth = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data)
            if (auth.accessToken != null) vm.driveAuthorized()
        } catch (e: ApiException) {
            signInFailed(e)
        }
    }

    // Google can answer after this page is closed, and the sign-in screen can't open from there.
    val onScreen = remember { AtomicBoolean(true) }
    DisposableEffect(Unit) { onDispose { onScreen.set(false) } }

    fun connectDrive() {
        signingIn = true
        Identity.getAuthorizationClient(context).authorize(DriveAuth.request())
            .addOnSuccessListener { auth ->
                val pending = auth.pendingIntent
                if (!onScreen.get()) return@addOnSuccessListener
                if (auth.hasResolution() && pending != null) {
                    consent.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                } else {
                    signingIn = false
                    vm.driveAuthorized()
                }
            }
            .addOnFailureListener { if (onScreen.get()) signInFailed(it) }
    }

    SettingsGroup("One-time backup") {
        SettingRow(
            "Back up now",
            Icons.Outlined.Backup,
            subtitle = if (records.isEmpty()) "Nothing to back up yet" else
                "Send all ${records.size} captures to Google Drive or another cloud app",
            enabled = records.isNotEmpty(),
            onClick = { shareRecords(context, records.sortedBy { it.timestamp }, "Back up ${records.size} captures") },
        )
    }

    SettingsGroup("Google Drive") {
        SettingRow(
            "Auto upload to Google Drive",
            Icons.Outlined.CloudUpload,
            subtitle = when {
                signingIn -> "Signing in…"
                !s.autoUploadDrive -> "Uploads each photo and video to a GeoImage folder in your Drive"
                drive.needsSignIn -> "Sign in again to carry on. Tap here."
                drive.problem != null && drive.waiting > 0 -> "${drive.waiting} waiting. ${drive.problem?.text}"
                drive.waiting > 0 -> "${drive.waiting} waiting to upload" + if (s.driveWifiOnly) ", on Wi-Fi" else ""
                drive.uploaded > 0 -> "On. ${drive.uploaded} uploaded so far"
                else -> "On. New captures go to the GeoImage folder in your Drive"
            },
            enabled = !signingIn,
            onClick = { if (s.autoUploadDrive && drive.needsSignIn) connectDrive() },
        ) {
            Switch(
                checked = s.autoUploadDrive,
                enabled = !signingIn,
                onCheckedChange = { on -> if (on) connectDrive() else vm.stopDriveUploads() },
            )
        }
        if (!s.autoUploadDrive) {
            NavRow("Setting up Drive uploads", Icons.AutoMirrored.Outlined.HelpOutline, subtitle = "A one-time Google setup, in Help", onClick = onOpenHelp)
        }
        if (s.autoUploadDrive) {
            SwitchRow("Upload on Wi-Fi only", s.driveWifiOnly, Icons.Outlined.Wifi) { v -> vm.setDriveWifiOnly(v) }
            SettingRow(
                "Upload earlier captures",
                Icons.Outlined.DriveFolderUpload,
                subtitle = "Adds the ${records.size} captures already in GeoImage. Ones already uploaded are sent again.",
                enabled = records.isNotEmpty(),
                onClick = {
                    vm.uploadAllToDrive()
                    Toast.makeText(context, "Uploading ${records.size} captures to Drive", Toast.LENGTH_SHORT).show()
                },
            )
        }
    }
}

/** Whether GeoImage looks for new versions by itself, and a button to look right now. */
@Composable
private fun UpdatesPage(s: AppSettings, vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    SettingsGroup("From GitHub") {
        SwitchRow(
            "Check for updates",
            s.autoCheckUpdates,
            Icons.Outlined.SystemUpdate,
            subtitle = "Once a day, from the GitHub releases page",
        ) { v -> vm.updateSettings { it.copy(autoCheckUpdates = v) } }
        SettingRow(
            if (checking) "Checking…" else "Check now",
            Icons.Outlined.Refresh,
            subtitle = result ?: "You have version ${BuildConfig.VERSION_NAME}",
            enabled = !checking,
            onClick = {
                checking = true
                scope.launch {
                    result = when (val r = vm.checkForUpdatesNow()) {
                        is UpdateCheck.Found -> "Version ${r.update.version} is out"
                        UpdateCheck.UpToDate -> "You have the newest version, ${BuildConfig.VERSION_NAME}"
                        UpdateCheck.NoReleases -> "No public release on GitHub yet"
                        UpdateCheck.Offline -> "Couldn't reach GitHub. Check the internet connection."
                    }
                    checking = false
                }
            },
        )
    }
}

/** The help guides, and the app's version with the map and weather credits. */
@Composable
private fun AboutPage(s: AppSettings, onOpenHelp: () -> Unit) {
    SettingsGroup("Help") {
        NavRow("Help and guides", Icons.AutoMirrored.Outlined.HelpOutline, onClick = onOpenHelp)
    }
    SettingsGroup("About") {
        SettingRow("GeoImage ${BuildConfig.VERSION_NAME}", Icons.Outlined.Info, subtitle = credits(s))
    }
}

private fun credits(s: AppSettings): String = buildList {
    if (s.usesGoogle) {
        add("Maps and addresses ${MapThumbnailProvider.GOOGLE_CREDIT}")
    } else {
        add("Map data ${BuildConfig.TILE_ATTRIBUTION}")
        add("Terrain ${BuildConfig.TERRAIN_ATTRIBUTION}")
        if (BuildConfig.SATELLITE_ATTRIBUTION.isNotBlank()) add("Satellite imagery ${BuildConfig.SATELLITE_ATTRIBUTION}")
        add("Addresses from your phone's built-in geocoder")
    }
    if (s.showWeather) add(OpenMeteo.CREDIT)
}.joinToString("\n")

@Composable
private fun SignPage(s: AppSettings, vm: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val logo by vm.logo.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                if (!vm.setLogo(uri)) Toast.makeText(context, "That picture could not be opened", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val choose = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    Spacer(Modifier.height(12.dp))
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(16.dp))
                    // A checker-like grey, so see-through parts of the picture are easy to spot.
                    .background(Color(0xFF3A3A3A)),
                contentAlignment = Alignment.Center,
            ) {
                val current = logo
                if (current != null) {
                    Image(current.asImageBitmap(), contentDescription = "Your sign", modifier = Modifier.padding(10.dp).fillMaxSize())
                } else {
                    Text("No sign yet", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = choose) { Text(if (logo == null) "Choose a picture" else "Change") }
                if (logo != null) OutlinedButton(onClick = { vm.removeLogo() }) { Text("Remove") }
            }
        }
    }
    SettingsGroup("On the stamp") {
        SwitchRow("Show my sign", s.useLogo && logo != null, enabled = logo != null) { v -> vm.updateSettings { it.copy(useLogo = v) } }
        ChoiceSettingRow("Size", LogoSize.entries, s.logoSize, { it.label }, enabled = logo != null) { v ->
            vm.updateSettings { it.copy(logoSize = v) }
        }
        ChoiceSettingRow("Position", LogoPlacement.entries, s.logoPlacement, { it.label }, enabled = logo != null) { v ->
            vm.updateSettings { it.copy(logoPlacement = v) }
        }
    }
    Text(
        "A PNG with a see-through background looks best, such as a road sign or your company's mark. " +
            "The Banner and Minimal designs keep the sign on the right.",
        color = Muted,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(12.dp),
    )
}

@Composable
private fun FieldsPage(s: AppSettings, vm: MainViewModel) {
    val fields = s.customFields
    fun save(next: List<CustomField>) = vm.updateSettings { it.copy(customFields = next) }

    Text(
        "Each field is a line on the stamp, under the place name. Turn one off to keep it for later.",
        color = Muted,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
    )
    fields.forEachIndexed { index, field ->
        // Changes one field in the newest list, so two quick edits don't undo each other.
        fun edit(transform: (CustomField) -> CustomField) = vm.updateSettings { st ->
            st.copy(customFields = st.customFields.toMutableList().also { if (index < it.size) it[index] = transform(it[index]) })
        }
        // Each box keeps its own text, so typing fast doesn't lose letters or move the cursor.
        // It starts again from the saved field when a field is added or deleted.
        key(index, fields.size) {
            var labelText by rememberSaveable { mutableStateOf(field.label) }
            var valueText by rememberSaveable { mutableStateOf(field.value) }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Field ${index + 1}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Switch(checked = field.enabled, onCheckedChange = { v -> edit { it.copy(enabled = v) } })
                        IconButton(onClick = { vm.updateSettings { st -> st.copy(customFields = st.customFields.filterIndexed { i, _ -> i != index }) } }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete field ${index + 1}")
                        }
                    }
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { v ->
                            val next = v.take(CustomField.MAX_LENGTH)
                            labelText = next
                            edit { it.copy(label = next) }
                        },
                        label = { Text("Name, such as Project") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (labelText.isBlank()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CustomField.SUGGESTED_LABELS.forEach { name ->
                                SuggestionChip(onClick = {
                                    labelText = name
                                    edit { it.copy(label = name) }
                                }, label = { Text(name) })
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { v ->
                            val next = v.take(CustomField.MAX_LENGTH)
                            valueText = next
                            edit { it.copy(value = next) }
                        },
                        label = { Text("What it says, such as Office Tower") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (field.line.isNotBlank()) {
                        Text("On the stamp: ${field.line}", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
    if (fields.size < CustomField.MAX) {
        TextButton(onClick = { save(fields + CustomField("", "")) }) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Add a field")
        }
    } else {
        Text("That's the most a stamp can hold.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
    }
}

/** Where the user pastes their Google key. It's saved, and checked with Google, on Save. */
@Composable
private fun GoogleKeyField(vm: MainViewModel, savedKey: String, onOpenHelp: () -> Unit) {
    var text by rememberSaveable(savedKey) { mutableStateOf(savedKey) }
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    OutlinedTextField(
        value = text,
        onValueChange = { text = it.trim(); result = null },
        label = { Text("Google Maps API key") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            enabled = !checking && text.isNotBlank(),
            onClick = {
                val key = text.trim()
                vm.updateSettings { it.copy(googleApiKey = key) }
                checking = true
                result = null
                scope.launch {
                    val problem = vm.checkGoogleKey(key)
                    result = problem ?: "The key works."
                    checking = false
                }
            },
        ) { Text(if (checking) "Checking…" else "Save and check") }
        if (savedKey.isNotBlank()) {
            TextButton(onClick = {
                text = ""
                result = null
                vm.updateSettings { it.copy(googleApiKey = "") }
            }) { Text("Remove key") }
        }
    }
    result?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    Text(
        "Until a key is saved, OpenStreetMap and your phone's address lookup are used. " +
            "The key stays on this phone and is left out of backups.",
        color = Muted,
        style = MaterialTheme.typography.bodySmall,
    )
    TextButton(onClick = onOpenHelp) { Text("How do I get a key?") }
}

private fun zoomHint(z: Int) = when {
    z <= 13 -> "town"
    z <= 15 -> "neighbourhood"
    z <= 17 -> "street"
    else -> "building"
}

/**
 * How many map pictures and address lookups GeoImage has asked Google for this month, as bars
 * against Google's free allowance, so a paid key never brings a surprise bill.
 */
@Composable
private fun GoogleUsageRows(s: AppSettings, vm: MainViewModel) {
    val counts by vm.googleCounts.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshGoogleCounts() }
    val tier = s.googleFreeTier
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Google requests this month", style = MaterialTheme.typography.bodyLarge)
        UsageBar("Maps", counts.maps, tier.freePerMonth)
        UsageBar("Addresses", counts.addresses, tier.freePerMonth)
        val cost = tier.costOf(counts)
        Text(
            if (cost > 0) String.format(Locale.US, "About US$%.2f over the free allowance so far.", cost)
            else "Within Google's free allowance. Counts this phone only; Google Cloud console has the full count.",
            style = MaterialTheme.typography.bodySmall,
            color = if (cost > 0) MaterialTheme.colorScheme.error else Muted,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
    ChoiceSettingRow("Free allowance", GoogleFreeTier.entries, tier, { "${it.label}, ${String.format(Locale.US, "%,d", it.freePerMonth)} a month each" }, Icons.Outlined.Payments) {
        vm.updateSettings { st -> st.copy(googleFreeTier = it) }
    }
}

@Composable
private fun UsageBar(label: String, used: Int, free: Int) {
    val share = (used.toFloat() / free).coerceIn(0f, 1f)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(
            String.format(Locale.US, "%,d of %,d free", used, free),
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
    }
    LinearProgressIndicator(
        progress = { share },
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        color = when {
            used > free -> MaterialTheme.colorScheme.error
            share > 0.8f -> MaterialTheme.colorScheme.tertiary
            else -> LocalHighlight.current
        },
    )
}
