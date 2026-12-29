package io.github.kashish1809.geoimage.stamp

/**
 * Where a drawn stamp can go on a photo, in pixels. [restX] and [restY] are the place the design
 * settings give it, as a share of the free space. [inset] is kept free above it.
 */
data class StampBox(
    val frameW: Float,
    val frameH: Float,
    val stampW: Float,
    val stampH: Float,
    val inset: Float,
    val restX: Float,
    val restY: Float,
) {
    val freeX: Float get() = (frameW - stampW).coerceAtLeast(0f)
    val freeY: Float get() = (frameH - stampH - inset).coerceAtLeast(0f)

    fun resized(by: Float) = copy(stampW = stampW * by, stampH = stampH * by, inset = inset * by)
}

/**
 * The size and place someone gave the stamp on one photo. [x] and [y] are shares of the free
 * space: 0 is left or top, 1 is right or bottom. Null keeps the place from the design settings.
 */
data class StampPlacement(val scale: Float = 1f, val x: Float? = null, val y: Float? = null) {

    fun leftIn(box: StampBox): Float = (x ?: box.restX) * box.freeX

    fun topIn(box: StampBox): Float = box.inset + (y ?: box.restY) * box.freeY

    /** After a drag of [panX], [panY] pixels and a pinch of [zoom] on a stamp drawn as [box]. */
    fun moved(panX: Float, panY: Float, zoom: Float, box: StampBox): StampPlacement {
        val nextScale = (scale * zoom).coerceIn(MIN_SCALE, 1f)
        val next = box.resized(nextScale / scale)
        // A pinch grows or shrinks the stamp around its middle.
        val left = leftIn(box) + (box.stampW - next.stampW) / 2f + panX
        val top = topIn(box) + (box.stampH - next.stampH) / 2f + panY
        return StampPlacement(
            scale = nextScale,
            // A stamp as wide as the photo has nowhere to go sideways.
            x = if (next.freeX >= 1f) (left / next.freeX).coerceIn(0f, 1f) else x,
            y = if (next.freeY >= 1f) ((top - next.inset) / next.freeY).coerceIn(0f, 1f) else y,
        )
    }

    companion object {
        const val MIN_SCALE = 0.4f
    }
}
