package io.github.kashish1809.geoimage.media

/** What happened to several photos picked from the gallery for stamping. */
object PickedPhotos {

    /** The message shown after a batch, or null when one photo was stamped and simply opens. */
    fun summary(total: Int, stamped: Int, noLocation: Int, unreadable: Int): String? {
        if (total == 1 && stamped == 1) return null
        val parts = mutableListOf<String>()
        parts += when (stamped) {
            0 -> "No photos were stamped"
            1 -> "Stamped 1 photo"
            else -> "Stamped $stamped photos"
        }
        if (noLocation > 0) {
            parts += if (noLocation == 1) "1 had no location and was skipped" else "$noLocation had no location and were skipped"
        }
        if (unreadable > 0) parts += "$unreadable could not be opened"
        return parts.joinToString(", ") + "."
    }
}
