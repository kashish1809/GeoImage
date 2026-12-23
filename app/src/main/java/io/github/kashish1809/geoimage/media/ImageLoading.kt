package io.github.kashish1809.geoimage.media

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.graphics.ImageDecoder
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

/** Loads pictures the user picks, at a size that fits in memory. */
object ImageLoading {

    /** A picked photo, loaded small enough to fit in memory. */
    class Picked(val bitmap: Bitmap, val upright: Boolean)

    /**
     * Loads a photo picked to be stamped, at no more than [maxSide] on its longer side. Phones
     * now take 50 megapixel photos and more, which don't fit in memory at full size. On Android 9
     * and newer the photo is scaled while it is read, which also handles HEIC photos and turns
     * the photo upright; older phones read a smaller copy of it.
     */
    fun decodePicked(context: Context, uri: Uri, maxSide: Int): Picked? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val longest = max(info.size.width, info.size.height)
                    if (longest > maxSide) {
                        val scale = maxSide.toFloat() / longest
                        decoder.setTargetSize(
                            (info.size.width * scale).roundToInt().coerceAtLeast(1),
                            (info.size.height * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                    // Drawn on with a Canvas, so it must be an ordinary, changeable bitmap.
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                }
            }.getOrNull()?.let { return Picked(it, upright = true) }
        }
        val bitmap = runCatching { decodeSampled(context, uri, maxSide) }.getOrNull() ?: return null
        return Picked(bitmap, upright = false)
    }

    /** Decodes [uri] so that its longer side is no more than [maxSide], or a little under. */
    fun decodeSampled(context: Context, uri: Uri, maxSide: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // Only the size is read here, so decodeStream always answers null. That isn't a failure.
        val input = resolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
        input.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longest = max(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(longest, maxSide)
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = true
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    /** Smallest power of two that brings the longest side down to [maxSide] or less. */
    fun sampleSizeFor(longest: Int, maxSide: Int): Int {
        var sample = 1
        while (longest / sample > maxSide) sample *= 2
        return sample
    }

    /** Scales [bitmap] down so its longer side is at most [maxSide]. Returns the same bitmap if it already fits. */
    fun fitWithin(bitmap: Bitmap, maxSide: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxSide) return bitmap
        val scale = maxSide.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).roundToInt().coerceAtLeast(1),
            (bitmap.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    /** Turns and flips [bitmap] the way its EXIF orientation says, so it is upright. */
    fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                m.setRotate(90f)
                m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> m.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                m.setRotate(-90f)
                m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> m.setRotate(-90f)
            else -> return bitmap
        }
        val turned = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        if (turned !== bitmap) bitmap.recycle()
        return turned
    }
}
