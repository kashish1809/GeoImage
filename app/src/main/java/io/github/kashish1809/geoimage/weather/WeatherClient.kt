package io.github.kashish1809.geoimage.weather

import io.github.kashish1809.geoimage.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Gets the current weather from Open-Meteo, which is free and needs no key. */
class WeatherClient {
    suspend fun current(lat: Double, lng: Double): WeatherNow? = withContext(Dispatchers.IO) {
        val connection = runCatching { URL(OpenMeteo.url(lat, lng)).openConnection() as HttpURLConnection }
            .getOrNull() ?: return@withContext null
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("User-Agent", "GeoImage/${BuildConfig.VERSION_NAME} (Android geotag camera)")
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val text = connection.inputStream.use { it.readBytes().decodeToString() }
            OpenMeteo.parse(text, lat, lng, System.currentTimeMillis())
        } catch (e: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }
}
