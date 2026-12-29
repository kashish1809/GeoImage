package io.github.kashish1809.geoimage.ui

import android.graphics.ColorMatrixColorFilter
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.kashish1809.geoimage.BuildConfig
import io.github.kashish1809.geoimage.data.CaptureRecord
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.TileSystem
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import io.github.kashish1809.geoimage.route.Route
import java.io.File
import kotlin.math.log2

/**
 * A pannable map with one pin for every capture that has a place, and a line for each recorded
 * route. Tapping a pin opens that capture. Uses OpenStreetMap tiles, cached in app storage.
 */
@Composable
fun CapturesMap(
    records: List<CaptureRecord>,
    pinColor: androidx.compose.ui.graphics.Color,
    dark: Boolean,
    onOpen: (CaptureRecord) -> Unit,
    modifier: Modifier = Modifier,
    routes: List<Route> = emptyList(),
    /** A route to zoom to, instead of fitting everything. */
    focus: Route? = null,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val open by rememberUpdatedState(onOpen)
    val map = remember { newMapView(context) }
    // What the map was last zoomed to fit. It is fitted again only when that changes, so a new
    // point on a recording route doesn't undo the user's own panning and zooming.
    val framedFor = remember { arrayOfNulls<Any>(1) }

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

    val placed = remember(records) { records.filter { it.latitude != null && it.longitude != null } }
    AndroidView(
        factory = { map },
        modifier = modifier,
        update = { view ->
            view.overlayManager.tilesOverlay.setColorFilter(if (dark) DARK_MAP else null)
            view.overlays.filterIsInstance<CopyrightOverlay>().forEach {
                it.setTextColor(if (dark) android.graphics.Color.LTGRAY else android.graphics.Color.DKGRAY)
            }
            view.overlays.removeAll { it is Marker || it is Polyline }
            val density = context.resources.displayMetrics.density
            // Routes go under the pins, so a pin on a route can still be tapped.
            routes.filter { it.points.size >= 2 }.forEach { route ->
                view.overlays.add(
                    Polyline(view).apply {
                        setPoints(route.points.map { GeoPoint(it.latitude, it.longitude) })
                        outlinePaint.color = pinColor.toArgb()
                        outlinePaint.strokeWidth = (if (route.id == focus?.id) 6 else 4) * density
                        outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                        outlinePaint.alpha = if (focus == null || route.id == focus.id) 230 else 90
                    }
                )
            }
            val pin = pinDrawable(context, pinColor.toArgb())
            placed.forEach { record ->
                view.overlays.add(
                    Marker(view).apply {
                        position = GeoPoint(record.latitude!!, record.longitude!!)
                        title = record.placeLabel
                        icon = pin
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        setOnMarkerClickListener { _, _ -> open(record); true }
                    }
                )
            }
            val frameKey = listOf(focus?.id, placed.map { it.id }, routes.filter { it.points.isNotEmpty() }.map { it.id })
            if (framedFor[0] != frameKey) {
                framedFor[0] = frameKey
                val framed = focus?.points?.takeIf { it.isNotEmpty() }?.map { GeoPoint(it.latitude, it.longitude) }
                    ?: (placed.map { GeoPoint(it.latitude!!, it.longitude!!) } +
                        routes.flatMap { r -> r.points.map { GeoPoint(it.latitude, it.longitude) } })
                frame(view, framed)
            }
            view.invalidate()
        },
    )
}

/** Light map colours made dark while keeping their hue, so water stays blue and parks stay green. */
internal val DARK_MAP = ColorMatrixColorFilter(
    floatArrayOf(
        0.574f, -1.43f, -0.144f, 0f, 255f,
        -0.426f, -0.43f, -0.144f, 0f, 255f,
        -0.426f, -1.43f, 0.856f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f,
    )
)

internal fun newMapView(context: Context): MapView {
    Configuration.getInstance().apply {
        userAgentValue = "GeoImage/${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})"
        val base = File(context.cacheDir, "osmdroid")
        osmdroidBasePath = base
        osmdroidTileCache = File(base, "tiles")
    }
    return MapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        minZoomLevel = 3.0
        maxZoomLevel = 19.0
        isTilesScaledToDpi = true
        overlays.add(CopyrightOverlay(context))
    }
}

/** Fits every pin on screen; one pin, or pins on one spot, get a street-level zoom. */
internal fun frame(view: MapView, points: List<GeoPoint>) {
    if (points.isEmpty()) {
        view.controller.setZoom(3.0)
        return
    }
    val apply = {
        // Far enough out for places on different continents, as long as the world still fills the map.
        view.minZoomLevel = log2(view.height.toDouble() / TileSystem.getTileSize()).coerceIn(0.0, 3.0)
        val (west, east) = shortestWayRound(points.map { it.longitude })
        val box = BoundingBox(points.maxOf { it.latitude }, east, points.minOf { it.latitude }, west)
        if (points.size == 1 || (box.latitudeSpan < 0.002 && box.longitudeSpanWithDateLine < 0.002)) {
            view.controller.setZoom(16.0)
            view.controller.setCenter(box.centerWithDateLine)
        } else {
            // Some room around the pins, but never more than once around the world.
            val room = (350 / box.longitudeSpanWithDateLine).coerceAtMost(1.25)
            view.zoomToBoundingBox(box.increaseByScale(room.toFloat()), false, 48)
        }
    }
    if (view.width > 0 && view.height > 0) apply() else view.addOnFirstLayoutListener { _, _, _, _, _ -> apply() }
}

/** The west and east edge around all [longitudes], across the date line when that is the shorter way. */
internal fun shortestWayRound(longitudes: List<Double>): Pair<Double, Double> {
    val sorted = longitudes.distinct().sorted()
    var west = sorted.first()
    var east = sorted.last()
    // The widest gap between two neighbours is the part to leave out.
    var widest = west + 360 - east
    for ((a, b) in sorted.zipWithNext()) {
        if (b - a > widest) {
            widest = b - a
            west = b
            east = a
        }
    }
    return west to east
}

/** A round pin in the highlight colour with a white rim and a point at the bottom. */
internal fun pinDrawable(context: Context, color: Int, size: Float = 1f): BitmapDrawable {
    val d = context.resources.displayMetrics.density * size
    val w = (28 * d).toInt()
    val h = (38 * d).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val r = w / 2f
    val path = Path().apply {
        moveTo(r, h.toFloat())
        lineTo(r - r * 0.62f, r + r * 0.78f)
        lineTo(r + r * 0.62f, r + r * 0.78f)
        close()
        addCircle(r, r, r - d, Path.Direction.CW)
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2 * d
    }
    c.drawPath(path, fill)
    c.drawCircle(r, r, r - 2 * d, rim)
    c.drawCircle(r, r, r * 0.32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = android.graphics.Color.WHITE })
    return BitmapDrawable(context.resources, bmp)
}
