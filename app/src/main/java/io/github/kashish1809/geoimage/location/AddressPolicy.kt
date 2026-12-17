package io.github.kashish1809.geoimage.location

/**
 * Decides when the address on the stamp still belongs to where the phone is. The distance is
 * how far the phone has moved since the address was looked up, or null when there is none.
 */
object AddressPolicy {
    /** Look the address up again after moving this far. */
    const val REFRESH_AFTER_M = 30f

    /** Beyond this the address is of somewhere else, so it is removed even if a new one can't be found. */
    const val WRONG_AFTER_M = 200f

    fun isWrong(movedM: Float?): Boolean = movedM != null && movedM > WRONG_AFTER_M

    fun needsLookup(movedM: Float?): Boolean = movedM == null || movedM >= REFRESH_AFTER_M
}
