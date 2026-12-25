package io.github.kashish1809.geoimage.location

import android.content.Context
import android.location.Location
import androidx.core.location.LocationCompat
import android.location.altitude.AltitudeConverter
import android.os.Build

/**
 * GPS gives height above a smooth model of the Earth, which in India is tens of metres away from
 * height above sea level. Photos and maps expect sea level, so it is worked out on the phone.
 */
object Altitude {

    /** Android 14 and newer can work this out on the phone. Made once, since it loads a map of the Earth's shape. */
    private val converter by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) AltitudeConverter() else null
    }

    /**
     * Adds the height above sea level to [location] on Android 14 and newer; older phones keep the GPS
     * height. Slow the first time, so call it off the main thread.
     */
    fun addSeaLevel(context: Context, location: Location) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        if (!location.hasAltitude() || LocationCompat.hasMslAltitude(location)) return
        runCatching { converter?.addMslAltitudeToLocation(context.applicationContext, location) }
    }

    /** Height above sea level when known, otherwise the plain GPS height, or null when there is none. */
    fun metres(location: Location): Double? = when {
        LocationCompat.hasMslAltitude(location) -> LocationCompat.getMslAltitudeMeters(location)
        location.hasAltitude() -> location.altitude
        else -> null
    }
}
