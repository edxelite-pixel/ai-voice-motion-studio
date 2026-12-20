package com.edxelite.aivoicemotionstudio.subtitles

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleFormatterTest {
    @Test
    fun formatsSrtWithCommaMillisecondsAndSequenceNumbers() {
        val cues = listOf(
            SubtitleCue(0, 1_250, "नमस्ते"),
            SubtitleCue(1_250, 3_600_005, "Hello")
        )

        assertEquals(
            "1\n00:00:00,000 --> 00:00:01,250\nनमस्ते\n\n" +
                "2\n01:00:00,005 --> 01:00:00,005\nHello\n\n",
            SubtitleFormatter.format(cues, SubtitleFormat.SRT)
        )
    }

    @Test
    fun formatsVttHeaderAndDotMilliseconds() {
        val cues = listOf(SubtitleCue(250, 2_500, "Hello world"))

        assertEquals(
            "WEBVTT\n\n00:00:00.250 --> 00:00:02.500\nHello world\n\n",
            SubtitleFormatter.format(cues, SubtitleFormat.VTT)
        )
    }

    @Test
    fun emptyCueListProducesValidFormatHeader() {
        assertEquals("", SubtitleFormatter.format(emptyList(), SubtitleFormat.SRT))
        assertEquals("WEBVTT\n\n", SubtitleFormatter.format(emptyList(), SubtitleFormat.VTT))
    }
}
