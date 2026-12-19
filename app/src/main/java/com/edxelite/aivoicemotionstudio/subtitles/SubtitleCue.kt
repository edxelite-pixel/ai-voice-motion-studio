package com.edxelite.aivoicemotionstudio.subtitles

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
) {
    init {
        require(startMs >= 0) { "Subtitle start must not be negative." }
        require(endMs > startMs) { "Subtitle end must be later than start." }
        require(text.isNotBlank()) { "Subtitle text must not be empty." }
    }
}

enum class SubtitleFormat { SRT, VTT }

object SubtitleFormatter {
    fun format(cues: List<SubtitleCue>, format: SubtitleFormat): String = buildString {
        if (format == SubtitleFormat.VTT) append("WEBVTT\n\n")
        cues.forEachIndexed { index, cue ->
            if (format == SubtitleFormat.SRT) append(index + 1).append('\n')
            append(stamp(cue.startMs, format))
            append(" --> ")
            append(stamp(cue.endMs, format))
            append('\n').append(cue.text).append("\n\n")
        }
    }

    private fun stamp(value: Long, format: SubtitleFormat): String {
        val safe = value.coerceAtLeast(0)
        val hours = safe / 3_600_000
        val minutes = (safe / 60_000) % 60
        val seconds = (safe / 1_000) % 60
        val millis = safe % 1_000
        val separator = if (format == SubtitleFormat.SRT) ',' else '.'
        return "${hours.toString().padStart(2, '0')}:" +
            "${minutes.toString().padStart(2, '0')}:" +
            "${seconds.toString().padStart(2, '0')}$separator" +
            millis.toString().padStart(3, '0')
    }
}
