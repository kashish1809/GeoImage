package io.github.kashish1809.geoimage.media

/** The place, address and note kept inside a photo, and whether a person gave the place. */
data class PlaceText(val title: String, val address: String, val note: String, val byHand: Boolean = false)

/**
 * Writes [PlaceText] as a small XMP block. The ordinary photo fields only hold English letters, so
 * a place name in Hindi or a note with an emoji would come back as question marks. Here every
 * other letter is written as its number, which survives.
 */
object PlaceTextXmp {
    private const val NS = "https://github.com/kashish1809/GeoImage/ns/1.0/"

    fun encode(t: PlaceText): String =
        "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">" +
            "<rdf:Description rdf:about=\"\" xmlns:geoimage=\"$NS\" geoimage:title=\"${escape(t.title)}\" " +
            "geoimage:address=\"${escape(t.address)}\" geoimage:note=\"${escape(t.note)}\"" +
            (if (t.byHand) " geoimage:byHand=\"1\"" else "") + "/></rdf:RDF></x:xmpmeta>"

    /** Null when the block isn't one GeoImage wrote. */
    fun decode(xmp: String?): PlaceText? {
        if (xmp == null || NS !in xmp) return null
        fun value(name: String) = Regex("geoimage:$name=\"([^\"]*)\"").find(xmp)?.let { unescape(it.groupValues[1]) }
        return PlaceText(value("title") ?: return null, value("address").orEmpty(), value("note").orEmpty(), value("byHand") == "1")
    }

    private fun escape(text: String): String = buildString {
        var i = 0
        while (i < text.length) {
            val code = text.codePointAt(i)
            i += Character.charCount(code)
            val plain = code in 0x20..0x7E && code.toChar() !in "&<>\"'"
            when {
                plain -> append(code.toChar())
                // XML has no way to write other control characters or half of a character pair.
                code < 0x20 && code != 0x09 && code != 0x0A && code != 0x0D -> Unit
                code in 0xD800..0xDFFF -> Unit
                else -> append("&#").append(code).append(';')
            }
        }
    }

    private fun unescape(text: String): String = Regex("&#(\\d{1,7});").replace(text) { m ->
        val code = m.groupValues[1].toInt()
        if (Character.isValidCodePoint(code)) String(Character.toChars(code)) else ""
    }
}
