package io.github.kashish1809.geoimage.media

/**
 * What happened to each photo picked from the gallery for stamping. Only photos that carry their
 * own location are stamped, so the stamp always shows where the photo was really taken.
 */
object PickedPhotos {

    /** The message shown after a batch, or null when one photo was stamped and simply opens. */
    fun summary(total: Int, stamped: Int, noLocation: Int, unreadable: Int, canReadLocation: Boolean): String? {
        if (total == 1 && stamped == 1) return null
        if (total == 1 && noLocation == 1) {
            return if (canReadLocation) {
                "This photo has no location saved in it, so it can't be stamped. Chat apps and some cloud photo apps remove the location when a photo is sent or downloaded."
            } else {
                "GeoImage can't read this photo's location. Allow media location for GeoImage in the phone's settings, then try again."
            }
        }
        if (total == 1) return "This photo could not be opened."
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
        val text = parts.joinToString(", ") + "."
        return if (noLocation > 0 && !canReadLocation) {
            "$text Allow media location for GeoImage in the phone's settings so it can read where they were taken."
        } else {
            text
        }
    }
}
