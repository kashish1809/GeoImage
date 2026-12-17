package io.github.kashish1809.geoimage.location

import kotlin.math.floor

/**
 * Minimal Open Location Code ("plus code") encoder.
 * Implements the public algorithm from https://github.com/google/open-location-code.
 */
object PlusCode {
    private const val ALPHABET = "23456789CFGHJMPQRVWX"
    private const val LAT_PRECISION = 25_000_000L // 8000 * 5^5
    private const val LNG_PRECISION = 8_192_000L // 8000 * 4^5
    private const val MAX_LAT_VALUE = 180L * LAT_PRECISION

    /** Full code, e.g. "7J4PWR8H+3MW" for code length 11. */
    fun encode(latitude: Double, longitude: Double, codeLength: Int = 11): String {
        val length = codeLength.coerceIn(10, 15)
        val lat = latitude.coerceIn(-90.0, 90.0)
        var lng = longitude
        while (lng < -180.0) lng += 360.0
        while (lng >= 180.0) lng -= 360.0

        var latVal = floor((lat + 90.0) * LAT_PRECISION + 1e-6).toLong()
        var lngVal = floor((lng + 180.0) * LNG_PRECISION + 1e-6).toLong()
        if (latVal >= MAX_LAT_VALUE) latVal = MAX_LAT_VALUE - 1

        val reversed = StringBuilder()
        repeat(5) {
            val latDigit = (latVal % 5).toInt()
            val lngDigit = (lngVal % 4).toInt()
            reversed.append(ALPHABET[latDigit * 4 + lngDigit])
            latVal /= 5
            lngVal /= 4
        }
        for (i in 0 until 5) {
            reversed.append(ALPHABET[(lngVal % 20).toInt()])
            reversed.append(ALPHABET[(latVal % 20).toInt()])
            latVal /= 20
            lngVal /= 20
            if (i == 0) reversed.append('+')
        }
        return reversed.reverse().toString().substring(0, length + 1)
    }

    /** Local form without the area prefix, e.g. "WR8H+3MW", as shown next to a street address. */
    fun shortCode(latitude: Double, longitude: Double): String =
        encode(latitude, longitude, 11).substring(4)
}
