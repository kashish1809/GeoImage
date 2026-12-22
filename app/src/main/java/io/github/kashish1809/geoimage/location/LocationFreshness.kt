package io.github.kashish1809.geoimage.location

/**
 * Decides whether a GPS fix is recent enough to say where the phone is now.
 * Times come from the phone's boot clock, so changing the date or time zone has no effect.
 */
object LocationFreshness {
    /** A fix left over from earlier is only used if it is at most this old. */
    const val MAX_CACHED_AGE_MS = 30_000L

    /** Fixes normally arrive every two seconds. After this long without one, the last is out of date. */
    const val LOST_AFTER_MS = 60_000L

    /** Android passes on an approximate location only every ten minutes or so. */
    const val LOST_AFTER_APPROXIMATE_MS = 20 * 60_000L

    fun ageMs(fixNanos: Long, nowNanos: Long): Long = (nowNanos - fixNanos) / 1_000_000

    fun isRecent(fixNanos: Long, nowNanos: Long): Boolean = ageMs(fixNanos, nowNanos) <= MAX_CACHED_AGE_MS

    /** [approximate] is true when GeoImage was only given the approximate location. */
    fun isLost(fixNanos: Long, nowNanos: Long, approximate: Boolean = false): Boolean =
        ageMs(fixNanos, nowNanos) > if (approximate) LOST_AFTER_APPROXIMATE_MS else LOST_AFTER_MS
}
