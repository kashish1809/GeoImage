package io.github.kashish1809.geoimage.location

import java.util.Locale
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** A position on the UTM grid: zone, latitude band, and metres east and north. */
data class Utm(val zone: Int, val band: Char, val easting: Double, val northing: Double)

/**
 * UTM and MGRS grid references from latitude and longitude on the WGS84 ellipsoid, as used by
 * surveyors, mapping and the military. Accurate to well under a metre. UTM covers 80°S to 84°N;
 * nearer the poles there is no UTM zone, and these return null.
 */
object GridCoordinates {
    private const val A = 6378137.0
    private const val F = 1 / 298.257223563
    private const val K0 = 0.9996
    private const val BANDS = "CDEFGHJKLMNPQRSTUVWXX"
    private const val ROWS = "ABCDEFGHJKLMNPQRSTUV"
    private val COLUMNS = listOf("ABCDEFGH", "JKLMNPQR", "STUVWXYZ")

    fun utm(latitude: Double, longitude: Double): Utm? {
        if (latitude !in -80.0..84.0 || longitude !in -180.0..180.0) return null
        var zone = (floor((longitude + 180) / 6).toInt() + 1).coerceAtMost(60)
        // Norway and Svalbard have zones of their own shape.
        if (latitude >= 56 && latitude < 64 && longitude >= 3 && longitude < 12) zone = 32
        if (latitude >= 72) {
            zone = when {
                longitude >= 0 && longitude < 9 -> 31
                longitude >= 9 && longitude < 21 -> 33
                longitude >= 21 && longitude < 33 -> 35
                longitude >= 33 && longitude < 42 -> 37
                else -> zone
            }
        }
        val band = BANDS[floor((latitude + 80) / 8).toInt().coerceIn(0, 20)]

        val e2 = F * (2 - F)
        val ep2 = e2 / (1 - e2)
        val e4 = e2 * e2
        val e6 = e4 * e2
        val phi = Math.toRadians(latitude)
        val lambda0 = Math.toRadians((zone - 1) * 6.0 - 180 + 3)
        val n = A / sqrt(1 - e2 * sin(phi) * sin(phi))
        val t = tan(phi) * tan(phi)
        val c = ep2 * cos(phi) * cos(phi)
        val a = cos(phi) * (Math.toRadians(longitude) - lambda0)
        val m = A * (
            (1 - e2 / 4 - 3 * e4 / 64 - 5 * e6 / 256) * phi -
                (3 * e2 / 8 + 3 * e4 / 32 + 45 * e6 / 1024) * sin(2 * phi) +
                (15 * e4 / 256 + 45 * e6 / 1024) * sin(4 * phi) -
                (35 * e6 / 3072) * sin(6 * phi)
            )
        val a2 = a * a
        val easting = K0 * n * (a + (1 - t + c) * a2 * a / 6 + (5 - 18 * t + t * t + 72 * c - 58 * ep2) * a2 * a2 * a / 120) + 500_000
        var northing = K0 * (m + n * tan(phi) * (a2 / 2 + (5 - t + 9 * c + 4 * c * c) * a2 * a2 / 24 + (61 - 58 * t + t * t + 600 * c - 330 * ep2) * a2 * a2 * a2 / 720))
        if (latitude < 0) northing += 10_000_000
        return Utm(zone, band, easting, northing)
    }

    /** e.g. "UTM 43P 472617 E 1477480 N", to the metre. */
    fun utmText(latitude: Double, longitude: Double): String? = utm(latitude, longitude)?.let {
        String.format(Locale.US, "UTM %d%c %d E %d N", it.zone, it.band, it.easting.toLong(), it.northing.toLong())
    }

    /** e.g. "43P DQ 72616 77479", a 1 metre square. */
    fun mgrs(latitude: Double, longitude: Double): String? {
        val u = utm(latitude, longitude) ?: return null
        val set = (u.zone % 6).let { if (it == 0) 6 else it }
        val column = COLUMNS[(set - 1) % 3][(floor(u.easting / 100_000).toInt() - 1).coerceIn(0, 7)]
        val row = ROWS[(floor(u.northing / 100_000).toInt() + if (set % 2 == 0) 5 else 0).mod(20)]
        return String.format(
            Locale.US, "%02d%c %c%c %05d %05d",
            u.zone, u.band, column, row, (u.easting % 100_000).toLong(), (u.northing % 100_000).toLong(),
        )
    }
}
