package com.edxelite.aivoicemotionstudio.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleGeneratorTest {
    @Test
    fun fallbackCuesCoverDurationInOrder() {
        val cues = SubtitleGenerator.generate("One two. Three four five.", 4_000)

        assertEquals(2, cues.size)
        assertEquals(0L, cues.first().startMs)
        assertEquals(4_000L, cues.last().endMs)
        assertTrue(cues.zipWithNext().all { (a, b) -> a.endMs <= b.startMs })
    }

    @Test
    fun rangeBasedCuesUseSpeechFrameOffsets() {
        val cues = SubtitleGenerator.generateFromRanges(
            text = "Hello. World.",
            durationMs = 2_000,
            sampleRateInHz = 1_000,
            ranges = listOf(
                SpeechRange(start = 0, end = 5, frame = 100),
                SpeechRange(start = 7, end = 12, frame = 800)
            )
        )

        assertEquals(2, cues.size)
        assertEquals(100L, cues[0].startMs)
        assertEquals(800L, cues[1].startMs)
        assertEquals(2_000L, cues.last().endMs)
    }

    @Test
    fun bestEffortFallsBackWhenSpeechRangesAreInvalid() {
        val cues = SubtitleGenerator.generateBestEffort(
            text = "Hello. World.",
            durationMs = 2_000,
            sampleRateInHz = 1_000,
            ranges = listOf(SpeechRange(start = 0, end = 5, frame = -1))
        )

        assertEquals(2, cues.size)
        assertEquals(0L, cues.first().startMs)
        assertEquals(2_000L, cues.last().endMs)
    }

    @Test
    fun bestEffortReturnsNoCuesInsteadOfThrowingWhenDurationIsTooShort() {
        val cues = SubtitleGenerator.generateBestEffort(
            text = "One. Two.",
            durationMs = 1,
            sampleRateInHz = 0,
            ranges = emptyList()
        )

        assertTrue(cues.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroDuration() {
        SubtitleGenerator.generate("Hello", 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAudioTooShortToGiveEveryCuePositiveDuration() {
        SubtitleGenerator.generate("One. Two.", 1)
    }
}
