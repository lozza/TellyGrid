package io.github.lozza.tellygrid

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import io.github.lozza.tellygrid.data.HelpLinks
import io.github.lozza.tellygrid.data.QrCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpLinksTest {
    @Test
    fun `a problem report has the TV's details and reads back from its code`() {
        val link = HelpLinks.report("Philips 2021/22 Philips UHD Android TV", "11", "0.8.8-alpha.8.8", "The Home button stopped working")
        assertTrue(link.contains("title=The%20Home%20button%20stopped%20working&body="))
        assertTrue(link.contains("TV%3A%20Philips%202021%2F22"))
        val code = QrCode(link)
        val scale = 4
        val side = (code.size + 8) * scale
        val pixels = IntArray(side * side) { at ->
            val x = at % side / scale - 4
            val y = at / side / scale - 4
            if (x in 0 until code.size && y in 0 until code.size && code.isDark(x, y)) 0 else 0xFFFFFF
        }
        assertEquals(link, QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(side, side, pixels)))).text)
    }
}
