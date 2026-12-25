package io.github.kashish1809.geoimage.location

import android.content.Context
import android.location.Location
import androidx.core.location.LocationCompat
import androidx.core.location.altitude.AltitudeConverterCompat

/**
 * GPS gives height above a smooth model of the Earth, which in India is tens of metres away from
 * height above sea level. Photos and maps expect sea level, so it is worked out on the phone.
 */
object Altitude {

    /** Adds the height above sea level to [location]. Slow the first time, so call it off the main thread. */
    fun addSeaLevel(context: Context, location: Location) {
        if (!location.hasAltitude() || LocationCompat.hasMslAltitude(location)) return
        runCatching { AltitudeConverterCompat.addMslAltitudeToLocation(context.applicationContext, location) }
    }

    /** Height above sea level when known, otherwise the plain GPS height, or null when there is none. */
    fun metres(location: Location): Double? = when {
        LocationCompat.hasMslAltitude(location) -> LocationCompat.getMslAltitudeMeters(location)
        location.hasAltitude() -> location.altitude
        else -> null
    }
}
