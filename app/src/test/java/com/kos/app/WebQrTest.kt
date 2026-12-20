package com.kos.app

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebQrTest {
    private val link = panelLink("192.168.1.50", 8080, "123456")

    /** Pinta la matriz como lo haría la pantalla (margen de 4 módulos, [cell] píxeles por módulo) y la lee con el decodificador. */
    private fun decode(matrix: Array<BooleanArray>, cell: Int = 4): String {
        val total = matrix.size + 2 * QR_QUIET
        val side = total * cell
        val pixels = IntArray(side * side) { 0xFFFFFFFF.toInt() }
        for (y in matrix.indices) for (x in matrix.indices) if (matrix[y][x]) {
            for (dy in 0 until cell) for (dx in 0 until cell) pixels[((y + QR_QUIET) * cell + dy) * side + (x + QR_QUIET) * cell + dx] = 0xFF000000.toInt()
        }
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(side, side, pixels)))).text
    }

    /** Patrón de localización de 7 × 7 con su esquina superior izquierda en ([x0], [y0]): anillo negro, anillo blanco y centro negro de 3 × 3. */
    private fun finderAt(m: Array<BooleanArray>, x0: Int, y0: Int): Boolean {
        for (dy in 0 until 7) for (dx in 0 until 7) {
            val edge = dx == 0 || dx == 6 || dy == 0 || dy == 6
            val core = dx in 2..4 && dy in 2..4
            if (m[y0 + dy][x0 + dx] != (edge || core)) return false
        }
        return true
    }

    @Test
    fun linkPutsThePinInTheFragmentNotInTheQuery() {
        assertEquals("http://192.168.1.50:8080/#pin=123456", link)
        assertFalse(link.contains("?"))
        assertFalse(link.substringBefore("#").contains("123456"))
        assertEquals("pin=123456", link.substringAfter("#"))
        assertEquals("http://10.0.0.7:8888/#pin=000042", panelLink("10.0.0.7", 8888, "000042"))
    }

    @Test
    fun matrixIsSquareWithAValidVersionSize() {
        val m = qrMatrix(link)
        assertTrue(m.size >= 21)
        assertEquals(0, (m.size - 17) % 4)
        m.forEach { assertEquals(m.size, it.size) }
        // Cabe en la versión 3 (29 módulos): con el margen son 37, y cada módulo sale grande en pantalla.
        assertTrue(m.size <= 33)
    }

    @Test
    fun finderPatternsInThreeCornersAndNotInTheFourth() {
        val m = qrMatrix(link)
        val n = m.size
        assertTrue(finderAt(m, 0, 0))
        assertTrue(finderAt(m, n - 7, 0))
        assertTrue(finderAt(m, 0, n - 7))
        assertFalse(finderAt(m, n - 7, n - 7))
        // El separador blanco rodea cada patrón.
        for (i in 0..7) {
            assertFalse(m[7][i])
            assertFalse(m[i][7])
        }
    }

    @Test
    fun roundTripReturnsTheSameLink() {
        assertEquals(link, decode(qrMatrix(link)))
        val long = panelLink("192.168.100.100", 8080, "987654")
        assertEquals(long, decode(qrMatrix(long)))
        // También con módulos más pequeños, como en una pantalla pequeña.
        assertEquals(link, decode(qrMatrix(link), cell = 3))
    }

    @Test
    fun matrixChangesWhenTheAddressOrThePinChange() {
        val base = qrMatrix(link)
        assertFalse(base.contentDeepEquals(qrMatrix(panelLink("192.168.1.50", 8080, "654321"))))
        assertFalse(base.contentDeepEquals(qrMatrix(panelLink("192.168.1.51", 8080, "123456"))))
        assertTrue(base.contentDeepEquals(qrMatrix(link)))
    }

    @Test
    fun layoutPutsTheQrBesideOnWideScreensAndBelowOnSquareOnes() {
        // 1080p apaisada: 960 × 540 dp de diseño.
        val tv = panelLayout(960f, 540f)
        assertTrue(tv.beside)
        assertTrue(tv.qr >= 240f)
        // Consola 4:3: 720 × 540.
        assertTrue(panelLayout(720f, 540f).beside)
        // Pantalla cuadrada o vertical: debajo.
        val square = panelLayout(620f, 620f)
        assertFalse(square.beside)
        assertTrue(square.qr >= 200f)
        assertFalse(panelLayout(620f, 1100f).beside)
    }

    @Test
    fun layoutAlwaysLeavesRoomForTheAddressAndFitsTheScreen() {
        for ((w, h) in listOf(620f to 540f, 640f to 540f, 720f to 540f, 864f to 540f, 960f to 540f, 1280f to 540f, 620f to 620f, 620f to 900f)) {
            val l = panelLayout(w, h)
            assertTrue("QR demasiado pequeño en $w×$h", l.qr >= 120f)
            assertTrue("tarjeta fuera de pantalla en $w×$h", l.card <= w)
            // El texto conserva ancho de sobra: una dirección de 27 letras se lee a unos 20 sp.
            assertTrue("texto estrecho en $w×$h", l.text >= 330f)
        }
    }
}
