package io.github.kashish1809.geoimage.map

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Google's free monthly allowance and price for the two kinds of request GeoImage makes, from
 * Google Maps Platform's price lists (checked December 2026). India has its own, larger allowance.
 */
enum class GoogleFreeTier(
    val label: String,
    val freePerMonth: Int,
    /** US dollars per 1,000 map pictures after the free allowance. */
    val mapsPer1000: Double,
    /** US dollars per 1,000 address lookups after the free allowance. */
    val addressesPer1000: Double,
) {
    INDIA("India", 70_000, 0.60, 1.50),
    OTHER("Other countries", 10_000, 2.00, 5.00);

    /** What a month with these counts would cost beyond the free allowance, in US dollars. */
    fun costOf(counts: GoogleCounts): Double =
        overFree(counts.maps) / 1000.0 * mapsPer1000 + overFree(counts.addresses) / 1000.0 * addressesPer1000

    private fun overFree(count: Int) = (count - freePerMonth).coerceAtLeast(0)
}

/** How many requests this phone has sent to Google with the user's key in the current month. */
data class GoogleCounts(
    /** The month counted, as "2026-12". */
    val month: String,
    /** Map pictures from the Maps Static API. */
    val maps: Int = 0,
    /** Address lookups from the Geocoding API. */
    val addresses: Int = 0,
)

/**
 * Counts what GeoImage asks Google for, so the user can see how close they are to the free
 * monthly allowance. Google bills each calendar month by Pacific time, so the count starts again
 * on the 1st there. It only knows about this phone, not other apps or phones using the same key.
 */
class GoogleUsage private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("geoimage_google_usage", Context.MODE_PRIVATE)
    private val _counts = MutableStateFlow(read())
    val counts: StateFlow<GoogleCounts> = _counts.asStateFlow()

    fun countMap() = bump("maps")

    fun countAddress() = bump("addresses")

    /** Starts the count again for a new month, if one has begun since the last request. */
    fun refresh() {
        _counts.value = read()
    }

    @Synchronized
    private fun bump(key: String) {
        val month = monthKey(System.currentTimeMillis())
        val sameMonth = prefs.getString("month", null) == month
        val maps = if (sameMonth) prefs.getInt("maps", 0) else 0
        val addresses = if (sameMonth) prefs.getInt("addresses", 0) else 0
        val next = if (key == "maps") GoogleCounts(month, maps + 1, addresses) else GoogleCounts(month, maps, addresses + 1)
        prefs.edit().putString("month", month).putInt("maps", next.maps).putInt("addresses", next.addresses).apply()
        _counts.value = next
    }

    private fun read(): GoogleCounts {
        val month = monthKey(System.currentTimeMillis())
        if (prefs.getString("month", null) != month) return GoogleCounts(month)
        return GoogleCounts(month, prefs.getInt("maps", 0), prefs.getInt("addresses", 0))
    }

    companion object {
        @Volatile private var instance: GoogleUsage? = null

        fun get(context: Context): GoogleUsage =
            instance ?: synchronized(this) { instance ?: GoogleUsage(context).also { instance = it } }

        /** The billing month for [time], in Google's Pacific time. */
        fun monthKey(time: Long): String {
            val c = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles"))
            c.timeInMillis = time
            return String.format(Locale.US, "%04d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
        }
    }
}
