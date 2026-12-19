package com.edxelite.aivoicemotionstudio.tts

import kotlin.math.roundToInt

object TextMetrics {
    private const val WORDS_PER_MINUTE = 150.0

    fun wordCount(text: String): Int =
        text.trim().takeIf(String::isNotEmpty)?.split(Regex("\\s+"))?.size ?: 0

    fun characterCount(text: String): Int =
        text.codePointCount(0, text.length)

    fun estimateSeconds(words: Int, speed: Float): Int {
        if (words <= 0 || speed <= 0f) return 0
        return (words / WORDS_PER_MINUTE / speed.toDouble() * 60.0).roundToInt()
    }

    fun estimateLabel(words: Int, speed: Float): String {
        val seconds = estimateSeconds(words, speed)
        val minutes = seconds / 60
        val remainder = seconds % 60
        return when {
            minutes == 0 -> "~${seconds}s"
            remainder == 0 -> "~${minutes}m"
            else -> "~${minutes}m ${remainder}s"
        }
    }
}
