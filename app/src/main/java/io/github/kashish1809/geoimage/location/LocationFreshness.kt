package io.github.kashish1809.geoimage.location

/**
 * Decides whether a GPS fix is recent enough to say where the phone is now.
 * Times come from the phone's boot clock, so changing the date or time zone has no effect.
 */
object LocationFreshness {
    /** A fix left over from earlier is only used if it is at most this old. */
    const val MAX_CACHED_AGE_MS = 30_000L

    fun ageMs(fixNanos: Long, nowNanos: Long): Long = (nowNanos - fixNanos) / 1_000_000

    fun isRecent(fixNanos: Long, nowNanos: Long): Boolean = ageMs(fixNanos, nowNanos) <= MAX_CACHED_AGE_MS
}
