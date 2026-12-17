package io.github.kashish1809.geoimage.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import io.github.kashish1809.geoimage.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/**
 * Builds a small map image centred on a coordinate, with a pin, from slippy-map tiles.
 * Defaults to OpenStreetMap tiles (no key). Tiles are cached on disk for a week.
 */
class MapThumbnailProvider(context: Context) {
    private val cacheDir = File(context.applicationContext.cacheDir, "tiles").apply { mkdirs() }

    suspend fun thumbnail(latitude: Double, longitude: Double, zoom: Int, sizePx: Int = 320): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching { build(latitude, longitude, zoom.coerceIn(3, 19), sizePx) }.getOrNull()
        }

    private fun build(lat: Double, lng: Double, zoom: Int, size: Int): Bitmap? {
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
        canvas.drawColor(Color.rgb(230, 226, 218))
        var drewAny = false
        for (ty in firstY..lastY) {
            if (ty < 0 || ty >= n) continue
            for (tx in firstX..lastX) {
                val wrappedX = ((tx % n) + n) % n
                val tile = loadTile(zoom, wrappedX, ty) ?: continue
                canvas.drawBitmap(
                    tile,
                    (tx * tileSize - left).toFloat(),
                    (ty * tileSize - top).toFloat(),
                    null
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
        drawAttribution(canvas, size, size / 320f)
        return out
    }

    private fun loadTile(z: Int, x: Int, y: Int): Bitmap? {
        val cached = File(cacheDir, "${z}_${x}_${y}.png")
        val maxAge = 7L * 24 * 60 * 60 * 1000
        if (cached.exists() && System.currentTimeMillis() - cached.lastModified() < maxAge) {
            BitmapFactory.decodeFile(cached.absolutePath)?.let { return it }
        }
        val url = BuildConfig.TILE_URL_TEMPLATE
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
                cached.writeBytes(bytes)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } catch (e: Exception) {
            if (cached.exists()) BitmapFactory.decodeFile(cached.absolutePath) else null
        } finally {
            connection.disconnect()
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
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(229, 57, 53) })
        canvas.drawCircle(cx, headY, radius * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    private fun drawAttribution(canvas: Canvas, size: Int, s: Float) {
        val text = BuildConfig.TILE_ATTRIBUTION
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(40, 40, 40)
            textSize = 13f * s
        }
        val w = paint.measureText(text)
        val pad = 4f * s
        val bg = Paint().apply { color = Color.argb(190, 255, 255, 255) }
        canvas.drawRect(size - w - 2 * pad, size - paint.textSize - 2 * pad, size.toFloat(), size.toFloat(), bg)
        canvas.drawText(text, size - w - pad, size - pad - paint.descent(), paint)
    }
}
