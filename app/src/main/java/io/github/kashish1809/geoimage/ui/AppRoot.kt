package io.github.kashish1809.geoimage.ui

import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.kashish1809.geoimage.MainViewModel
import kotlinx.coroutines.delay
import io.github.kashish1809.geoimage.ui.theme.Muted

sealed interface Screen {
    data object Camera : Screen
    data object Gallery : Screen
    data class Viewer(val id: Long, val openedFrom: Screen) : Screen
    /** Adds an address to a photo picked from the phone's gallery or opened from the list. */
    data class EditStamp(val openedFrom: Screen) : Screen
    /** The user's own address for the camera's stamp. */
    data object Address : Screen
    data object Reports : Screen
    data object Settings : Screen
    data object Help : Screen
}

private val requestedPermissions = buildList {
    add(Manifest.permission.CAMERA)
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    add(Manifest.permission.RECORD_AUDIO)
    if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P) {
        add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
}

/** A short name for each screen, to remember where the user was and what each screen looked like. */
private fun keyOf(screen: Screen): String = when (screen) {
    Screen.Camera -> "camera"
    Screen.Gallery -> "gallery"
    is Screen.EditStamp -> "edit/${keyOf(screen.openedFrom)}"
    Screen.Address -> "address"
    Screen.Reports -> "reports"
    Screen.Settings -> "settings"
    Screen.Help -> "help"
    is Screen.Viewer -> "viewer/${screen.id}/${keyOf(screen.openedFrom)}"
}

private fun screenFor(key: String): Screen = when (key.substringBefore('/')) {
    "gallery" -> Screen.Gallery
    // The photo being edited isn't kept when Android closes the app, so that comes back as the screen before it.
    "edit" -> screenFor(key.substringAfter('/'))
    "address" -> Screen.Address
    "reports" -> Screen.Reports
    "settings" -> Screen.Settings
    "help" -> Screen.Help
    "viewer" -> {
        val (_, id, from) = key.split('/', limit = 3)
        Screen.Viewer(id.toLong(), screenFor(from))
    }
    else -> Screen.Camera
}

private val ScreenSaver = Saver<Screen, String>(save = { keyOf(it) }, restore = { screenFor(it) })

private fun parentOf(screen: Screen): Screen = when (screen) {
    is Screen.Viewer -> screen.openedFrom
    Screen.Help -> Screen.Settings
    is Screen.EditStamp -> screen.openedFrom
    else -> Screen.Camera
}

fun Context.hasPermission(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

fun Context.hasLocationPermission() =
    hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) || hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)

@Composable
fun GeoImageRoot(
    vm: MainViewModel = viewModel(),
    // True when the quick settings tile asked for the camera. [onCameraOpened] clears it.
    openCamera: Boolean = false,
    onCameraOpened: () -> Unit = {},
) {
    val context = LocalContext.current
    var cameraGranted by remember { mutableStateOf(context.hasPermission(Manifest.permission.CAMERA)) }
    var asked by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asked = true
        cameraGranted = context.hasPermission(Manifest.permission.CAMERA)
        if (context.hasLocationPermission()) vm.startLocationUpdates()
    }

    // GPS runs only while the app is on screen, and camera access is checked again on return.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    vm.enterForeground()
                    if (context.hasLocationPermission()) vm.startLocationUpdates()
                }
                Lifecycle.Event.ON_STOP -> vm.leaveForeground()
                // Camera access may have just been allowed in the phone's settings.
                Lifecycle.Event.ON_RESUME -> cameraGranted = context.hasPermission(Manifest.permission.CAMERA)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.checkLocation()
                delay(2_000L)
            }
        }
    }

    LaunchedEffect(Unit) {
        val missing = requestedPermissions.filterNot { context.hasPermission(it) }
        if (missing.isNotEmpty()) launcher.launch(missing.toTypedArray()) else asked = true
    }

    if (!cameraGranted) {
        PermissionScreen(
            asked = asked,
            onRequest = { launcher.launch(requestedPermissions.toTypedArray()) },
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                )
            }
        )
        return
    }

    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf<Screen>(Screen.Camera) }
    // Keeps each screen's scroll position, page and mode while another one is open on top of it.
    val states = rememberSaveableStateHolder()
    // [from] is the screen whose Back was tapped, so a quick double tap doesn't go back twice.
    fun goBack(from: Screen) {
        if (screen != from) return
        // A screen that is closed starts fresh the next time.
        states.removeState(keyOf(screen))
        screen = parentOf(screen)
    }
    BackHandler(enabled = screen != Screen.Camera) { goBack(screen) }

    // The tile goes straight to the camera, closing whatever screens were open on top of it.
    LaunchedEffect(openCamera) {
        if (!openCamera) return@LaunchedEffect
        var open = screen
        while (open != Screen.Camera) {
            states.removeState(keyOf(open))
            open = parentOf(open)
        }
        screen = Screen.Camera
        onCameraOpened()
    }

    val current = screen
    states.SaveableStateProvider(keyOf(current)) { when (current) {
        Screen.Camera -> CameraScreen(
            vm = vm,
            onOpenGallery = { screen = Screen.Gallery },
            onOpenReports = { screen = Screen.Reports },
            onOpenSettings = { screen = Screen.Settings },
            onOpenCapture = { screen = Screen.Viewer(it.id, Screen.Camera) },
            onOpenAddress = { screen = Screen.Address },
        )
        Screen.Address -> OwnAddressScreen(vm = vm, onBack = { goBack(current) })
        Screen.Gallery -> GalleryScreen(
            vm = vm,
            onBack = { goBack(current) },
            onOpen = { screen = Screen.Viewer(it.id, current) },
            onEdit = { screen = Screen.EditStamp(current) },
        )
        is Screen.EditStamp -> EditStampScreen(
            vm = vm,
            onDone = { saved, message ->
                if (screen == current) {
                    states.removeState(keyOf(current))
                    if (message != null) vm.galleryMessage.value = message
                    val from = current.openedFrom
                    screen = if (saved == null) {
                        from
                    } else {
                        // The photo opened from the list stays as it was; the new one is shown in its place.
                        if (from is Screen.Viewer) states.removeState(keyOf(from))
                        Screen.Viewer(saved.id, if (from is Screen.Viewer) from.openedFrom else from)
                    }
                }
            },
        )
        is Screen.Viewer -> ViewerScreen(
            vm = vm,
            recordId = current.id,
            onBack = { goBack(current) },
            onTakeAfter = { before ->
                vm.startAfter(before)
                states.removeState(keyOf(current))
                states.removeState(keyOf(current.openedFrom))
                screen = Screen.Camera
            },
            onAddAddress = { if (screen == current) screen = Screen.EditStamp(current) },
        )
        Screen.Reports -> ReportsScreen(
            vm = vm,
            onBack = { goBack(current) },
            onOpen = { screen = Screen.Viewer(it.id, current) },
        )
        Screen.Settings -> SettingsScreen(
            vm = vm,
            onBack = { goBack(current) },
            onOpenHelp = { screen = Screen.Help },
        )
        Screen.Help -> HelpScreen(onBack = { goBack(current) })
    } }
    UpdateDialog(vm)
}

@Composable
private fun PermissionScreen(asked: Boolean, onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("GeoImage needs your camera", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Spacer(Modifier.height(12.dp))
        Text(
            "Camera access takes the photos. Location adds the address, map and coordinates to each one. " +
                "Microphone is only used for video sound.",
            color = Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRequest) { Text("Allow access") }
        if (asked) {
            TextButton(onClick = onOpenSettings) { Text("Open app settings") }
        }
    }
}
