package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TokensTest {
    @Test
    fun tvTextNeverGoesBelowTheMinimum() {
        for (font in FontPick.entries) for (size in listOf(TextSize.Tiny, TextSize.Small, TextSize.Body, TextSize.Row, TextSize.Head, TextSize.Title)) {
            assertTrue(textSize(size, font.scale, tv = true) >= Tv.MIN_TEXT)
            // En una consola, el tamaño de siempre.
            assertEquals(size * font.scale, textSize(size, font.scale, tv = false), 0f)
        }
    }

    @Test
    fun safeMarginCountsWhatIsAlreadyThere() {
        assertEquals(54, safeGap(1080, 0))
        assertEquals(30, safeGap(1080, 24))
        assertEquals(0, safeGap(1080, 80))
    }
}
