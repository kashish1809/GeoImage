package io.github.kashish1809.geoimage.route

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One GPS fix on a recorded route. */
data class RoutePoint(
    val latitude: Double,
    val longitude: Double,
    val time: Long,
    val altitude: Double? = null,
    val accuracy: Float = 0f,
)

/** A recorded route: when it started and stopped, and the fixes along it. */
data class Route(
    val id: Long,
    val startedAt: Long,
    val endedAt: Long?,
    val points: List<RoutePoint>,
) {
    val recording: Boolean get() = endedAt == null
    val distanceMeters: Double get() = RouteMath.length(points)
    fun durationMs(now: Long = System.currentTimeMillis()): Long = (endedAt ?: now) - startedAt
}

object RouteMath {
    /** Fixes less sure than this are left out of a route, so it doesn't zigzag. */
    const val MAX_ACCURACY_M = 35f
    /** A new fix is kept once the phone has moved at least this far from the last one. */
    const val MIN_STEP_M = 5.0

    fun distance(a: RoutePoint, b: RoutePoint): Double = distance(a.latitude, a.longitude, b.latitude, b.longitude)

    /** Great-circle distance in metres. */
    fun distance(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    fun length(points: List<RoutePoint>): Double = points.zipWithNext { a, b -> distance(a, b) }.sum()

    /** Whether [next] adds to the route after [last]: sure enough, and far enough along. */
    fun keep(last: RoutePoint?, next: RoutePoint): Boolean {
        if (next.accuracy > MAX_ACCURACY_M) return false
        if (last == null) return true
        return distance(last, next) >= maxOf(MIN_STEP_M, next.accuracy / 2.0)
    }

    /** "850 m" under a kilometre, "1.25 km" above. */
    fun formatDistance(meters: Double): String =
        if (meters < 1000) "${meters.toInt()} m" else String.format(Locale.US, "%.2f km", meters / 1000)

    /** "4 min", "1 h 05 min". */
    fun formatDuration(ms: Long): String {
        val minutes = (ms / 60_000).coerceAtLeast(0)
        return if (minutes < 60) "$minutes min" else String.format(Locale.US, "%d h %02d min", minutes / 60, minutes % 60)
    }
}

/** Writes a route as GPX 1.1, which maps, fitness and GIS apps open. */
object Gpx {
    fun build(route: Route, name: String): String {
        val time = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append("""<gpx version="1.1" creator="GeoImage" xmlns="http://www.topografix.com/GPX/1/1">""").append('\n')
        sb.append("  <metadata><name>").append(xml(name)).append("</name><time>")
            .append(time.format(Date(route.startedAt))).append("</time></metadata>\n")
        sb.append("  <trk><name>").append(xml(name)).append("</name><trkseg>\n")
        route.points.forEach { p ->
            sb.append(String.format(Locale.US, "    <trkpt lat=\"%.7f\" lon=\"%.7f\">", p.latitude, p.longitude))
            p.altitude?.let { sb.append(String.format(Locale.US, "<ele>%.1f</ele>", it)) }
            sb.append("<time>").append(time.format(Date(p.time))).append("</time></trkpt>\n")
        }
        sb.append("  </trkseg></trk>\n</gpx>\n")
        return sb.toString()
    }

    private fun xml(value: String): String = value
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}

object RouteNames {
    /** "Route on Fri 18 Dec, 10:53 PM", in the phone's time zone. */
    fun title(route: Route): String = "Route on " + SimpleDateFormat("EEE d MMM, h:mm a", Locale.getDefault()).format(Date(route.startedAt))

    /** "1.25 km · 42 min · 120 points". */
    fun summary(route: Route, now: Long = System.currentTimeMillis()): String =
        "${RouteMath.formatDistance(route.distanceMeters)} · ${RouteMath.formatDuration(route.durationMs(now))} · " +
            "${route.points.size} ${if (route.points.size == 1) "point" else "points"}"
}
