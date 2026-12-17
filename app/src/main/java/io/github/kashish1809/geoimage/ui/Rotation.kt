package io.github.kashish1809.geoimage.ui

import android.view.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/**
 * Lays the content out as if the screen were turned by [degrees] (0, 90, 180 or 270, clockwise)
 * and draws it turned. At 90 or 270 the content gets the height as its width, so a stamp
 * laid out along the bottom ends up along the side that is at the bottom when the phone is
 * held sideways.
 */
fun Modifier.rotateLayout(degrees: Int): Modifier {
    if (degrees % 360 == 0) return this
    return layout { measurable, constraints ->
        val sideways = degrees % 180 != 0
        val turned = if (sideways) {
            Constraints(
                minWidth = constraints.minHeight,
                maxWidth = constraints.maxHeight,
                minHeight = constraints.minWidth,
                maxHeight = constraints.maxWidth,
            )
        } else {
            constraints
        }
        val placeable = measurable.measure(turned)
        val w = if (sideways) placeable.height else placeable.width
        val h = if (sideways) placeable.width else placeable.height
        layout(w, h) {
            // The layer turns around the content's centre, so centre it in the space first.
            placeable.placeWithLayer((w - placeable.width) / 2, (h - placeable.height) / 2) {
                rotationZ = degrees.toFloat()
            }
        }
    }
}

/**
 * How far to turn on-screen content, clockwise, so it reads upright for someone holding the
 * phone at [surfaceRotation] (one of the Surface.ROTATION_ values the camera is given).
 */
fun uprightDegrees(surfaceRotation: Int): Int = when (surfaceRotation) {
    Surface.ROTATION_90 -> 90
    Surface.ROTATION_180 -> 180
    Surface.ROTATION_270 -> 270
    else -> 0
}

/** The angle to animate to from [current] so the turn takes the short way round. */
fun shortestTurn(current: Float, targetDegrees: Int): Float {
    val now = ((current % 360f) + 360f) % 360f
    var delta = targetDegrees - now
    if (delta > 180f) delta -= 360f
    if (delta < -180f) delta += 360f
    return current + delta
}
