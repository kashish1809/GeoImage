package io.github.kashish1809.geoimage.stamp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.roundToInt

/** Where the two photos go in a before and after picture. */
enum class ComparisonLayout { SIDE_BY_SIDE, STACKED }

/**
 * Puts a before photo and an after photo into one picture, each with a label and its date, so
 * the change at one place can be shown in a single image.
 */
object Comparison {

    /** Upright photos sit side by side; sideways ones are stacked, so the picture isn't a strip. */
    fun layoutFor(beforeW: Int, beforeH: Int, afterW: Int, afterH: Int): ComparisonLayout =
        if (beforeW > beforeH && afterW > afterH) ComparisonLayout.STACKED else ComparisonLayout.SIDE_BY_SIDE

    /**
     * Builds the picture. [beforeLabel] and [afterLabel] are shown on a band above each photo,
     * such as "BEFORE · 12 Dec 2026, 10:01 am".
     */
    fun build(before: Bitmap, after: Bitmap, beforeLabel: String, afterLabel: String): Bitmap {
        val layout = layoutFor(before.width, before.height, after.width, after.height)
        // Both photos are shown at the same height (side by side) or width (stacked).
        val side = if (layout == ComparisonLayout.SIDE_BY_SIDE) minOf(before.height, after.height) else minOf(before.width, after.width)
        fun sizeOf(b: Bitmap): Pair<Int, Int> = if (layout == ComparisonLayout.SIDE_BY_SIDE) {
            (b.width * side.toFloat() / b.height).roundToInt() to side
        } else {
            side to (b.height * side.toFloat() / b.width).roundToInt()
        }
        val (bw, bh) = sizeOf(before)
        val (aw, ah) = sizeOf(after)
        val shortSide = minOf(bw, bh, aw, ah)
        val band = (shortSide * 0.08f).roundToInt().coerceAtLeast(24)
        val gap = (shortSide * 0.012f).roundToInt().coerceAtLeast(4)

        val width = if (layout == ComparisonLayout.SIDE_BY_SIDE) bw + gap + aw else side
        val height = if (layout == ComparisonLayout.SIDE_BY_SIDE) band + side else band + bh + gap + band + ah
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.BLACK)
        val photoPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = band * 0.46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun draw(photo: Bitmap, label: String, left: Int, top: Int, w: Int, h: Int) {
            val pad = band * 0.35f
            val baseline = top + band / 2f - (text.ascent() + text.descent()) / 2f
            c.drawText(ellipsize(label, text, w - 2 * pad), left + pad, baseline, text)
            c.drawBitmap(photo, Rect(0, 0, photo.width, photo.height), RectF(left.toFloat(), (top + band).toFloat(), (left + w).toFloat(), (top + band + h).toFloat()), photoPaint)
        }

        if (layout == ComparisonLayout.SIDE_BY_SIDE) {
            draw(before, beforeLabel, 0, 0, bw, bh)
            draw(after, afterLabel, bw + gap, 0, aw, ah)
        } else {
            draw(before, beforeLabel, 0, 0, bw, bh)
            draw(after, afterLabel, 0, band + bh + gap, aw, ah)
        }
        return out
    }

    private fun ellipsize(label: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(label) <= maxWidth) return label
        var end = label.length
        while (end > 1 && paint.measureText(label.substring(0, end) + "…") > maxWidth) end--
        return label.substring(0, end) + "…"
    }
}
