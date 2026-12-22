package io.github.kashish1809.geoimage.route

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.HandlerThread
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import io.github.kashish1809.geoimage.MainActivity
import io.github.kashish1809.geoimage.R

/**
 * Records the route while the screen is off or another app is open. It runs as a foreground
 * service, so Android shows a notification with the distance and a Stop button the whole time.
 * It is only ever started from the open app, which Android requires for location.
 */
class RouteService : Service() {
    private val client by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private val store by lazy { RouteStore.get(this) }
    // Points are saved to storage as they arrive, so they are handled off the main thread.
    private val worker = HandlerThread("geoimage-route").apply { start() }
    private var listening = false
    @Volatile private var lastNotified = 0L

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach { loc ->
                store.add(
                    RoutePoint(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        time = loc.time,
                        altitude = if (loc.hasAltitude()) loc.altitude else null,
                        accuracy = if (loc.hasAccuracy()) loc.accuracy else 0f,
                    )
                )
            }
            // The distance in the notification changes at most every 10 seconds.
            val now = System.currentTimeMillis()
            if (now - lastNotified > 10_000 && store.active != null) {
                lastNotified = now
                getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification())
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                finish()
                return START_NOT_STICKY
            }
            else -> begin()
        }
        // If Android ends the app, the route is closed at its last fix rather than restarted
        // from the background, which newer Android doesn't allow for location.
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun begin() {
        if (!hasLocation(this)) {
            stopSelf()
            return
        }
        createChannel()
        store.start(System.currentTimeMillis())
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
        } catch (e: Exception) {
            // Android refused (for example, the app was no longer open). Close the route cleanly.
            store.stop(System.currentTimeMillis())
            stopSelf()
            return
        }
        if (!listening) {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVAL_MS)
                .setMinUpdateIntervalMillis(2_000L)
                .setMinUpdateDistanceMeters(RouteMath.MIN_STEP_M.toFloat())
                .build()
            client.requestLocationUpdates(request, callback, worker.looper)
            listening = true
        }
    }

    private fun finish() {
        if (listening) client.removeLocationUpdates(callback)
        listening = false
        store.stop(System.currentTimeMillis())
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        // In case one more update was posted while stopping.
        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        stopSelf()
    }

    override fun onDestroy() {
        if (listening) {
            client.removeLocationUpdates(callback)
            listening = false
            store.stop(System.currentTimeMillis())
        }
        // A late update posted after this is dropped quietly.
        worker.quitSafely()
        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "Route recording", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shown while GeoImage records your route"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun notification(): Notification {
        val route = store.active
        val text = if (route == null) "Starting…" else
            "${RouteMath.formatDistance(route.distanceMeters)} · ${RouteMath.formatDuration(route.durationMs())}"
        val open = PendingIntent.getActivity(
            this, 0,
            // The same as tapping the app's icon, so it returns to the open app instead of adding a copy.
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, RouteService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_route)
            .setContentTitle("Recording your route")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "route_recording"
        private const val NOTIFICATION_ID = 41
        private const val ACTION_STOP = "io.github.kashish1809.geoimage.route.STOP"
        private const val INTERVAL_MS = 5_000L

        fun hasLocation(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        fun hasPreciseLocation(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

        /** Starts recording. Call only while the app is open. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, RouteService::class.java))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, RouteService::class.java).setAction(ACTION_STOP))
        }
    }
}
