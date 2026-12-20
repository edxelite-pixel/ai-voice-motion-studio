package com.edxelite.aivoicemotionstudio.tts

import org.junit.Assert.assertEquals
import org.junit.Test

class TextMetricsTest {
    @Test
    fun countsWordsAcrossWhitespace() {
        assertEquals(0, TextMetrics.wordCount("   "))
        assertEquals(4, TextMetrics.wordCount("Namaste\n duniya\tfrom  AI"))
    }

    @Test
    fun countsUnicodeCodePointsRatherThanUtf16Units() {
        assertEquals(3, TextMetrics.characterCount("A😀B"))
    }

    @Test
    fun estimatesDurationUsingWordCountAndSpeed() {
        assertEquals(60, TextMetrics.estimateSeconds(150, 1.0f))
        assertEquals(30, TextMetrics.estimateSeconds(150, 2.0f))
        assertEquals(0, TextMetrics.estimateSeconds(0, 1.0f))
        assertEquals(0, TextMetrics.estimateSeconds(150, 0.0f))
    }

    @Test
    fun formatsDurationLabel() {
        assertEquals("~45s", TextMetrics.estimateLabel(112, 1.0f))
        assertEquals("~1m", TextMetrics.estimateLabel(150, 1.0f))
        assertEquals("~2m 30s", TextMetrics.estimateLabel(375, 1.0f))
    }
}
