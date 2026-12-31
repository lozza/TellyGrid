package io.github.lozza.tellygrid.data

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.net.URLEncoder

/** Where the codes on the Get help page go. Nothing is sent from the TV: they open on whichever phone scans them. */
object HelpLinks {
    const val REDDIT = "https://www.reddit.com/r/TellyGrid/"
    const val PRIVACY = "https://github.com/lozza/TellyGrid/blob/main/PRIVACY.md"

    /** A new report on GitHub with the TV's details already typed in, for whoever scans it to finish and post. */
    fun report(tv: String, android: String, version: String, problem: String? = null): String {
        fun encoded(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
        val body = "What happened?\n\n\n\nTV: $tv\nAndroid: $android\nTellyGrid: $version"
        return "https://github.com/lozza/TellyGrid/issues/new?" + (problem?.let { "title=${encoded(it)}&" } ?: "") + "body=${encoded(body)}"
    }
}

/** A QR code as rows of dark and light squares, with no border. */
internal class QrCode(text: String) {
    private val squares = QRCodeWriter().encode(
        text, BarcodeFormat.QR_CODE, 0, 0,
        mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L, EncodeHintType.CHARACTER_SET to "UTF-8"),
    )
    val size: Int = squares.width
    fun isDark(x: Int, y: Int): Boolean = squares[x, y]
}
