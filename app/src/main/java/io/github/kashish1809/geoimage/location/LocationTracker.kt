package io.github.kashish1809.geoimage.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import android.os.SystemClock
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Streams high-accuracy fixes from the fused location provider. */
class LocationTracker(context: Context) {
    private val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)

    @SuppressLint("MissingPermission")
    fun updates(intervalMs: Long = 2_000L): Flow<Location> = callbackFlow {
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(1_000L)
            // Skip updates for GPS jitter under a metre, so the stamp isn't redrawn for nothing.
            .setMinUpdateDistanceMeters(1f)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }
        try {
            client.lastLocation.addOnSuccessListener { last ->
                // The cached fix can be hours old and from another place, so only use a recent one.
                if (last != null && LocationFreshness.isRecent(last.elapsedRealtimeNanos, SystemClock.elapsedRealtimeNanos())) {
                    trySend(last)
                }
            }
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            close(e)
        }
        awaitClose { client.removeLocationUpdates(callback) }
    }
}
