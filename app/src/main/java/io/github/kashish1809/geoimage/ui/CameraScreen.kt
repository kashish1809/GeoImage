package io.github.kashish1809.geoimage.ui

import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import io.github.kashish1809.geoimage.route.RouteMath
import android.annotation.SuppressLint
import android.content.Context
import android.content.ContextWrapper
import android.media.MediaActionSound
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.OrientationEventListener
import android.view.Surface
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.outlined.Share
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Timer10
import androidx.compose.material.icons.filled.Timer3
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.style.TextOverflow
import io.github.kashish1809.geoimage.data.CaptureRecord
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import io.github.kashish1809.geoimage.MainActivity
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.camera.CameraController
import io.github.kashish1809.geoimage.camera.ExposureRange
import io.github.kashish1809.geoimage.camera.hasUsableVideo
import io.github.kashish1809.geoimage.camera.problem
import io.github.kashish1809.geoimage.data.AspectOption
import io.github.kashish1809.geoimage.data.FlashOption
import io.github.kashish1809.geoimage.data.TimerOption
import io.github.kashish1809.geoimage.stamp.StampPosition
import io.github.kashish1809.geoimage.ui.theme.LocalHighlight
import io.github.kashish1809.geoimage.ui.theme.Muted
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** Listed in the order they show on screen: Video, Photo, then Reports after them. */
enum class CaptureMode(val label: String) {
    VIDEO("Video"),
    PHOTO("Photo"),
}

/** More full-size photos than this waiting to be saved could use up the phone's memory. */
private const val MAX_PHOTOS_WAITING = 2

private enum class CameraDialog { NOTE, ADDRESS, STORAGE, TEMPLATE }

@Composable
fun CameraScreen(
    vm: MainViewModel,
    onOpenGallery: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCapture: (CaptureRecord) -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val settings by vm.settings.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val locationIssue by vm.locationIssue.collectAsStateWithLifecycle()
    val stampAtTop = settings.stampPosition == StampPosition.TOP
    // Only whether a route is recording: the distance is read by the label itself, so a new point
    // redraws that label and not the whole camera screen.
    val routeOn by vm.routeRecording.collectAsStateWithLifecycle()
    val locked by vm.locationLocked.collectAsStateWithLifecycle()
    fun toggleLock() {
        when {
            locked -> vm.unlockLocation()
            vm.lockLocation() -> Toast.makeText(context, "Location locked. Every photo keeps this position until you unlock it.", Toast.LENGTH_LONG).show()
            else -> Toast.makeText(context, "Wait for a GPS position first, then lock it", Toast.LENGTH_SHORT).show()
        }
    }
    // Set while lining up an after photo with an earlier one.
    val before by vm.afterFor.collectAsStateWithLifecycle()
    var ghostAlpha by rememberSaveable { mutableFloatStateOf(0.4f) }
    var confirmStopRoute by remember { mutableStateOf(false) }
    fun beginRoute() {
        if (!vm.startRoute()) {
            Toast.makeText(context, "Allow precise location for GeoImage to record a route", Toast.LENGTH_LONG).show()
        }
    }
    // The notification that shows the route is recording needs this on Android 13 and newer. The
    // route records either way, so the answer only decides whether the notification is shown.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        beginRoute()
    }
    fun toggleRoute() {
        when {
            routeOn -> confirmStopRoute = true
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED -> askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> beginRoute()
        }
    }
    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                if (!vm.setLogo(uri)) Toast.makeText(context, "That picture could not be opened", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val controller = remember { CameraController(context) }
    DisposableEffect(controller) {
        controller.stampProvider = { width, ref, height -> vm.stampBitmapFor(width, ref, height) }
        onDispose { controller.release() }
    }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var mode by rememberSaveable { mutableStateOf(CaptureMode.PHOTO) }
    var lensFacing by rememberSaveable { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var exposureRange by remember { mutableStateOf<ExposureRange?>(null) }
    var exposureIndex by remember { mutableIntStateOf(0) }
    var hasFlash by remember { mutableStateOf(true) }
    var showExposure by remember { mutableStateOf(false) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    DisposableEffect(controller) {
        controller.onZoomChanged = { min, max, ratio ->
            minZoom = min
            maxZoom = max
            zoom = ratio
        }
        onDispose { controller.onZoomChanged = null }
    }
    DisposableEffect(controller) {
        controller.onCameraError = { code ->
            val text = when (code) {
                CameraState.ERROR_CAMERA_IN_USE, CameraState.ERROR_MAX_CAMERAS_IN_USE ->
                    "Another app is using the camera. Close it and come back."
                else -> "The camera could not start. Try again in a moment."
            }
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        }
        onDispose { controller.onCameraError = null }
    }
    var recording by remember { mutableStateOf(false) }
    // A video was asked to start but the camera hasn't said it started yet.
    var starting by remember { mutableStateOf(false) }
    var recordedSeconds by remember { mutableLongStateOf(0L) }
    var busy by remember { mutableStateOf(false) }
    val photosSaving by vm.photosSaving.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<CameraDialog?>(null) }
    var countdown by remember { mutableIntStateOf(0) }
    val captureFlash = remember { Animatable(0f) }
    val shutterSound = remember { MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK) } }
    // A recording can end just after this screen closes, and playing a released sound crashes.
    val soundReady = remember { AtomicBoolean(true) }
    DisposableEffect(shutterSound) {
        onDispose {
            soundReady.set(false)
            shutterSound.release()
        }
    }
    fun playSound(sound: Int) {
        if (settings.shutterSound && soundReady.get()) shutterSound.play(sound)
    }
    var countdownJob by remember { mutableStateOf<Job?>(null) }
    val videoMode = mode == CaptureMode.VIDEO
    // Where the last tap was, with its time so that tapping the same spot again shows it again.
    var focusMark by remember { mutableStateOf<Pair<Offset, Long>?>(null) }
    LaunchedEffect(focusMark) {
        if (focusMark != null) {
            delay(800L)
            focusMark = null
        }
    }

    LaunchedEffect(lensFacing, settings.aspectRatio, videoMode, settings.videoQuality) {
        try {
            controller.bind(lifecycleOwner, previewView, lensFacing, settings.aspectRatio, videoMode, settings.flashMode, settings.videoQuality)
            zoom = 1f
            hasFlash = controller.hasFlash()
            exposureRange = controller.exposureRange()
            exposureIndex = 0
        } catch (e: CancellationException) {
            // The camera is being set up again, or the screen closed. Nothing went wrong.
            throw e
        } catch (e: Exception) {
            Toast.makeText(context, "Camera could not start: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(settings.flashMode) { controller.setFlash(settings.flashMode) }
    // Switching mode or camera stops a running self-timer.
    LaunchedEffect(mode, lensFacing) {
        countdownJob?.cancel()
        countdownJob = null
        countdown = 0
    }
    LaunchedEffect(stampAtTop) { controller.stampAtTop = stampAtTop }
    LaunchedEffect(settings.stampAlign) { controller.stampAlign = settings.stampAlign }
    DisposableEffect(view, recording) {
        view.keepScreenOn = recording
        onDispose { view.keepScreenOn = false }
    }

    // How far the on-screen stamp and icons turn so they read upright, like the saved photo.
    var uiRotation by remember { mutableIntStateOf(0) }
    var iconTurn by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(uiRotation) { iconTurn = shortestTurn(iconTurn, uiRotation) }
    val iconAngle by animateFloatAsState(iconTurn, tween(durationMillis = 250), label = "iconTurn")

    DisposableEffect(controller) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val rotation = when (orientation) {
                    in 45 until 135 -> Surface.ROTATION_270
                    in 135 until 225 -> Surface.ROTATION_180
                    in 225 until 315 -> Surface.ROTATION_90
                    else -> Surface.ROTATION_0
                }
                controller.setTargetRotation(rotation)
                // Zero on phones. Some tablets are sideways by nature, so their screen is already turned.
                uiRotation = uprightDegrees((rotation - (view.display?.rotation ?: 0) + 4) % 4)
            }
        }
        listener.enable()
        onDispose { listener.disable() }
    }

    fun takePhotoNow() {
        if (busy || photosSaving >= MAX_PHOTOS_WAITING) return
        busy = true
        val share = settings.shareAfterCapture
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        playSound(MediaActionSound.SHUTTER_CLICK)
        scope.launch {
            captureFlash.snapTo(0.8f)
            captureFlash.animateTo(0f, tween(durationMillis = 220))
        }
        scope.launch {
            // Only this photo's own capture may clear the flag; the next one can start before it's saved.
            var capturing = true
            try {
                // A camera that breaks mid-photo may never answer, and the buttons wait for it.
                val photo = withTimeoutOrNull(CAPTURE_TIMEOUT_MS) { controller.takePhoto() }
                    ?: throw IllegalStateException("the camera didn't answer. Try again")
                // The photo is safe in memory, so the next one can be taken while this one is saved.
                capturing = false
                busy = false
                val beforeRecord = vm.afterFor.value
                if (beforeRecord != null) {
                    Toast.makeText(context, "Making the before and after picture…", Toast.LENGTH_SHORT).show()
                    val result = vm.saveAfterPhoto(photo, beforeRecord)
                    if (result.combined != null) {
                        // Opening it would cut short a video started in the meantime.
                        if (controller.isRecording) {
                            Toast.makeText(context, "Before and after picture saved to Preview", Toast.LENGTH_SHORT).show()
                        } else {
                            onOpenCapture(result.combined)
                        }
                    } else {
                        Toast.makeText(context, "The after photo is saved, but the before and after picture couldn't be made: ${result.problem}", Toast.LENGTH_LONG).show()
                    }
                    return@launch
                }
                val record = vm.savePhoto(photo)
                if (share) {
                    shareRecord(context, record)
                } else {
                    Toast.makeText(context, "Saved to Pictures/${settings.folderName}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: CancellationException) {
                // The screen closed. Saving carries on without it.
                throw e
            } catch (e: Exception) {
                Toast.makeText(context, "Photo not saved: ${e.message}", Toast.LENGTH_LONG).show()
            } catch (e: OutOfMemoryError) {
                Toast.makeText(context, "Photo not saved: not enough memory. Close other apps and try again.", Toast.LENGTH_LONG).show()
            } finally {
                if (capturing) busy = false
            }
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        countdown = 0
    }

    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val tallFrame = settings.aspectRatio == AspectOption.RATIO_16_9
    // At 16:9 the picture starts at the very top of the screen, behind the status bar and the top
    // bar, so it ends higher up and the stamp at its bottom clears the mode names.
    val statusBarPx = WindowInsets.statusBars.getTop(LocalDensity.current)
    val frameShiftPx = if (tallFrame) topBarHeightPx + statusBarPx else 0
    // Messages at the top of the picture move down out from under those bars.
    val underTopBar = with(LocalDensity.current) { frameShiftPx.toDp() }
    // Held upright at 16:9, the zoom buttons stand in a column on the right, off the stamp.
    val sideZoom = tallFrame && (uiRotation == 0 || uiRotation == 180)
    val zoomChips: @Composable (Boolean) -> Unit = { column ->
        val levels = zoomLevels(minZoom, maxZoom)
        val nearest = levels.minByOrNull { kotlin.math.abs(it - zoom) } ?: 1f
        // In the column the biggest zoom goes on top, like a ruler.
        (if (column) levels.reversed() else levels).forEach { level ->
            val selected = level == nearest
            RoundChip(if (selected) zoomLabel(zoom) else zoomLabel(level), selected, iconAngle, column) {
                zoom = controller.setZoom(level)
            }
        }
        if (exposureRange != null) {
            RoundChip("±", selected = showExposure || exposureIndex != 0, angle = iconAngle, column = column) { showExposure = !showExposure }
        }
    }
    LaunchedEffect(recording) { if (recording) menuOpen = false }

    fun cycleFlash() {
        vm.updateSettings {
            val next = when (it.flashMode) {
                FlashOption.OFF -> FlashOption.ON
                FlashOption.ON -> if (videoMode) FlashOption.OFF else FlashOption.AUTO
                FlashOption.AUTO -> FlashOption.OFF
            }
            it.copy(flashMode = next)
        }
    }

    fun toggleShare() {
        val on = !settings.shareAfterCapture
        vm.updateSettings { it.copy(shareAfterCapture = on) }
        val text = if (on) "Share is on: each photo or video opens the share menu once it's saved" else "Share is off"
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    fun switchCamera() {
        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
    }

    // Back would close the app, cutting a recording short.
    BackHandler(enabled = recording || starting || countdownJob != null) {
        if (recording || starting) controller.stopRecording() else cancelCountdown()
    }
    // The picture is still on its way from the camera, which takes a moment.
    BackHandler(enabled = busy) { }
    BackHandler(enabled = menuOpen) { menuOpen = false }
    BackHandler(enabled = before != null && !menuOpen) { vm.cancelAfter() }
    // An after photo is a photo, so the camera switches to photo mode for it.
    LaunchedEffect(before) { if (before != null) mode = CaptureMode.PHOTO }
    // The compass reads the other way round when the front camera is facing you.
    LaunchedEffect(lensFacing) { vm.setFrontLens(lensFacing == CameraSelector.LENS_FACING_FRONT) }
    BackHandler(enabled = showExposure && !menuOpen) { showExposure = false }
    // The slider tucks itself away a few seconds after the last change, like the phone's own camera.
    LaunchedEffect(showExposure, exposureIndex) {
        if (showExposure) {
            delay(EXPOSURE_HIDE_MS)
            showExposure = false
        }
    }
    // Auto flash does nothing while filming, so video mode never keeps it.
    LaunchedEffect(videoMode) {
        if (videoMode && settings.flashMode == FlashOption.AUTO) vm.updateSettings { it.copy(flashMode = FlashOption.OFF) }
    }

    fun onShutter() {
        when (mode) {
            CaptureMode.PHOTO -> {
                if (countdownJob != null) {
                    // A second press during the countdown cancels it.
                    cancelCountdown()
                    return
                }
                if (busy) return
                val seconds = settings.timer.seconds
                if (seconds == 0) {
                    takePhotoNow()
                    return
                }
                countdownJob = scope.launch {
                    val self = coroutineContext[Job]
                    try {
                        for (left in seconds downTo 1) {
                            countdown = left
                            delay(1_000L)
                        }
                        countdown = 0
                        takePhotoNow()
                    } finally {
                        // Only clear state that still belongs to this countdown.
                        if (countdownJob === self) {
                            countdown = 0
                            countdownJob = null
                        }
                    }
                }
            }
            CaptureMode.VIDEO -> {
                // A press before the camera says it started stops that video instead of starting another.
                if (recording || starting || controller.isRecording) {
                    controller.stopRecording()
                    return
                }
                val withAudio = context.hasPermission(Manifest.permission.RECORD_AUDIO)
                val started = controller.startRecording(vm.createVideoOutput(), withAudio) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> {
                            playSound(MediaActionSound.START_VIDEO_RECORDING)
                            starting = false
                            recording = true
                            recordedSeconds = 0
                        }
                        is VideoRecordEvent.Status -> {
                            recordedSeconds = event.recordingStats.recordedDurationNanos / 1_000_000_000L
                        }
                        is VideoRecordEvent.Finalize -> {
                            starting = false
                            recording = false
                            val stamped = controller.videoStampActive
                            if (event.hasUsableVideo()) {
                                val share = settings.shareAfterCapture
                                // Started outside this screen, so the video is logged even if it closes.
                                val saving = vm.saveVideo(event.outputResults.outputUri)
                                playSound(MediaActionSound.STOP_VIDEO_RECORDING)
                                scope.launch {
                                    val record = try {
                                        saving.await()
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Video saved, but it couldn't be added to Preview: ${e.message}", Toast.LENGTH_LONG).show()
                                        return@launch
                                    }
                                    val note = if (stamped) "" else " (stamp not supported on this device)"
                                    Toast.makeText(context, "Video saved to Movies/${settings.folderName}$note", Toast.LENGTH_SHORT).show()
                                    if (share) shareRecord(context, record)
                                }
                            } else {
                                Toast.makeText(context, "Video not saved: ${event.problem()}", Toast.LENGTH_LONG).show()
                            }
                        }
                        else -> Unit
                    }
                }
                if (started) {
                    // Finalize may already have come and gone if the camera failed at once.
                    if (controller.isRecording && !recording) starting = true
                } else {
                    Toast.makeText(context, "Camera is not ready yet", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Volume buttons act as the shutter while this screen is showing.
    val volumeAction = rememberUpdatedState {
        // Not while a menu or a question is open, so a volume press there doesn't take a photo behind it.
        if (settings.volumeShutter && dialog == null && !menuOpen && !confirmStopRoute) {
            onShutter()
            true
        } else {
            false
        }
    }
    DisposableEffect(context) {
        val activity = context.findActivity() as? MainActivity
        activity?.volumeKeyHandler = { volumeAction.value() }
        onDispose { activity?.volumeKeyHandler = null }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
    ) {
        // ---------------------------------------------------------------- top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // At 16:9 the picture runs up behind this bar, so it is drawn on top of it.
                .zIndex(1f)
                .onSizeChanged { topBarHeightPx = it.height }
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopIcon(flashIcon(settings.flashMode), flashLabel(settings.flashMode), enabled = hasFlash, angle = iconAngle) { cycleFlash() }
            ShareToggle(on = settings.shareAfterCapture, angle = iconAngle) { toggleShare() }
            TopIcon(
                if (menuOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                if (menuOpen) "Close menu" else "Open menu",
            ) { menuOpen = !menuOpen }
        }

        // ---------------------------------------------------------------- viewfinder
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            val frame = if (tallFrame) {
                // 16:9 is taller than the space between the bars, so the picture starts at the top
                // of the screen and the bars and buttons sit over it with nothing behind them.
                Modifier
                    .offset { IntOffset(0, -frameShiftPx) }
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .fillMaxWidth()
                    .aspectRatio(settings.aspectRatio.portraitRatio)
            } else {
                Modifier.aspectRatio(settings.aspectRatio.portraitRatio)
            }
            Box(modifier = frame) {
                CameraPreview(previewView, controller, onFocus = { focusMark = it to System.nanoTime() })
                before?.let { earlier ->
                    // The earlier photo, faint over the viewfinder, to line the new one up with.
                    AsyncImage(
                        model = earlier.uri,
                        contentDescription = "The before photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(ghostAlpha),
                    )
                }
                focusMark?.let { (point, _) -> FocusRing(point) }
                if (settings.gridEnabled) GridOverlay()
                if (settings.showLevel) LevelOverlay()
                StampOverlay(vm, settings, Modifier.rotateLayout(uiRotation))
                val issue = locationIssue
                if (issue != null && !recording && !showExposure) {
                    LocationBanner(
                        issue,
                        Modifier
                            .align(if (stampAtTop) Alignment.BottomCenter else Alignment.TopCenter)
                            .padding(top = if (stampAtTop) 0.dp else underTopBar)
                            .padding(10.dp),
                    )
                }
                if (recording) {
                    Row(
                        modifier = Modifier
                            .align(if (stampAtTop) Alignment.BottomCenter else Alignment.TopCenter)
                            .padding(top = if (stampAtTop) 0.dp else underTopBar)
                            .padding(vertical = 12.dp)
                            .background(Color(0x99000000), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(Color.White, CircleShape)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            String.format(Locale.US, "%02d:%02d", recordedSeconds / 60, recordedSeconds % 60),
                            color = Color.White,
                        )
                    }
                }
                if (routeOn) {
                    RoutePill(
                        vm,
                        Modifier
                            .align(if (stampAtTop) Alignment.BottomStart else Alignment.TopStart)
                            .padding(top = if (stampAtTop) 0.dp else underTopBar + 52.dp, bottom = if (stampAtTop) 52.dp else 0.dp)
                            .padding(horizontal = 10.dp),
                    ) { confirmStopRoute = true }
                }
                if (locked) {
                    // Opposite the route label, and tapping it unlocks.
                    Row(
                        modifier = Modifier
                            .align(if (stampAtTop) Alignment.BottomEnd else Alignment.TopEnd)
                            .padding(top = if (stampAtTop) 0.dp else underTopBar + 52.dp, bottom = if (stampAtTop) 52.dp else 0.dp)
                            .padding(horizontal = 10.dp)
                            .background(Color(0x99000000), RoundedCornerShape(16.dp))
                            .clickable { vm.unlockLocation() }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = LocalHighlight.current, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Location locked", color = Color.White, fontSize = 12.sp)
                    }
                }
                before?.let { earlier ->
                    AfterBanner(
                        place = earlier.placeLabel,
                        alpha = ghostAlpha,
                        onAlpha = { ghostAlpha = it },
                        onCancel = { vm.cancelAfter() },
                        modifier = Modifier
                            .align(if (stampAtTop) Alignment.BottomCenter else Alignment.TopCenter)
                            .padding(top = if (stampAtTop) 0.dp else underTopBar, bottom = if (stampAtTop) 12.dp else 0.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
                val range = exposureRange
                if (showExposure && range != null && range.max > range.min && before == null) {
                    Column(
                        modifier = Modifier
                            .align(if (stampAtTop) Alignment.BottomCenter else Alignment.TopCenter)
                            .padding(top = if (stampAtTop) 0.dp else underTopBar)
                            .padding(horizontal = 24.dp, vertical = if (recording) 52.dp else 12.dp)
                            .background(Color(0x99000000), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Room on the left to match the close button, so the value stays centred.
                            Spacer(Modifier.size(36.dp))
                            Text(
                                evLabel(exposureIndex * range.stepEv) + if (exposureIndex != 0) "  ·  Reset" else "",
                                color = Color.White,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = exposureIndex != 0) {
                                        exposureIndex = 0
                                        controller.setExposure(0)
                                    },
                            )
                            IconButton(onClick = { showExposure = false }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Close exposure", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        Slider(
                            value = exposureIndex.toFloat(),
                            onValueChange = { v ->
                                val next = kotlin.math.round(v).toInt()
                                if (next != exposureIndex) {
                                    exposureIndex = next
                                    controller.setExposure(next)
                                }
                            },
                            valueRange = range.min.toFloat()..range.max.toFloat(),
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                        )
                    }
                }
                if (captureFlash.value > 0f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .alpha(captureFlash.value)
                            .background(Color.White)
                    )
                }
                if (countdown > 0) {
                    Text(
                        countdown.toString(),
                        color = Color.White,
                        fontSize = 96.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                if (busy || photosSaving >= MAX_PHOTOS_WAITING) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.White,
                    )
                }
            }
            if (sideZoom) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .background(Color(0x55000000), RoundedCornerShape(26.dp))
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    zoomChips(true)
                }
            }
            if (menuOpen) {
                // A tap anywhere outside the menu closes it.
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { menuOpen = false } }
                )
                QuickMenu(
                    tiles = listOf(
                        // Flash has its own button at the top left, so the menu doesn't repeat it.
                        QuickTile(
                            if (locked) "Locked" else "Lock",
                            if (locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            active = locked,
                        ) {
                            menuOpen = false
                            toggleLock()
                        },
                        QuickTile(
                            if (settings.timer == TimerOption.OFF) "Timer" else "Timer ${settings.timer.seconds}s",
                            when (settings.timer) {
                                TimerOption.OFF -> Icons.Filled.TimerOff
                                TimerOption.THREE -> Icons.Filled.Timer3
                                TimerOption.TEN -> Icons.Filled.Timer10
                            },
                            active = settings.timer != TimerOption.OFF,
                            enabled = !videoMode,
                        ) { vm.updateSettings { it.copy(timer = it.timer.next()) } },
                        QuickTile(
                            "Exposure",
                            Icons.Outlined.WbSunny,
                            active = showExposure || exposureIndex != 0,
                            enabled = exposureRange.let { it != null && it.max > it.min },
                        ) {
                            // Opens the slider, or closes it when it is already showing.
                            showExposure = !showExposure
                            menuOpen = false
                        },
                        QuickTile("Level", Icons.Outlined.Straighten, active = settings.showLevel) {
                            vm.updateSettings { it.copy(showLevel = !it.showLevel) }
                        },
                        QuickTile("Grid", if (settings.gridEnabled) Icons.Filled.GridOn else Icons.Filled.GridOff, active = settings.gridEnabled) {
                            vm.updateSettings { it.copy(gridEnabled = !it.gridEnabled) }
                        },
                        QuickTile("Note", Icons.Filled.EditNote) {
                            menuOpen = false
                            dialog = CameraDialog.NOTE
                        },
                        QuickTile("Flip", Icons.Outlined.Cameraswitch, enabled = !recording && !starting && !busy) { switchCamera() },
                        QuickTile(
                            "Sound",
                            if (settings.shutterSound) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                            active = settings.shutterSound,
                        ) { vm.updateSettings { it.copy(shutterSound = !it.shutterSound) } },
                        QuickTile("Share", Icons.Outlined.Share, active = settings.shareAfterCapture) { toggleShare() },
                        QuickTile("Map", Icons.Outlined.Map, active = settings.showMap) {
                            vm.updateSettings { it.copy(showMap = !it.showMap) }
                        },
                        QuickTile("Route", Icons.Outlined.Route, active = routeOn) {
                            menuOpen = false
                            toggleRoute()
                        },
                        QuickTile("Flag", Icons.Outlined.Flag, active = settings.showFlag) {
                            vm.updateSettings { it.copy(showFlag = !it.showFlag) }
                        },
                        QuickTile("Settings", Icons.Outlined.Settings, enabled = !recording && !starting && !busy) {
                            menuOpen = false
                            onOpenSettings()
                        },
                    ),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(8.dp),
                    footer = {
                        RatioRow(selected = settings.aspectRatio, enabled = !recording && !starting && !busy) { ratio ->
                            vm.updateSettings { it.copy(aspectRatio = ratio) }
                        }
                    },
                )
            }
        }

        // ---------------------------------------------------------------- zoom
        if (!sideZoom) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                zoomChips(false)
            }
        }

        // ---------------------------------------------------------------- modes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CaptureMode.entries.forEach { m ->
                // Changing mode sets the camera up again, which would lose a photo still being taken.
                // An after photo is always a photo, so Video waits until it is taken or cancelled.
                val allowed = !recording && !starting && !busy && !(m == CaptureMode.VIDEO && before != null)
                ModeChip(m.label, selected = mode == m, enabled = allowed) { mode = m }
            }
            ModeChip("Reports", selected = false, enabled = !recording && !starting && !busy, onClick = onOpenReports)
        }

        // ---------------------------------------------------------------- bottom bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomAction("Preview", Modifier.weight(1f), enabled = !recording && !starting && !busy, angle = iconAngle, onClick = { menuOpen = false; onOpenGallery() }) {
                val last = records.maxByOrNull { it.timestamp }
                if (last != null) {
                    AsyncImage(
                        model = last.uri,
                        contentDescription = "Last capture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .border(1.dp, Color.White, CircleShape),
                    )
                } else {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
            BottomAction("Address", Modifier.weight(1f), enabled = !recording, angle = iconAngle, onClick = { dialog = CameraDialog.ADDRESS }) {
                Icon(Icons.Outlined.EditLocationAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
            ShutterButton(mode = mode, recording = recording, onClick = { onShutter() })
            BottomAction("Storage", Modifier.weight(1f), enabled = !recording, angle = iconAngle, onClick = { dialog = CameraDialog.STORAGE }) {
                Icon(Icons.Outlined.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
            BottomAction("Design", Modifier.weight(1f), enabled = !recording, angle = iconAngle, onClick = { dialog = CameraDialog.TEMPLATE }) {
                Icon(Icons.Outlined.Dashboard, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
    }

    if (confirmStopRoute) {
        AlertDialog(
            onDismissRequest = { confirmStopRoute = false },
            title = { Text("Stop recording the route?") },
            text = { Text("The route is saved in Reports, where you can see it on the map and share it as a GPX file.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.stopRoute()
                    confirmStopRoute = false
                }) { Text("Stop") }
            },
            dismissButton = { TextButton(onClick = { confirmStopRoute = false }) { Text("Keep recording") } },
        )
    }

    when (dialog) {
        CameraDialog.NOTE -> NoteDialog(
            initial = settings.note,
            onDismiss = { dialog = null },
            onSave = { note -> vm.updateSettings { it.copy(note = note) }; dialog = null },
        )
        CameraDialog.ADDRESS -> EditAddressDialog(
            settings = settings,
            location = vm.location.value,
            currentAddress = vm.currentAddress(),
            onDismiss = { dialog = null },
            onSave = { transform -> vm.updateSettings(transform); dialog = null },
        )
        CameraDialog.STORAGE -> StorageDialog(
            folder = settings.folderName,
            keepOriginal = settings.keepOriginal,
            onDismiss = { dialog = null },
            onSave = { folder, keep -> vm.updateSettings { it.copy(folderName = folder, keepOriginal = keep) }; dialog = null },
        )
        CameraDialog.TEMPLATE -> {
            val mapBitmap by vm.mapBitmap.collectAsStateWithLifecycle()
            val logo by vm.logo.collectAsStateWithLifecycle()
            TemplateDialog(
                settings = settings,
                map = mapBitmap,
                logo = logo,
                onDismiss = { dialog = null },
                onChange = { transform -> vm.updateSettings(transform) },
                onPickLogo = {
                    pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveLogo = { vm.removeLogo() },
            )
        }
        null -> Unit
    }
}

/** The zoom chips to offer: 0.5x on ultra wide cameras, 1x, 2x, and 5x or 10x when the camera reaches them. */
internal fun zoomLevels(min: Float, max: Float): List<Float> = buildList {
    if (min < 0.95f) add(if (min > 0.5f) min else 0.5f)
    add(1f)
    if (max >= 2f) add(2f)
    if (max >= 5f) add(5f)
    if (max >= 10f) add(10f)
}

internal fun zoomLabel(ratio: Float): String {
    val rounded = (ratio * 10f).let { kotlin.math.round(it) } / 10f
    return if (rounded % 1f == 0f) "${rounded.toInt()}x" else String.format(Locale.US, "%.1fx", rounded)
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun CameraPreview(previewView: PreviewView, controller: CameraController, onFocus: (Offset) -> Unit) {
    AndroidView(
        factory = { ctx ->
            // Pinch to zoom; a tap (with no pinch in the same gesture) focuses.
            var pinched = false
            val scaleDetector = ScaleGestureDetector(
                ctx,
                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                        pinched = true
                        controller.setZoom(controller.currentZoom() * detector.scaleFactor)
                        return true
                    }
                },
            )
            previewView.apply {
                setOnTouchListener { view, event ->
                    scaleDetector.onTouchEvent(event)
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> pinched = false
                        MotionEvent.ACTION_UP -> if (!pinched) {
                            controller.focusAt(previewView, event.x, event.y)
                            onFocus(Offset(event.x, event.y))
                            view.performClick()
                        }
                    }
                    true
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun FocusRing(point: Offset) {
    Canvas(Modifier.fillMaxSize()) {
        drawCircle(Color.White, radius = 30.dp.toPx(), center = point, style = Stroke(width = 1.5.dp.toPx()))
    }
}

@Composable
private fun GridOverlay() {
    Canvas(Modifier.fillMaxSize()) {
        val stroke = 1.dp.toPx()
        val color = Color(0x88FFFFFF)
        for (i in 1..2) {
            val x = size.width * i / 3f
            val y = size.height * i / 3f
            drawLine(color, Offset(x, 0f), Offset(x, size.height), stroke)
            drawLine(color, Offset(0f, y), Offset(size.width, y), stroke)
        }
    }
}

/** Turns sharing right after capture on and off. It shows in red while on. */
@Composable
private fun ShareToggle(on: Boolean, angle: Float, onClick: () -> Unit) {
    val highlight = LocalHighlight.current
    val tint = if (on) highlight else Color.White
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, if (on) highlight else Color(0x66FFFFFF), RoundedCornerShape(20.dp))
            .toggleable(value = on, role = Role.Switch, onValueChange = { onClick() })
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Share, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp).rotate(angle))
        Spacer(Modifier.width(6.dp))
        Text(if (on) "Share on" else "Share", color = tint, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun TopIcon(icon: ImageVector, description: String, enabled: Boolean = true, angle: Float = 0f, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = description, tint = if (enabled) Color.White else Color.Gray, modifier = Modifier.rotate(angle))
    }
}

/** A soft shadow keeps white labels readable when they sit over a bright picture at 16:9. */
private val OverPicture = TextStyle(shadow = Shadow(Color(0x99000000), Offset(0f, 1f), blurRadius = 6f))

/** A zoom level or the exposure button. The selected one has a thin ring. */
@Composable
private fun RoundChip(label: String, selected: Boolean, angle: Float = 0f, column: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp, vertical = if (column) 2.dp else 0.dp)
            .size(44.dp)
            .clip(CircleShape)
            .border(1.dp, if (selected) Color.White else Color.Transparent, CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color.White else Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            style = LocalTextStyle.current.merge(OverPicture),
            modifier = Modifier.rotate(angle),
        )
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (selected) MaterialTheme.colorScheme.primary else Muted,
        fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        style = LocalTextStyle.current.merge(OverPicture),
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
private fun BottomAction(
    label: String,
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
    angle: Float = 0f,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(36.dp).rotate(angle), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2, style = LocalTextStyle.current.merge(OverPicture))
    }
}

@Composable
private fun ShutterButton(mode: CaptureMode, recording: Boolean, onClick: () -> Unit) {
    val action = when {
        recording -> "Stop recording"
        mode == CaptureMode.VIDEO -> "Start recording"
        else -> "Take photo"
    }
    Box(
        modifier = Modifier
            .size(76.dp)
            .border(2.dp, Color.White, CircleShape)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = action },
        contentAlignment = Alignment.Center,
    ) {
        // Full disc for a photo, small disc for video, square while recording.
        Box(
            Modifier
                .size(if (mode == CaptureMode.VIDEO) 28.dp else 62.dp)
                .background(Color.White, if (recording) RoundedCornerShape(6.dp) else CircleShape)
        )
    }
}

private fun Context.findActivity(): android.app.Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is android.app.Activity) return c
        c = c.baseContext
    }
    return null
}

/** "0 EV", or "+0.7 EV · tap to reset" once exposure has been changed. */
private fun evLabel(ev: Float): String =
    if (kotlin.math.abs(ev) < 0.05f) "0 EV" else String.format(Locale.US, "%+.1f EV · tap to reset", ev)

private fun flashIcon(mode: FlashOption): ImageVector = when (mode) {
    FlashOption.OFF -> Icons.Filled.FlashOff
    FlashOption.ON -> Icons.Filled.FlashOn
    FlashOption.AUTO -> Icons.Filled.FlashAuto
}

private fun flashLabel(mode: FlashOption): String = when (mode) {
    FlashOption.OFF -> "Flash off"
    FlashOption.ON -> "Flash on"
    FlashOption.AUTO -> "Flash automatic"
}

/** Small label over the viewfinder while a route records: how far and how long. Tap it to stop. */
@Composable
private fun RoutePill(vm: MainViewModel, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val active by vm.activeRoute.collectAsStateWithLifecycle()
    val route = active ?: return
    // Ticks so the time moves even when the phone stands still.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(route.id) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000)
        }
    }
    Row(
        modifier = modifier
            .background(Color(0x99000000), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Route, contentDescription = null, tint = LocalHighlight.current, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            "${RouteMath.formatDistance(route.distanceMeters)} · ${RouteMath.formatDuration(route.durationMs(now))}",
            color = Color.White,
            fontSize = 12.sp,
        )
    }
}

/** Night shots can take a few seconds; past this the camera has stopped working. */
private const val CAPTURE_TIMEOUT_MS = 12_000L

/** How long the exposure slider stays up after the last change. */
private const val EXPOSURE_HIDE_MS = 4_000L

/** Shown while taking an after photo: what it lines up with, how faint the old photo is, and Cancel. */
@Composable
private fun AfterBanner(place: String, alpha: Float, onAlpha: (Float) -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0x99000000), RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Line up with the before photo · $place",
                color = Color.White,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Stop the after photo", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Slider(
            value = alpha,
            onValueChange = onAlpha,
            valueRange = 0.15f..0.8f,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
            modifier = Modifier.padding(end = 10.dp),
        )
    }
}
