package io.github.kashish1809.geoimage.stamp

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.Locale

/** The QR code on the Scan Location stamp: scanning it opens the spot in a maps app or browser. */
object LocationQr {

    /**
     * A Google Maps link to the point. Phones open it in their maps app, and any browser
     * can open it too, so it works for whoever scans the photo.
     */
    fun link(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f", latitude, longitude)

    /** The QR modules for [text], with no quiet zone (the stamp draws its own white border). */
    fun encode(text: String): BitMatrix = QRCodeWriter().encode(
        text,
        BarcodeFormat.QR_CODE,
        0,
        0,
        mapOf(
            EncodeHintType.MARGIN to 0,
            // Medium recovery still reads after JPEG compression and a little blur.
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        ),
    )

    // Cached, because the live preview redraws the stamp often and the point rarely changes.
    private var cached: Pair<String, BitMatrix>? = null

    @Synchronized
    fun forPoint(latitude: Double, longitude: Double): BitMatrix {
        val text = link(latitude, longitude)
        cached?.let { (t, m) -> if (t == text) return m }
        return encode(text).also { cached = text to it }
    }
}
