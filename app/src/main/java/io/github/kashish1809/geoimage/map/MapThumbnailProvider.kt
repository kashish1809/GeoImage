package io.github.kashish1809.geoimage.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import io.github.kashish1809.geoimage.BuildConfig
import io.github.kashish1809.geoimage.data.MapType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/** A map picture. It isn't [complete] when some of its tiles couldn't be loaded. */
class MapPicture(val bitmap: Bitmap, val complete: Boolean)

/**
 * Builds a small map image centred on a coordinate, with a pin, from slippy-map tiles.
 * Defaults to OpenStreetMap tiles (no key). Tiles are cached on disk for a week.
 */
class MapThumbnailProvider(context: Context) {
    private val usage = GoogleUsage.get(context)
    private val cacheDir = File(context.applicationContext.cacheDir, "tiles").apply { mkdirs() }

    /**
     * A tile server: URL template with {z}/{x}/{y}, credit line, cache file prefix, the closest
     * zoom it has, and whether its tiles are turned grey to match the app's black and white look.
     */
    private class TileSource(
        val urlTemplate: String,
        val attribution: String,
        val cachePrefix: String,
        val maxZoom: Int = 19,
        val grey: Boolean = false,
    )

    private val standard = TileSource(BuildConfig.TILE_URL_TEMPLATE, BuildConfig.TILE_ATTRIBUTION, "", grey = true)
    private val satellite = TileSource(BuildConfig.SATELLITE_TILE_URL_TEMPLATE, BuildConfig.SATELLITE_ATTRIBUTION, "sat_")
    private val terrain = TileSource(BuildConfig.TERRAIN_TILE_URL_TEMPLATE, BuildConfig.TERRAIN_ATTRIBUTION, "topo_", maxZoom = TERRAIN_MAX_ZOOM)

    suspend fun thumbnail(
        latitude: Double,
        longitude: Double,
        zoom: Int,
        sizePx: Int = 320,
        type: MapType = MapType.STANDARD,
        googleKey: String? = null,
    ): Bitmap? = picture(latitude, longitude, zoom, sizePx, type, googleKey)?.bitmap

    suspend fun picture(
        latitude: Double,
        longitude: Double,
        zoom: Int,
        sizePx: Int = 320,
        type: MapType = MapType.STANDARD,
        googleKey: String? = null,
    ): MapPicture? = withContext(Dispatchers.IO) {
        if (!googleKey.isNullOrBlank()) {
            return@withContext runCatching {
                google(googleKey, latitude, longitude, zoom.coerceIn(3, 19), sizePx, type)?.let { MapPicture(it, complete = true) }
            }.getOrNull()
        }
        val source = when (type) {
            MapType.TERRAIN -> terrain
            // Without Google there are no road names to lay over the photos, so Hybrid is satellite.
            MapType.SATELLITE, MapType.HYBRID -> if (satelliteAvailable) satellite else standard
            MapType.STANDARD -> standard
        }
        runCatching { build(source, latitude, longitude, zoom.coerceIn(3, source.maxZoom), sizePx) }.getOrNull()
    }

    /**
     * Asks Google for one small map with this key. Returns null when the key works, or what went
     * wrong, with Google's own explanation when it gave one.
     */
    suspend fun checkGoogleKey(key: String): String? = withContext(Dispatchers.IO) {
        val connection = (URL(googleUrl(key, 28.6139, 77.2090, 12, 64, MapType.STANDARD)).openConnection() as HttpURLConnection)
            .apply {
                connectTimeout = 8_000
                readTimeout = 8_000
            }
        try {
            if (connection.responseCode == HttpURLConnection.HTTP_OK) usage.countMap()
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                null
            } else {
                val text = connection.errorStream?.use { it.readBytes().decodeToString() }.orEmpty()
                "Google refused the key: " + text.trim().take(300).ifBlank { "error ${connection.responseCode}." }
            }
        } catch (e: Exception) {
            "Couldn't reach Google. Check the internet connection."
        } finally {
            connection.disconnect()
        }
    }

    /**
     * One map picture from Google's Maps Static API, with Google's own red pin. Not cached on disk.
     */
    private fun google(key: String, lat: Double, lng: Double, zoom: Int, size: Int, type: MapType): Bitmap? {
        // The free size limit is 640 px; Google scales it up 2x when asked.
        val scale = if (size > 640) 2 else 1
        val request = (size / scale).coerceIn(64, 640)
        val connection = (URL(googleUrl(key, lat, lng, zoom, request, type, scale)).openConnection() as HttpURLConnection)
            .apply {
                connectTimeout = 8_000
                readTimeout = 8_000
            }
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            // Google bills each map it sends back.
            usage.countMap()
            val bytes = connection.inputStream.use { it.readBytes() }
            val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            if (image.width == size && image.height == size) {
                image
            } else {
                Bitmap.createScaledBitmap(image, size, size, true).also { if (it !== image) image.recycle() }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun googleUrl(
        key: String,
        lat: Double,
        lng: Double,
        zoom: Int,
        size: Int,
        type: MapType,
        scale: Int = 1,
    ): String {
        val center = String.format(Locale.US, "%.6f,%.6f", lat, lng)
        val parts = mutableListOf(
            "center=$center",
            "zoom=$zoom",
            "size=${size}x$size",
            "scale=$scale",
            "maptype=${type.googleName}",
            "markers=" + enc("color:red|$center"),
            "language=" + enc(Locale.getDefault().toLanguageTag()),
            "key=" + enc(key.trim()),
        )
        // Grey roads to match the app's black and white look. The other types keep their colours.
        if (type == MapType.STANDARD) parts += "style=" + enc("saturation:-100")
        return "https://maps.googleapis.com/maps/api/staticmap?" + parts.joinToString("&")
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    /** Deletes tiles downloaded over a month ago, so travelling doesn't fill the cache. */
    suspend fun removeOldTiles() = withContext(Dispatchers.IO) {
        val oldest = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
        cacheDir.listFiles()?.filter { it.lastModified() < oldest }?.forEach { it.delete() }
    }

    private fun build(source: TileSource, lat: Double, lng: Double, zoom: Int, size: Int): MapPicture? {
        val tileSize = 256
        val n = 1 shl zoom
        val worldPx = n.toDouble() * tileSize
        val clampedLat = lat.coerceIn(-85.05112878, 85.05112878)
        val latRad = clampedLat * PI / 180.0
        val px = (lng + 180.0) / 360.0 * worldPx
        val py = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * worldPx

        val left = px - size / 2.0
        val top = py - size / 2.0
        val firstX = floor(left / tileSize).toInt()
        val lastX = floor((left + size - 1) / tileSize).toInt()
        val firstY = floor(top / tileSize).toInt()
        val lastY = floor((top + size - 1) / tileSize).toInt()

        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.rgb(226, 226, 226))
        val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            if (source.grey) colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }
        var drewAny = false
        var complete = true
        for (ty in firstY..lastY) {
            if (ty < 0 || ty >= n) continue
            for (tx in firstX..lastX) {
                val wrappedX = ((tx % n) + n) % n
                val tile = loadTile(source, zoom, wrappedX, ty)
                if (tile == null) {
                    complete = false
                    continue
                }
                canvas.drawBitmap(
                    tile,
                    (tx * tileSize - left).toFloat(),
                    (ty * tileSize - top).toFloat(),
                    tilePaint
                )
                tile.recycle()
                drewAny = true
            }
        }
        if (!drewAny) {
            out.recycle()
            return null
        }
        drawPin(canvas, size / 2f, size / 2f, size / 320f)
        return MapPicture(out, complete)
    }

    private fun loadTile(source: TileSource, z: Int, x: Int, y: Int): Bitmap? {
        val cached = File(cacheDir, "${source.cachePrefix}${z}_${x}_${y}.png")
        val maxAge = 7L * 24 * 60 * 60 * 1000
        if (cached.exists() && System.currentTimeMillis() - cached.lastModified() < maxAge) {
            BitmapFactory.decodeFile(cached.absolutePath)?.let { return it }
        }
        val url = source.urlTemplate
            .replace("{z}", z.toString())
            .replace("{x}", x.toString())
            .replace("{y}", y.toString())
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            // Tile servers such as OpenStreetMap require an identifying User-Agent.
            setRequestProperty("User-Agent", "GeoImage/${BuildConfig.VERSION_NAME} (Android geotag camera)")
        }
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                if (cached.exists()) BitmapFactory.decodeFile(cached.absolutePath) else null
            } else {
                val bytes = connection.inputStream.use { it.readBytes() }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { keepTile(cached, bytes) }
            }
        } catch (e: Exception) {
            if (cached.exists()) BitmapFactory.decodeFile(cached.absolutePath) else null
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Keeps a tile for next time. Written beside the old one first, so a half-written tile is never
     * used, and the map still shows when it can't be kept.
     */
    private fun keepTile(cached: File, bytes: ByteArray) {
        runCatching {
            // Android's "Clear cache" removes the folder while the app is open.
            cacheDir.mkdirs()
            val part = File(cacheDir, "${cached.name}.${System.nanoTime()}.part")
            part.writeBytes(bytes)
            if (!part.renameTo(cached)) part.delete()
        }
    }

    private fun drawPin(canvas: Canvas, cx: Float, tipY: Float, s: Float) {
        val radius = 16f * s
        val headY = tipY - 30f * s
        val path = Path().apply {
            moveTo(cx, tipY)
            lineTo(cx - radius * 0.8f, headY + radius * 0.55f)
            lineTo(cx + radius * 0.8f, headY + radius * 0.55f)
            close()
            addCircle(cx, headY, radius, Path.Direction.CW)
        }
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 0, 0, 0)
        }
        canvas.drawOval(RectF(cx - 8f * s, tipY - 3f * s, cx + 8f * s, tipY + 3f * s), shadow)
        // A white edge keeps the red pin clear of dark parts of the map.
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 5f * s
        })
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PIN_RED })
        canvas.drawCircle(cx, headY, radius * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    companion object {
        const val GOOGLE_CREDIT = "© Google"

        /**
         * The pin is the one red thing on the grey map, so the spot is easy to find. This is
         * 0xFFE53935 written as a plain number, because Android's Color can't run in unit tests.
         */
        private const val PIN_RED: Int = -0x1ac6cb

        /** The closest zoom the free terrain map has. */
        const val TERRAIN_MAX_ZOOM = 17

        /** True when a satellite tile server has been set in gradle.properties. */
        val satelliteAvailable: Boolean get() = BuildConfig.SATELLITE_TILE_URL_TEMPLATE.isNotBlank()

        /** The credit the map provider asks for. The stamp draws it over the map. */
        fun credit(type: MapType): String = when {
            type == MapType.TERRAIN -> BuildConfig.TERRAIN_ATTRIBUTION
            (type == MapType.SATELLITE || type == MapType.HYBRID) && satelliteAvailable -> BuildConfig.SATELLITE_ATTRIBUTION
            else -> BuildConfig.TILE_ATTRIBUTION
        }
    }
}
