package io.github.kashish1809.geoimage.location

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.math.abs

/**
 * Streams the direction the back camera faces, in degrees from magnetic north (0 to 359),
 * assuming the phone is held upright. Small wobbles are ignored so the stamp is not
 * redrawn many times a second.
 */
class HeadingTracker(context: Context) {
    private val sensors = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager?

    fun updates(minChangeDegrees: Float = 3f): Flow<Float> {
        val manager = sensors ?: return emptyFlow()
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return emptyFlow()
        return callbackFlow {
            val rotation = FloatArray(9)
            val remapped = FloatArray(9)
            val orientation = FloatArray(3)
            var last: Float? = null
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(rotation, event.values)
                    // Remap so the azimuth is where the camera points, not where the top edge points.
                    SensorManager.remapCoordinateSystem(rotation, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped)
                    SensorManager.getOrientation(remapped, orientation)
                    val degrees = normalize(Math.toDegrees(orientation[0].toDouble()).toFloat())
                    val previous = last
                    if (previous == null || angleBetween(previous, degrees) >= minChangeDegrees) {
                        last = degrees
                        trySend(degrees)
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            awaitClose { manager.unregisterListener(listener) }
        }
    }

    companion object {
        fun normalize(degrees: Float): Float = ((degrees % 360f) + 360f) % 360f

        /** Smallest difference between two compass angles, 0 to 180. */
        fun angleBetween(a: Float, b: Float): Float {
            val d = abs(normalize(a) - normalize(b))
            return if (d > 180f) 360f - d else d
        }
    }
}
