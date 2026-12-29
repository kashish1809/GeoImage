package io.github.kashish1809.geoimage.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.location.ResolvedAddress
import io.github.kashish1809.geoimage.ui.theme.Muted
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Overlay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

/** The red of the pin, the same as on the stamp's map. */
internal val PinRed = Color(0xFFE53935)

private const val STREET_ZOOM = 17.0

/**
 * A whole-screen map with one red pin. The pin is dragged or tapped to a place, and the address
 * under the map follows when it is let go. [latitude] and [longitude] are where the pin starts.
 */
@Composable
fun PinMapPage(
    vm: MainViewModel,
    latitude: Double?,
    longitude: Double?,
    dark: Boolean,
    onBack: () -> Unit,
    onUse: (latitude: Double, longitude: Double, address: ResolvedAddress?) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val location by vm.location.collectAsStateWithLifecycle()
    val here = location
    // Where the pin is, once it has been let go. Without any place to start from there is no pin yet.
    var at by remember {
        val lat = latitude ?: vm.location.value?.latitude
        val lng = longitude ?: vm.location.value?.longitude
        mutableStateOf(if (lat != null && lng != null) GeoPoint(lat, lng) else null)
    }
    var address by remember { mutableStateOf<ResolvedAddress?>(null) }
    var looking by remember { mutableStateOf(false) }
    // A place picked from the search already comes with its address.
    var knownFor by remember { mutableStateOf<GeoPoint?>(null) }
    LaunchedEffect(at) {
        val point = at ?: return@LaunchedEffect
        if (point == knownFor) return@LaunchedEffect
        looking = true
        address = null
        address = vm.lookUpAddress(point.latitude, point.longitude)
        looking = false
    }

    val map = remember { newMapView(context) }
    val pin = remember { PinOverlay(context) { at = it }.also { map.overlays.add(it) } }
    fun show(point: GeoPoint) {
        pin.position = point
        map.controller.setZoom(maxOf(map.zoomLevelDouble, STREET_ZOOM))
        map.controller.setCenter(point)
        map.invalidate()
    }
    remember(map) {
        val start = at
        if (start != null) {
            show(start)
        } else {
            map.controller.setZoom(5.0)
            map.controller.setCenter(GeoPoint(22.0, 79.0))
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, map) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) map.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            map.onPause()
            map.onDetach()
        }
    }

    var words by remember { mutableStateOf("") }
    val search = rememberPlaceSearch(vm)
    fun startSearch() {
        keyboard?.hide()
        search.start(words)
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { map },
                modifier = Modifier.fillMaxSize().semantics { contentDescription = "Map with a pin" },
                update = { view ->
                    view.overlayManager.tilesOverlay.setColorFilter(if (dark) DARK_MAP else null)
                    view.overlays.filterIsInstance<CopyrightOverlay>().forEach {
                        it.setTextColor(if (dark) android.graphics.Color.LTGRAY else android.graphics.Color.DKGRAY)
                    }
                },
            )
            Column(
                Modifier.statusBarsPadding().padding(12.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextField(
                    value = words,
                    onValueChange = {
                        words = it
                        search.clear()
                    },
                    placeholder = { Text("Search for a place") },
                    singleLine = true,
                    leadingIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    },
                    trailingIcon = {
                        IconButton(onClick = { startSearch() }, enabled = words.isNotBlank()) {
                            Icon(Icons.Filled.Search, contentDescription = "Search")
                        }
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { startSearch() }),
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (search.state == PlaceSearch.State.Idle) {
                    Surface(shape = CircleShape, color = Color(0xCC000000)) {
                        Text(
                            if (at == null) "Tap the map to put the pin there" else "Drag the pin, or tap the map to move it there",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                } else {
                    Column(Modifier.imePadding().heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        SearchResults(search) { place ->
                            val point = GeoPoint(place.latitude, place.longitude)
                            knownFor = point
                            address = place.address
                            looking = false
                            at = point
                            show(point)
                            words = ""
                            search.clear()
                        }
                    }
                }
            }
            if (here != null) {
                FloatingActionButton(
                    onClick = {
                        val point = GeoPoint(here.latitude, here.longitude)
                        at = point
                        show(point)
                    },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                ) { Icon(Icons.Filled.MyLocation, contentDescription = "Move the pin to where I am") }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp)) {
                val point = at
                // A fixed height, so the map doesn't jump while the address is looked up.
                Column(Modifier.height(84.dp)) {
                    when {
                        point == null -> Text("No place picked yet", style = MaterialTheme.typography.titleMedium)
                        looking -> Text("Looking up the address…", style = MaterialTheme.typography.titleMedium)
                        else -> {
                            Text(
                                address?.title?.takeIf { it.isNotBlank() } ?: "No address was found here",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            address?.fullAddress?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (point != null) {
                        Text(
                            String.format(Locale.US, "%.6f, %.6f", point.latitude, point.longitude),
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { point?.let { onUse(it.latitude, it.longitude, address) } },
                    enabled = point != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Use this place")
                    }
                }
            }
        }
    }
}

/** Draws the pin and moves it: a drag that starts on the pin takes it along, and a tap puts it there. */
private class PinOverlay(context: Context, private val onPlaced: (GeoPoint) -> Unit) : Overlay() {
    var position: GeoPoint? = null
    private val density = context.resources.displayMetrics.density
    private val picture: Bitmap = pinDrawable(context, android.graphics.Color.rgb(0xE5, 0x39, 0x35), size = 1.4f).bitmap
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(90, 0, 0, 0) }
    private val spot = Point()
    private var dragging = false
    /** From the finger to the pin's tip, so the pin doesn't jump under the finger. */
    private var offsetX = 0f
    private var offsetY = 0f

    override fun draw(canvas: Canvas, map: MapView, shadowPass: Boolean) {
        if (shadowPass) return
        val p = position ?: return
        map.projection.toPixels(p, spot)
        val x = spot.x.toFloat()
        val y = spot.y.toFloat()
        // Held up a little while it is dragged.
        val lift = if (dragging) 8 * density else 0f
        canvas.drawOval(x - 6 * density, y - 2 * density, x + 6 * density, y + 2 * density, shadow)
        canvas.drawBitmap(picture, x - picture.width / 2f, y - picture.height - lift, null)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent, map: MapView): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val p = position ?: return false
                map.projection.toPixels(p, spot)
                val dx = spot.x - event.x
                val dy = spot.y - event.y
                // Anywhere on the pin, with some room for a finger.
                val middle = picture.height / 2f
                dragging = hypot(dx, dy - middle) < picture.height / 2f + 14 * density && abs(dx) < 34 * density
                offsetX = dx
                offsetY = dy
                if (dragging) map.invalidate()
                return dragging
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging) return false
                position = map.projection.fromPixels((event.x + offsetX).toInt(), (event.y + offsetY).toInt()) as GeoPoint
                map.invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) return false
                dragging = false
                map.invalidate()
                position?.let { onPlaced(clean(it)) }
                return true
            }
            else -> return dragging
        }
    }

    override fun onSingleTapConfirmed(event: MotionEvent, map: MapView): Boolean {
        val point = clean(map.projection.fromPixels(event.x.toInt(), event.y.toInt()) as GeoPoint)
        position = point
        map.invalidate()
        onPlaced(point)
        return true
    }

    /** Without the altitude, and within the numbers a map app would show. */
    private fun clean(p: GeoPoint) = GeoPoint(p.latitude.coerceIn(-85.0, 85.0), ((p.longitude + 540) % 360) - 180)
}
