package io.github.kashish1809.geoimage.stamp

import android.text.TextDirectionHeuristics
import android.graphics.Bitmap
import android.graphics.Matrix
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
import androidx.core.graphics.PathParser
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

    /** 0xFFE53935, the red of the map pin, written as a plain number like the pin's own. */

    /**
     * Renders a transparent bitmap [width] pixels wide, as tall as the stamp needs.
     * [scaleReference] sets the text size (use the short side of the frame).
     * [logo] is an optional picture drawn in the corner of the stamp. A stamp that would be taller
     * than [maxHeight] is drawn smaller, so its top isn't cut off.
     */
    fun render(
        width: Int,
        data: StampData,
        options: StampOptions,
        map: Bitmap?,
        scaleReference: Int = width,
        logo: Bitmap? = null,
        maxHeight: Int = Int.MAX_VALUE,
    ): Bitmap {
        val w = width.coerceAtLeast(64)
        var s = scaleReference.coerceAtLeast(64) / BASE_WIDTH
        var stamp = draw(w, s, data, options, map, logo)
        var tries = 0
        while (stamp.height > maxHeight && tries++ < 8) {
            // Smaller text also takes fewer lines, so step down gently.
            s *= (maxHeight.toFloat() / stamp.height).coerceIn(0.7f, 0.95f)
            stamp.recycle()
            stamp = draw(w, s, data, options, map, logo)
        }
        return stamp
    }

    private fun draw(w: Int, s: Float, data: StampData, options: StampOptions, map: Bitmap?, logo: Bitmap?): Bitmap {
        val style = Style(s, options)
        val usableLogo = logo?.takeIf { !it.isRecycled }
        return when (options.template) {
            StampTemplate.CLASSIC -> classic(w, style, data, options, map, usableLogo)
            StampTemplate.SCAN_LOCATION -> classic(w, style, data, options, map, usableLogo, withQr = true)
            StampTemplate.REPORTING -> classic(
                w, style, data, options, map, usableLogo,
                status = options.reportLabel.trim().ifBlank { "Check In" },
            )
            StampTemplate.BANNER -> banner(w, style, data, options, map, usableLogo)
            StampTemplate.MINIMAL -> minimal(w, style, data, options, usableLogo)
        }
    }

    /** On a sideways frame the stamp stops at this many times the short side, instead of running the full length. */
    const val MAX_LENGTH_OF_SHORT_SIDE = 1.1f

    /**
     * How wide the stamp is on a frame of this size: the full width of an upright frame, but on a
     * sideways one only a little more than the short side, kept to the left like the map.
     */
    fun stampWidth(frameW: Int, frameH: Int): Int =
        min(frameW, (min(frameW, frameH) * MAX_LENGTH_OF_SHORT_SIDE).roundToInt())

    /** The most of the picture's height a stamp may cover. */
    fun maxStampHeight(frameH: Int): Int = (frameH * 0.9f).roundToInt()

    /** A stamp drawn for one photo, and where it can go on it. */
    class Piece(val bitmap: Bitmap, val box: StampBox, val scale: Float)

    /** Draws the stamp for a photo of [frameW] by [frameH], at the size in [placement]. */
    fun piece(
        frameW: Int,
        frameH: Int,
        data: StampData,
        options: StampOptions,
        map: Bitmap?,
        logo: Bitmap?,
        placement: StampPlacement,
    ): Piece {
        // Moved by hand, it always has its margin underneath, so it doesn't jump on the way up.
        val atTop = options.position == StampPosition.TOP && placement.y == null
        val used = if (atTop) options else options.copy(position = StampPosition.BOTTOM)
        val fullW = stampWidth(frameW, frameH)
        val ref = min(frameW, frameH) * placement.scale
        val drawn = render((fullW * placement.scale).roundToInt(), data, used, map, ref.roundToInt(), logo, maxStampHeight(frameH))
        val s = ref / BASE_WIDTH
        val restLeft = options.align.leftOf(frameW, fullW)
        val minimal = options.template == StampTemplate.MINIMAL
        // Minimal is written against the right edge. Without the empty part it can move to the left.
        val bitmap = if (minimal) trimLeft(drawn, (14f * s).roundToInt()) else drawn
        val left = if (minimal) restLeft + fullW - bitmap.width else options.align.leftOf(frameW, bitmap.width)
        val freeX = frameW - bitmap.width
        val keepsMargin = !atTop && !minimal && options.template != StampTemplate.BANNER
        val box = StampBox(
            frameW = frameW.toFloat(),
            frameH = frameH.toFloat(),
            stampW = bitmap.width.toFloat(),
            stampH = bitmap.height.toFloat(),
            inset = if (keepsMargin) 24f * s else 0f,
            restX = if (freeX > 0) (left / freeX).coerceIn(0f, 1f) else 0f,
            restY = if (atTop) 0f else 1f,
        )
        return Piece(bitmap, box, placement.scale)
    }

    /** Cuts the empty columns off the left of [bitmap], keeping [margin] pixels of them. */
    private fun trimLeft(bitmap: Bitmap, margin: Int): Bitmap {
        val row = IntArray(bitmap.width)
        var first = bitmap.width
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            val at = row.indexOfFirst { it != 0 }
            if (at in 0 until first) first = at
        }
        val cut = first - margin
        if (cut <= 0 || first == bitmap.width) return bitmap
        return Bitmap.createBitmap(bitmap, cut, 0, bitmap.width - cut, bitmap.height).also { if (it !== bitmap) bitmap.recycle() }
    }

    /**
     * Draws the stamp along the bottom (or top) of [photo], or where [placement] puts it, and
     * returns the stamped (mutable) bitmap.
     */
    fun stampOnto(
        photo: Bitmap,
        data: StampData,
        options: StampOptions,
        map: Bitmap?,
        logo: Bitmap? = null,
        placement: StampPlacement = StampPlacement(),
    ): Bitmap {
        val out = if (photo.isMutable) photo else photo.copy(Bitmap.Config.ARGB_8888, true)
        val stamp = piece(out.width, out.height, data, options, map, logo, placement)
        val left = placement.leftIn(stamp.box).roundToInt().toFloat()
        val top = placement.topIn(stamp.box).roundToInt().toFloat()
        Canvas(out).drawBitmap(stamp.bitmap, left, top, null)
        stamp.bitmap.recycle()
        return out
    }

    /** Sizes and colours shared by the templates. */
    private class Style(val s: Float, o: StampOptions) {
        /** Scale for text and the padding around it. */
        val t: Float = s * o.textSize.scale
        val text: Int = o.textColor.argb
        val dim: Int = Color.argb(215, Color.red(text), Color.green(text), Color.blue(text))
        val panel: Int = panelShade(o, o.background.alpha)
        val tag: Int = panelShade(o, 215)
        val shadowColor: Int = panelShade(o, 200)

        private fun panelShade(o: StampOptions, alpha: Int): Int {
            val v = o.textColor.panel
            return Color.argb(alpha, v, v, v)
        }

        /** Text gets a shadow when the panel is too faint to read it against. */
        val shadow: Float = if (o.background.alpha < 120) 3f * s else 0f
        val atTop: Boolean = o.position == StampPosition.TOP
    }

    // ---------------------------------------------------------------- templates

    /**
     * Map on the left and a details card beside it. Scan Location adds a QR code at the
     * card's right end ([withQr]); Reporting puts a coloured [status] label above the map.
     */
    private fun classic(
        width: Int,
        st: Style,
        data: StampData,
        o: StampOptions,
        map: Bitmap?,
        logo: Bitmap?,
        withQr: Boolean = false,
        status: String? = null,
    ): Bitmap {
        val s = st.s
        val t = st.t
        val margin = 24f * s
        val gap = 14f * s
        val pad = 20f * t
        val radius = 18f * s
        val lineGap = 4f * t
        // Reporting keeps the left column for its label even when the map is off.
        val leftColumn = o.showMap || status != null
        val mapW = if (leftColumn) 260f * s else 0f
        val logoSize = if (logo != null) 84f * t * o.logoSize.scale else 0f
        val qrSize = if (withQr) 200f * s else 0f

        val panelLeft = margin + if (leftColumn) mapW + gap else 0f
        val panelW = (width - panelLeft - margin).coerceAtLeast(40f)
        val textW = (
            panelW - 2 * pad -
                (if (logo != null) logoSize + gap else 0f) -
                (if (withQr) qrSize + gap else 0f)
            ).roundToInt().coerceAtLeast(10)

        val title = layout(titleText(data, o), textPaint(44f * t, st.text, shadow = st.shadow, shadowColor = st.shadowColor), textW)
        val body = bodyLines(data, o).map { (text, dim) ->
            layout(text, textPaint(30f * t, if (dim) st.dim else st.text, shadow = st.shadow, shadowColor = st.shadowColor), textW)
        }
        val contentH = title.height + body.sumOf { it.height } + lineGap * body.size
        val statusH = if (status != null) 52f * s else 0f
        val panelH = maxOf(
            contentH + 2 * pad,
            if (o.showMap) mapW * 0.9f + statusH else statusH,
            if (logo != null) logoSize + 2 * pad else 0f,
            if (withQr) qrSize + 2 * gap else 0f,
        )
        val brandH = if (o.showBrand) 44f * s else 0f
        val totalH = (brandH + panelH + margin).roundToInt()

        val bmp = Bitmap.createBitmap(width, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // At the bottom the margin sits under the panel; at the top it sits above the brand tag.
        val top0 = if (st.atTop) margin else 0f
        val panelTop = top0 + brandH
        val panelRight = panelLeft + panelW

        if (o.showBrand) drawBrandTag(c, st, panelRight, top0, brandH, radius)

        c.drawRoundRect(RectF(panelLeft, panelTop, panelRight, panelTop + panelH), radius, radius, fill(st.panel))
        var y = panelTop + pad + (panelH - contentH - 2 * pad).coerceAtLeast(0f) / 2f
        y = drawLayout(c, title, panelLeft + pad, y) + lineGap
        body.forEach { y = drawLayout(c, it, panelLeft + pad, y) + lineGap }

        var right = panelRight
        if (withQr) {
            val qrTop = panelTop + (panelH - qrSize) / 2f
            drawQr(c, RectF(right - gap - qrSize, qrTop, right - gap, qrTop + qrSize), data, radius * 0.6f, s)
            right -= qrSize + gap
        }
        if (logo != null) {
            // Bottom right is where road signs and company marks usually go on site photos.
            val logoTop = when (o.logoPlacement) {
                LogoPlacement.TOP_RIGHT -> panelTop + pad
                LogoPlacement.BOTTOM_RIGHT -> panelTop + panelH - pad - logoSize
            }
            drawLogo(c, logo, RectF(right - pad - logoSize, logoTop, right - pad, logoTop + logoSize))
        }
        if (status != null) {
            drawStatus(c, RectF(margin, panelTop, margin + mapW, panelTop + statusH - 8f * s), status, o.reportColor.argb, radius * 0.6f, s)
        }
        if (o.showMap) {
            drawMap(c, RectF(margin, panelTop + statusH, margin + mapW, panelTop + panelH), radius, map, s, o.mapCredit)
        }
        return bmp
    }

    private fun banner(width: Int, st: Style, data: StampData, o: StampOptions, map: Bitmap?, logo: Bitmap?): Bitmap {
        val s = st.s
        val t = st.t
        val pad = 20f * s
        val lineGap = 3f * t
        val mapSize = if (o.showMap) 170f * s else 0f
        val logoSize = if (logo != null) 110f * t * o.logoSize.scale else 0f
        val textLeft = pad + if (o.showMap) mapSize + pad else 0f
        val textW = (width - textLeft - pad - if (logo != null) logoSize + pad else 0f).roundToInt().coerceAtLeast(10)

        val layouts = mutableListOf<StaticLayout>()
        layouts += layout(titleText(data, o), textPaint(36f * t, st.text, bold = true, shadow = st.shadow, shadowColor = st.shadowColor), textW, maxLines = 1)
        if (data.waitingForLocation) {
            layouts += layout("Waiting for GPS signal…", textPaint(27f * t, st.text, shadow = st.shadow, shadowColor = st.shadowColor), textW, maxLines = 1)
        }
        if (data.fields.isNotEmpty()) {
            layouts += layout(data.fields.joinToString("  •  "), textPaint(27f * t, st.text, shadow = st.shadow, shadowColor = st.shadowColor), textW, maxLines = 2)
        }
        val address = addressText(data, o)
        if (address.isNotBlank()) {
            layouts += layout(address, textPaint(27f * t, st.text, shadow = st.shadow, shadowColor = st.shadowColor), textW, maxLines = 2)
        }
        val meta = listOfNotNull(
            data.coordinates.takeIf { o.showCoordinates && it.isNotBlank() },
            data.details.takeIf { it.isNotBlank() },
            data.dateTime.takeIf { o.showDateTime && it.isNotBlank() },
            data.weather.takeIf { it.isNotBlank() },
        ).joinToString("  •  ")
        if (meta.isNotBlank()) layouts += layout(meta, textPaint(27f * t, st.text, shadow = st.shadow, shadowColor = st.shadowColor), textW, maxLines = 2)
        if (o.showNote && data.note.isNotBlank()) {
            layouts += layout("Note : ${data.note}", textPaint(25f * t, st.dim, shadow = st.shadow, shadowColor = st.shadowColor), textW, maxLines = 1)
        }
        val contentH = layouts.sumOf { it.height } + lineGap * (layouts.size - 1)
        val brandH = if (o.showBrand) 30f * s else 0f
        val h = maxOf(contentH + 2 * pad + brandH, mapSize + 2 * pad, if (logo != null) logoSize + 2 * pad + brandH else 0f).roundToInt()

        val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, width.toFloat(), h.toFloat(), fill(st.panel))
        var y = pad
        layouts.forEach { y = drawLayout(c, it, textLeft, y) + lineGap }
        if (o.showBrand) {
            val p = textPaint(22f * s, st.dim, shadow = st.shadow, shadowColor = st.shadowColor)
            val textLeftAt = width - pad - p.measureText(BRAND)
            val baseline = h - pad * 0.8f
            val mark = 26f * s
            drawBrandMark(c, textLeftAt - mark - 5f * s, baseline + p.descent() - mark, mark)
            c.drawText(BRAND, textLeftAt, baseline, p)
        }
        if (logo != null) {
            val top = pad
            drawLogo(c, logo, RectF(width - pad - logoSize, top, width - pad, top + logoSize))
        }
        if (o.showMap) {
            val top = (h - mapSize) / 2f
            drawMap(c, RectF(pad, top, pad + mapSize, top + mapSize), 12f * s, map, s, o.mapCredit)
        }
        return bmp
    }

    private fun minimal(width: Int, st: Style, data: StampData, o: StampOptions, logo: Bitmap?): Bitmap {
        val s = st.s
        val t = st.t
        val margin = 28f * s
        val lineGap = 2f * t
        val textShadow = 3f * s
        val textW = (width - 2 * margin).roundToInt().coerceAtLeast(10)
        // To the right. For Arabic, Hebrew or Urdu "opposite" means left, so those use "normal".
        fun toTheRight(text: String) =
            if (TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(text, 0, text.length)) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_OPPOSITE
        val title = titleText(data, o)
        val logoSize = if (logo != null) 90f * t * o.logoSize.scale else 0f
        val layouts = mutableListOf<StaticLayout>()
        layouts += layout(title, textPaint(36f * t, st.text, bold = true, shadow = textShadow, shadowColor = st.shadowColor), textW, toTheRight(title))
        bodyLines(data, o).forEach { (text, _) ->
            layouts += layout(text, textPaint(28f * t, st.text, shadow = textShadow, shadowColor = st.shadowColor), textW, toTheRight(text))
        }
        if (o.showBrand) {
            layouts += layout(BRAND, textPaint(22f * t, st.dim, shadow = textShadow, shadowColor = st.shadowColor), textW, toTheRight(BRAND))
        }
        val logoBlock = if (logo != null) logoSize + lineGap * 3 else 0f
        val textH = layouts.sumOf { it.height } + lineGap * layouts.size
        val h = (logoBlock + textH + 2 * margin).roundToInt()
        val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (st.panel ushr 24 != 0) {
            // Soft panel behind the text block, right aligned.
            val widest = layouts.maxOf { l -> (0 until l.lineCount).maxOfOrNull { l.getLineWidth(it) } ?: 0f }
            val panelW = maxOf(widest, logoSize) + margin
            c.drawRoundRect(
                RectF(width - margin / 2 - panelW - margin / 2, margin / 2, width - margin / 2, h - margin / 2),
                16f * s, 16f * s, fill(st.panel),
            )
        }
        var y = margin
        if (logo != null) {
            drawLogo(c, logo, RectF(width - margin - logoSize, y, width - margin, y + logoSize))
            y += logoBlock
        }
        layouts.forEachIndexed { i, l ->
            if (o.showBrand && i == layouts.lastIndex && l.lineCount > 0) {
                // The logo goes just left of the right-aligned GeoImage name.
                val mark = l.height * 0.95f
                val textLeftAt = margin + l.getLineLeft(0)
                drawBrandMark(c, textLeftAt - mark - 6f * s, y + (l.height - mark) / 2f, mark)
            }
            y = drawLayout(c, l, margin, y) + lineGap
        }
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
        // The user's own lines come first, like a project name under the place.
        data.fields.forEach { lines += it to false }
        val address = addressText(data, o)
        if (address.isNotBlank()) lines += address to false
        if (o.showCoordinates && data.coordinates.isNotBlank()) lines += data.coordinates to false
        if (data.details.isNotBlank()) lines += data.details to false
        if (o.showDateTime && data.dateTime.isNotBlank()) lines += data.dateTime to false
        if (data.weather.isNotBlank()) lines += data.weather to false
        if (o.showNote && data.note.isNotBlank()) lines += "Note : ${data.note}" to true
        return lines
    }

    private fun drawBrandTag(c: Canvas, st: Style, right: Float, top: Float, brandH: Float, radius: Float) {
        val s = st.s
        val p = textPaint(24f * s, st.text)
        val padH = 12f * s
        // A small gap keeps the tag from darkening the card below it.
        val tagH = brandH - 8f * s
        val mark = tagH * 0.78f
        val gap = 6f * s
        val tagW = mark + gap + p.measureText(BRAND) + 2 * padH
        c.drawRoundRect(RectF(right - tagW, top, right, top + tagH), radius * 0.6f, radius * 0.6f, fill(st.tag))
        val cy = top + tagH / 2f
        drawBrandMark(c, right - tagW + padH, cy - mark / 2f, mark)
        val baseline = cy - (p.ascent() + p.descent()) / 2f
        c.drawText(BRAND, right - tagW + padH + mark + gap, baseline, p)
    }

    /**
     * The app's logo exactly as its launcher icon shows it: a black rounded tile with a white
     * camera whose lens is a black map pin with a white centre. Drawn from the icon's own paths,
     * so it stays sharp at any photo size and reads on light and dark stamps alike.
     */
    private fun drawBrandMark(c: Canvas, left: Float, top: Float, size: Float) {
        val corner = size * 0.22f
        c.drawRoundRect(RectF(left, top, left + size, top + size), corner, corner, fill(Color.BLACK))
        val m = Matrix()
        // Launchers show the middle 72 units of the icon's 108 unit canvas, from (18, 18).
        m.setTranslate(-18f, -18f)
        m.postScale(size / 72f, size / 72f)
        m.postTranslate(left, top)
        fun draw(path: Path, color: Int) {
            val copy = Path(path)
            copy.transform(m)
            c.drawPath(copy, fill(color))
        }
        draw(MarkPaths.body, Color.WHITE)
        draw(MarkPaths.pin, Color.BLACK)
        draw(MarkPaths.dot, Color.WHITE)
    }

    /** Paths from res/drawable/ic_launcher_foreground.xml, read once. */
    private object MarkPaths {
        val body: Path = PathParser.createPathFromPathData(
            "M34,40 h8 l4,-5 h16 l4,5 h8 a4,4 0 0 1 4,4 v26 a4,4 0 0 1 -4,4 h-40 a4,4 0 0 1 -4,-4 v-26 a4,4 0 0 1 4,-4 z"
        )
        val pin: Path = PathParser.createPathFromPathData(
            "M54,45 a9,9 0 0 1 9,9 c0,7 -9,15 -9,15 c0,0 -9,-8 -9,-15 a9,9 0 0 1 9,-9 z"
        )
        val dot: Path = PathParser.createPathFromPathData(
            "M54,54 m-3.5,0 a3.5,3.5 0 1 0 7,0 a3.5,3.5 0 1 0 -7,0"
        )
    }

    /** A white tile holding the location's QR code, or a note while there's no GPS fix. */
    private fun drawQr(c: Canvas, box: RectF, data: StampData, radius: Float, s: Float) {
        c.drawRoundRect(box, radius, radius, fill(Color.WHITE))
        val lat = data.latitude
        val lng = data.longitude
        if (lat == null || lng == null) {
            val p = textPaint(24f * s, Color.DKGRAY)
            val text = "No GPS yet"
            c.drawText(text, box.centerX() - p.measureText(text) / 2f, box.centerY() - (p.ascent() + p.descent()) / 2f, p)
            return
        }
        val matrix = LocationQr.forPoint(lat, lng)
        // The white border around the code is the quiet zone scanners need.
        val inner = box.width() - 2 * 14f * s
        val cell = inner / matrix.width
        val left = box.left + (box.width() - cell * matrix.width) / 2f
        val top = box.top + (box.height() - cell * matrix.height) / 2f
        // Plain squares with no smoothing, so neighbouring modules join without hairline gaps.
        val dark = Paint().apply { color = Color.BLACK }
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix.get(x, y)) {
                    c.drawRect(left + x * cell, top + y * cell, left + (x + 1) * cell + 0.5f, top + (y + 1) * cell + 0.5f, dark)
                }
            }
        }
    }

    /** The coloured label at the top of the Reporting design, e.g. "Check In". */
    private fun drawStatus(c: Canvas, box: RectF, label: String, color: Int, radius: Float, s: Float) {
        c.drawRoundRect(box, radius, radius, fill(color))
        val p = textPaint(28f * s, Color.WHITE, bold = true)
        val room = box.width() - 16f * s
        val wanted = p.measureText(label)
        if (wanted > room) p.textSize = p.textSize * room / wanted
        c.drawText(label, box.centerX() - p.measureText(label) / 2f, box.centerY() - (p.ascent() + p.descent()) / 2f, p)
    }

    private fun drawMap(c: Canvas, dst: RectF, radius: Float, map: Bitmap?, s: Float, credit: String) {
        c.save()
        c.clipPath(Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) })
        if (map != null && !map.isRecycled) {
            c.drawBitmap(map, centerCrop(map.width, map.height, dst.width(), dst.height()), dst, Paint(Paint.FILTER_BITMAP_FLAG))
            drawMapCredit(c, dst, credit, s)
        } else {
            c.drawRect(dst, fill(Color.rgb(64, 64, 64)))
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

    /** Drawn after the map is cropped, and shrunk if needed, so the credit is always complete. */
    private fun drawMapCredit(c: Canvas, dst: RectF, credit: String, s: Float) {
        if (credit.isBlank()) return
        val pad = 5f * s
        val p = textPaint(15f * s, Color.rgb(40, 40, 40))
        val room = dst.width() - 4 * pad
        val wanted = p.measureText(credit)
        if (wanted > room) p.textSize = p.textSize * room / wanted
        c.drawRect(dst.left, dst.bottom - p.textSize - 2 * pad, dst.right, dst.bottom, fill(Color.argb(190, 255, 255, 255)))
        c.drawText(credit, dst.centerX() - p.measureText(credit) / 2f, dst.bottom - pad - p.descent() / 2f, p)
    }

    /** Draws [logo] fitted inside [box], keeping its shape. */
    private fun drawLogo(c: Canvas, logo: Bitmap, box: RectF) {
        val scale = min(box.width() / logo.width, box.height() / logo.height)
        val w = logo.width * scale
        val h = logo.height * scale
        val left = box.right - w
        val top = box.top + (box.height() - h) / 2f
        c.drawBitmap(logo, null, RectF(left, top, left + w, top + h), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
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

    private fun textPaint(size: Float, color: Int, bold: Boolean = false, shadow: Float = 0f, shadowColor: Int = Color.BLACK) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            if (shadow > 0f) setShadowLayer(shadow, 0f, shadow / 2f, shadowColor)
        }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private val DIM_TEXT = Color.rgb(214, 214, 214)
}
