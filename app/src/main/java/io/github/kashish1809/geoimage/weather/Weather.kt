package io.github.kashish1809.geoimage.weather

import io.github.kashish1809.geoimage.data.TemperatureUnit
import org.json.JSONObject
import java.util.Locale
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The weather where a photo is taken, in metric units as Open-Meteo sends it. */
data class WeatherNow(
    val temperatureC: Double,
    /** WMO weather code, see [WeatherFormat.describe]. */
    val code: Int,
    val windKmh: Double?,
    val humidity: Int?,
    val latitude: Double,
    val longitude: Double,
    val fetchedAt: Long,
)

object WeatherFormat {

    /** "28°C Partly cloudy  •  Wind 12 km/h  •  Humidity 60%". */
    fun line(w: WeatherNow, unit: TemperatureUnit): String {
        val temperature = when (unit) {
            TemperatureUnit.CELSIUS -> "${w.temperatureC.roundToInt()}°C"
            TemperatureUnit.FAHRENHEIT -> "${(w.temperatureC * 9 / 5 + 32).roundToInt()}°F"
        }
        val wind = w.windKmh?.let {
            when (unit) {
                TemperatureUnit.CELSIUS -> "Wind ${it.roundToInt()} km/h"
                TemperatureUnit.FAHRENHEIT -> "Wind ${(it / 1.609344).roundToInt()} mph"
            }
        }
        return listOfNotNull(
            "$temperature ${describe(w.code)}",
            wind,
            w.humidity?.let { "Humidity $it%" },
        ).joinToString("  •  ")
    }

    /** Words for a WMO weather code. */
    fun describe(code: Int): String = when (code) {
        0 -> "Clear sky"
        1 -> "Mainly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61 -> "Light rain"
        63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71 -> "Light snow"
        73 -> "Snow"
        75 -> "Heavy snow"
        77 -> "Snow grains"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm with hail"
        else -> "Weather unknown"
    }
}

object WeatherPolicy {
    /** Weather is looked up again after this long. */
    const val REFRESH_MS = 15 * 60 * 1000L
    /** Or after the phone has moved this far. */
    const val REFRESH_KM = 2.0
    /** Older or further weather than this is left off the stamp rather than shown wrong. */
    const val USABLE_MS = 2 * 60 * 60 * 1000L
    const val USABLE_KM = 10.0

    fun needsRefresh(w: WeatherNow?, lat: Double, lng: Double, now: Long): Boolean =
        w == null || now - w.fetchedAt > REFRESH_MS || distanceKm(w.latitude, w.longitude, lat, lng) > REFRESH_KM

    fun usable(w: WeatherNow, lat: Double, lng: Double, now: Long): Boolean =
        now - w.fetchedAt <= USABLE_MS && distanceKm(w.latitude, w.longitude, lat, lng) <= USABLE_KM

    /** Great-circle distance in kilometres. */
    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = (lat2 - lat1) * PI / 180
        val dLng = (lng2 - lng1) * PI / 180
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1 * PI / 180) * cos(lat2 * PI / 180) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}

/** Reads Open-Meteo's answer. Kept apart from the download so it can be tested. */
object OpenMeteo {
    const val CREDIT = "Weather data by Open-Meteo.com"

    fun url(lat: Double, lng: Double): String = String.format(
        Locale.US,
        "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
            "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m&wind_speed_unit=kmh",
        lat,
        lng,
    )

    fun parse(json: String, lat: Double, lng: Double, now: Long): WeatherNow? = runCatching {
        val current = JSONObject(json).getJSONObject("current")
        WeatherNow(
            temperatureC = current.getDouble("temperature_2m"),
            code = current.optInt("weather_code", -1),
            windKmh = current.optDouble("wind_speed_10m").takeIf { !it.isNaN() },
            humidity = current.optDouble("relative_humidity_2m").takeIf { !it.isNaN() }?.roundToInt(),
            latitude = lat,
            longitude = lng,
            fetchedAt = now,
        )
    }.getOrNull()
}
