package io.github.kashish1809.geoimage.stamp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Draws the location stamp. The same code draws the live preview overlay, the stamp burned
 * into saved photos and the overlay burned into video, so what you see is what you get.
 *
 * Sizes are designed for a 1080 px wide portrait frame and scaled from there.
 */
object StampRenderer {
    private const val BASE_WIDTH = 1080f
    private const val BRAND = "GeoImage"

    /**
     * Renders a transparent bitmap [width] pixels wide, as tall as the stamp needs.
     * [scaleReference] sets the text size (use the short side of the frame).
     */
    fun render(
        width: Int,
        data: StampData,
        options: StampOptions,
        map: Bitmap?,
        scaleReference: Int = width,
    ): Bitmap {
        val w = width.coerceAtLeast(64)
        val s = scaleReference.coerceAtLeast(64) / BASE_WIDTH
        return when (options.template) {
            StampTemplate.CLASSIC -> classic(w, s, data, options, map)
            StampTemplate.BANNER -> banner(w, s, data, options, map)
            StampTemplate.MINIMAL -> minimal(w, s, data, options)
        }
    }

    /** Draws the stamp along the bottom of [photo] and returns the stamped (mutable) bitmap. */
    fun stampOnto(photo: Bitmap, data: StampData, options: StampOptions, map: Bitmap?): Bitmap {
        val out = if (photo.isMutable) photo else photo.copy(Bitmap.Config.ARGB_8888, true)
        val stamp = render(out.width, data, options, map, min(out.width, out.height))
        Canvas(out).drawBitmap(stamp, 0f, (out.height - stamp.height).toFloat(), null)
        stamp.recycle()
        return out
    }

    // ---------------------------------------------------------------- templates

    private fun classic(width: Int, s: Float, data: StampData, o: StampOptions, map: Bitmap?): Bitmap {
        val margin = 24f * s
        val gap = 14f * s
        val pad = 20f * s
        val radius = 18f * s
        val lineGap = 4f * s
        val mapW = if (o.showMap) 260f * s else 0f

        val panelLeft = margin + if (o.showMap) mapW + gap else 0f
        val panelW = (width - panelLeft - margin).coerceAtLeast(40f)
        val textW = (panelW - 2 * pad).roundToInt().coerceAtLeast(10)

        val title = layout(titleText(data, o), textPaint(44f * s, Color.WHITE), textW)
        val body = bodyLines(data, o).map { (text, dim) ->
            layout(text, textPaint(30f * s, if (dim) DIM_TEXT else Color.WHITE), textW)
        }
        val contentH = title.height + body.sumOf { it.height } + lineGap * body.size
        val panelH = max(contentH + 2 * pad, if (o.showMap) mapW * 0.9f else 0f)
        val brandH = if (o.showBrand) 44f * s else 0f
        val totalH = (brandH + panelH + margin).roundToInt()

        val bmp = Bitmap.createBitmap(width, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val panelTop = brandH
        val panelRight = panelLeft + panelW

        if (o.showBrand) drawBrandTag(c, panelRight, brandH, radius, s)

        c.drawRoundRect(RectF(panelLeft, panelTop, panelRight, panelTop + panelH), radius, radius, fill(PANEL_BG))
        var y = panelTop + pad + (panelH - contentH - 2 * pad).coerceAtLeast(0f) / 2f
        y = drawLayout(c, title, panelLeft + pad, y) + lineGap
        body.forEach { y = drawLayout(c, it, panelLeft + pad, y) + lineGap }

        if (o.showMap) {
            drawMap(c, RectF(margin, panelTop, margin + mapW, panelTop + panelH), radius, map, s)
        }
        return bmp
    }

    private fun banner(width: Int, s: Float, data: StampData, o: StampOptions, map: Bitmap?): Bitmap {
        val pad = 20f * s
        val lineGap = 3f * s
        val mapSize = if (o.showMap) 170f * s else 0f
        val textLeft = pad + if (o.showMap) mapSize + pad else 0f
        val textW = (width - textLeft - pad).roundToInt().coerceAtLeast(10)

        val layouts = mutableListOf<StaticLayout>()
        layouts += layout(titleText(data, o), textPaint(36f * s, Color.WHITE, bold = true), textW, maxLines = 1)
        if (data.waitingForLocation) {
            layouts += layout("Waiting for GPS signal…", textPaint(27f * s, Color.WHITE), textW, maxLines = 1)
        }
        val address = addressText(data, o)
        if (address.isNotBlank()) {
            layouts += layout(address, textPaint(27f * s, Color.WHITE), textW, maxLines = 2)
        }
        val meta = listOfNotNull(
            data.coordinates.takeIf { o.showCoordinates && it.isNotBlank() },
            data.dateTime.takeIf { o.showDateTime },
        ).joinToString("  •  ")
        if (meta.isNotBlank()) layouts += layout(meta, textPaint(27f * s, Color.WHITE), textW, maxLines = 2)
        if (o.showNote && data.note.isNotBlank()) {
            layouts += layout("Note : ${data.note}", textPaint(25f * s, DIM_TEXT), textW, maxLines = 1)
        }
        val contentH = layouts.sumOf { it.height } + lineGap * (layouts.size - 1)
        val brandH = if (o.showBrand) 30f * s else 0f
        val h = max(contentH + 2 * pad + brandH, mapSize + 2 * pad).roundToInt()

        val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, width.toFloat(), h.toFloat(), fill(PANEL_BG))
        var y = pad
        layouts.forEach { y = drawLayout(c, it, textLeft, y) + lineGap }
        if (o.showBrand) {
            val p = textPaint(22f * s, DIM_TEXT)
            c.drawText(BRAND, width - pad - p.measureText(BRAND), h - pad * 0.8f, p)
        }
        if (o.showMap) {
            val top = (h - mapSize) / 2f
            drawMap(c, RectF(pad, top, pad + mapSize, top + mapSize), 12f * s, map, s)
        }
        return bmp
    }

    private fun minimal(width: Int, s: Float, data: StampData, o: StampOptions): Bitmap {
        val margin = 28f * s
        val lineGap = 2f * s
        val textW = (width - 2 * margin).roundToInt().coerceAtLeast(10)
        val align = Layout.Alignment.ALIGN_OPPOSITE
        val layouts = mutableListOf<StaticLayout>()
        layouts += layout(titleText(data, o), textPaint(36f * s, Color.WHITE, bold = true, shadow = 3f * s), textW, align)
        bodyLines(data, o).forEach { (text, _) ->
            layouts += layout(text, textPaint(28f * s, Color.WHITE, shadow = 3f * s), textW, align)
        }
        if (o.showBrand) {
            layouts += layout(BRAND, textPaint(22f * s, DIM_TEXT, shadow = 3f * s), textW, align)
        }
        val h = (layouts.sumOf { it.height } + lineGap * layouts.size + 2 * margin).roundToInt()
        val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        var y = margin
        layouts.forEach { y = drawLayout(c, it, margin, y) + lineGap }
        return bmp
    }

    // ---------------------------------------------------------------- pieces

    private fun titleText(data: StampData, o: StampOptions): String =
        if (o.showFlag && data.flag.isNotBlank()) "${data.title} ${data.flag}" else data.title

    private fun addressText(data: StampData, o: StampOptions): String {
        val code = data.plusCode.takeIf { o.showPlusCode && it.isNotBlank() }
        val address = data.address.takeIf { o.showAddress && it.isNotBlank() }
        return listOfNotNull(code, address).joinToString(" ")
    }

    /** Body lines as (text, dimmed). */
    private fun bodyLines(data: StampData, o: StampOptions): List<Pair<String, Boolean>> {
        val lines = mutableListOf<Pair<String, Boolean>>()
        if (data.waitingForLocation) lines += "Waiting for GPS signal…" to false
        val address = addressText(data, o)
        if (address.isNotBlank()) lines += address to false
        if (o.showCoordinates && data.coordinates.isNotBlank()) lines += data.coordinates to false
        if (o.showDateTime && data.dateTime.isNotBlank()) lines += data.dateTime to false
        if (o.showNote && data.note.isNotBlank()) lines += "Note : ${data.note}" to true
        return lines
    }

    private fun drawBrandTag(c: Canvas, right: Float, brandH: Float, radius: Float, s: Float) {
        val p = textPaint(24f * s, Color.WHITE)
        val dot = 7f * s
        val padH = 14f * s
        val tagW = p.measureText(BRAND) + 2 * padH + dot * 2 + 8f * s
        c.drawRoundRect(RectF(right - tagW, 0f, right, brandH + radius), radius * 0.6f, radius * 0.6f, fill(TAG_BG))
        val cy = brandH / 2f
        c.drawCircle(right - tagW + padH + dot, cy, dot, fill(Color.rgb(76, 175, 80)))
        val baseline = cy - (p.ascent() + p.descent()) / 2f
        c.drawText(BRAND, right - tagW + padH + dot * 2 + 8f * s, baseline, p)
    }

    private fun drawMap(c: Canvas, dst: RectF, radius: Float, map: Bitmap?, s: Float) {
        c.save()
        c.clipPath(Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) })
        if (map != null && !map.isRecycled) {
            c.drawBitmap(map, centerCrop(map.width, map.height, dst.width(), dst.height()), dst, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            c.drawRect(dst, fill(Color.rgb(55, 71, 79)))
            val p = textPaint(24f * s, DIM_TEXT)
            val text = "Map"
            c.drawText(text, dst.centerX() - p.measureText(text) / 2f, dst.centerY() - (p.ascent() + p.descent()) / 2f, p)
        }
        c.restore()
        c.drawRoundRect(dst, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * s
            color = Color.argb(140, 255, 255, 255)
        })
    }

    private fun centerCrop(srcW: Int, srcH: Int, dstW: Float, dstH: Float): Rect {
        val srcRatio = srcW.toFloat() / srcH
        val dstRatio = dstW / dstH
        return if (srcRatio > dstRatio) {
            val w = (srcH * dstRatio).roundToInt()
            val left = (srcW - w) / 2
            Rect(left, 0, left + w, srcH)
        } else {
            val h = (srcW / dstRatio).roundToInt()
            val top = (srcH - h) / 2
            Rect(0, top, srcW, top + h)
        }
    }

    private fun drawLayout(c: Canvas, layout: StaticLayout, x: Float, y: Float): Float {
        c.save()
        c.translate(x, y)
        layout.draw(c)
        c.restore()
        return y + layout.height
    }

    private fun layout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        maxLines: Int = Int.MAX_VALUE,
    ): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
        .setAlignment(align)
        .setIncludePad(false)
        .setLineSpacing(0f, 1.05f)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()

    private fun textPaint(size: Float, color: Int, bold: Boolean = false, shadow: Float = 0f) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            if (shadow > 0f) setShadowLayer(shadow, 0f, shadow / 2f, Color.argb(200, 0, 0, 0))
        }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private val PANEL_BG = Color.argb(150, 20, 20, 20)
    private val TAG_BG = Color.argb(215, 32, 32, 32)
    private val DIM_TEXT = Color.rgb(214, 214, 214)
}
