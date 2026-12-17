package io.github.kashish1809.geoimage.weather

import io.github.kashish1809.geoimage.data.TemperatureUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherTest {
    private val sample = """
        {"latitude":12.92,"longitude":74.83,"current_units":{"temperature_2m":"°C"},
         "current":{"time":"2026-12-17T15:00","interval":900,"temperature_2m":28.4,
          "relative_humidity_2m":61,"weather_code":2,"wind_speed_10m":12.6}}
    """.trimIndent()

    private val weather = WeatherNow(28.4, 2, 12.6, 61, 12.92, 74.83, fetchedAt = 0L)

    @Test
    fun readsOpenMeteosAnswer() {
        assertEquals(weather, OpenMeteo.parse(sample, 12.92, 74.83, now = 0L))
    }

    @Test
    fun aBrokenAnswerGivesNoWeather() {
        assertNull(OpenMeteo.parse("""{"error":true,"reason":"bad"}""", 0.0, 0.0, 0L))
        assertNull(OpenMeteo.parse("not json", 0.0, 0.0, 0L))
    }

    @Test
    fun missingWindAndHumidityAreLeftOut() {
        val json = """{"current":{"temperature_2m":-3.2,"weather_code":71}}"""
        assertEquals("-3°C Light snow", WeatherFormat.line(OpenMeteo.parse(json, 0.0, 0.0, 0L)!!, TemperatureUnit.CELSIUS))
    }

    @Test
    fun writesTheLineInEitherUnit() {
        assertEquals("28°C Partly cloudy  •  Wind 13 km/h  •  Humidity 61%", WeatherFormat.line(weather, TemperatureUnit.CELSIUS))
        assertEquals("83°F Partly cloudy  •  Wind 8 mph  •  Humidity 61%", WeatherFormat.line(weather, TemperatureUnit.FAHRENHEIT))
    }

    @Test
    fun namesTheSky() {
        assertEquals("Clear sky", WeatherFormat.describe(0))
        assertEquals("Thunderstorm with hail", WeatherFormat.describe(99))
        assertEquals("Weather unknown", WeatherFormat.describe(-1))
    }

    @Test
    fun asksAgainWhenOldOrFarAway() {
        assertTrue(WeatherPolicy.needsRefresh(null, 12.92, 74.83, 0L))
        assertFalse(WeatherPolicy.needsRefresh(weather, 12.92, 74.83, 60_000L))
        assertTrue(WeatherPolicy.needsRefresh(weather, 12.92, 74.83, WeatherPolicy.REFRESH_MS + 1))
        // About 5.5 km north.
        assertTrue(WeatherPolicy.needsRefresh(weather, 12.97, 74.83, 60_000L))
    }

    @Test
    fun weatherFromFarAwayIsNotDrawn() {
        assertTrue(WeatherPolicy.usable(weather, 12.97, 74.83, 60_000L))
        assertFalse(WeatherPolicy.usable(weather, 13.10, 74.83, 60_000L))
        assertFalse(WeatherPolicy.usable(weather, 12.92, 74.83, WeatherPolicy.USABLE_MS + 1))
    }

    @Test
    fun measuresDistance() {
        // Mumbai to Pune is about 120 km in a straight line.
        val km = WeatherPolicy.distanceKm(19.0760, 72.8777, 18.5204, 73.8567)
        assertTrue("was $km", km in 115.0..125.0)
    }
}
