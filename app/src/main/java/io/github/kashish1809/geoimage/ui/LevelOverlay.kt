package io.github.kashish1809.geoimage.ui

import androidx.compose.ui.platform.LocalView
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.kashish1809.geoimage.ui.theme.Muted
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * A horizon line in the middle of the viewfinder. It turns solid white when the phone is level,
 * in portrait or landscape. Only the canvas redraws when the angle changes.
 */
@Composable
fun LevelOverlay() {
    val context = LocalContext.current
    val view = LocalView.current
    val angle = remember { mutableFloatStateOf(0f) }
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager?
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val next = Math.toDegrees(atan2(event.values[0], event.values[1]).toDouble()).toFloat() -
                    // Zero on phones; some tablets' screens are turned from the way the sensor counts.
                    (view.display?.rotation ?: 0) * 90f
                // Skip tiny changes so the overlay isn't redrawn for sensor noise.
                if (abs(next - angle.floatValue) >= 0.3f) angle.floatValue = next
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (manager != null && sensor != null) {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { manager?.unregisterListener(listener) }
    }

    Canvas(Modifier.fillMaxSize()) {
        val a = angle.floatValue
        val tilt = levelTilt(a)
        val level = abs(tilt) < LEVEL_TOLERANCE_DEGREES
        val stroke = 2.dp.toPx()
        val half = size.minDimension * 0.22f
        val gap = 10.dp.toPx()
        val c = center
        val fixed = Color(0xAAFFFFFF)
        // Short fixed marks on each side show where level is.
        val upright = a - tilt
        rotate(upright, c) {
            drawLine(fixed, Offset(c.x - half - gap - 18.dp.toPx(), c.y), Offset(c.x - half - gap, c.y), stroke, StrokeCap.Round)
            drawLine(fixed, Offset(c.x + half + gap, c.y), Offset(c.x + half + gap + 18.dp.toPx(), c.y), stroke, StrokeCap.Round)
        }
        rotate(a, c) {
            drawLine(
                if (level) Color.White else Muted,
                Offset(c.x - half, c.y),
                Offset(c.x + half, c.y),
                if (level) stroke * 2 else stroke,
                StrokeCap.Round,
            )
        }
    }
}

private const val LEVEL_TOLERANCE_DEGREES = 1f

/** How far [angle] is from the nearest quarter turn: 0 when the phone is upright or sideways. */
internal fun levelTilt(angle: Float): Float = angle - (angle / 90f).roundToInt() * 90f
