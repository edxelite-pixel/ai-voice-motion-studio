package com.edxelite.aivoicemotionstudio.subtitles

data class SpeechRange(
    val start: Int,
    val end: Int,
    val frame: Int
)

object SubtitleGenerator {
    /**
     * Prefers provider-supplied speech ranges, then falls back to estimated timing.
     * Returns no cues rather than throwing when neither strategy can create valid ranges.
     */
    fun generateBestEffort(
        text: String,
        durationMs: Long,
        sampleRateInHz: Int,
        ranges: List<SpeechRange>
    ): List<SubtitleCue> {
        if (ranges.isNotEmpty() && sampleRateInHz > 0) {
            runCatching {
                generateFromRanges(text, durationMs, sampleRateInHz, ranges)
            }.getOrNull()?.let { return it }
        }
        return runCatching { generate(text, durationMs) }.getOrDefault(emptyList())
    }

    private const val MAX_WORDS_PER_CUE = 10

    fun generate(text: String, durationMs: Long): List<SubtitleCue> {
        require(durationMs > 0) { "Audio duration must be greater than zero." }
        val normalized = text.trim().replace(Regex("\\s+"), " ")
        require(normalized.isNotBlank()) { "Subtitle text is empty." }

        val sentences = normalized.split(Regex("(?<=[.!?।])\\s+"))
            .filter { it.isNotBlank() }
        val chunks = sentences.flatMap { sentence ->
            val words = sentence.split(Regex("\\s+"))
            words.chunked(MAX_WORDS_PER_CUE).map { it.joinToString(" ") }
        }.filter { it.isNotBlank() }
        require(durationMs >= chunks.size.toLong()) {
            "Audio duration is too short to assign a positive time range to every subtitle cue."
        }

        val weights = chunks.map { chunk ->
            chunk.split(Regex("\\s+")).size.coerceAtLeast(1)
        }
        val totalWeight = weights.sum().coerceAtLeast(1)
        var consumedWeight = 0
        var previousEnd = 0L

        return chunks.mapIndexed { index, chunk ->
            val start = previousEnd
            consumedWeight += weights[index]
            val end = if (index == chunks.lastIndex) {
                durationMs
            } else {
                (durationMs * consumedWeight / totalWeight).coerceAtLeast(start + 1)
                    .coerceAtMost(durationMs)
            }
            previousEnd = end
            SubtitleCue(start, end, chunk)
        }
    }

    /**
     * Uses Android TTS word/range callbacks when the installed engine supplies them.
     * Character offsets are mapped to spoken audio frames; the audio sample rate
     * converts those frames to milliseconds. Falls back at the call site if the
     * engine does not provide usable range data.
     */
    fun generateFromRanges(
        text: String,
        durationMs: Long,
        sampleRateInHz: Int,
        ranges: List<SpeechRange>
    ): List<SubtitleCue> {
        require(durationMs > 0) { "Audio duration must be greater than zero." }
        require(sampleRateInHz > 0) { "Audio sample rate must be greater than zero." }
        val source = text.trim()
        require(source.isNotBlank()) { "Subtitle text is empty." }
        require(ranges.isNotEmpty()) { "Speech timing data is empty." }

        val words = Regex("\\S+").findAll(source).toList()
        require(words.isNotEmpty()) { "Subtitle text is empty." }

        val chunks = mutableListOf<List<MatchResult>>()
        var current = mutableListOf<MatchResult>()
        for (word in words) {
            current.add(word)
            val endsSentence = word.value.lastOrNull()?.let { it in listOf('.', '!', '?', '।') } == true
            if (current.size >= MAX_WORDS_PER_CUE || endsSentence) {
                chunks.add(current)
                current = mutableListOf()
            }
        }
        if (current.isNotEmpty()) chunks.add(current)

        val orderedRanges = ranges.filter { it.start >= 0 && it.end > it.start && it.frame >= 0 }
            .sortedBy { it.frame }
        require(orderedRanges.isNotEmpty()) { "No usable speech timing ranges." }

        val startTimes = chunks.map { chunk ->
            val firstChar = chunk.first().range.first
            val matchingRange = orderedRanges
                .filter { it.start <= firstChar && it.end > firstChar }
                .minByOrNull { it.end - it.start }
                ?: orderedRanges.firstOrNull { it.start >= firstChar }
            requireNotNull(matchingRange) { "Speech timing is incomplete." }
            (matchingRange.frame.toLong() * 1000L / sampleRateInHz)
                .coerceIn(0L, durationMs)
        }

        require(startTimes.first() < durationMs) { "Speech timing exceeds audio duration." }
        require(startTimes.zipWithNext().all { (a, b) -> b > a }) {
            "Speech timing ranges are not strictly increasing."
        }

        return chunks.mapIndexed { index, chunk ->
            val start = startTimes[index]
            val end = if (index == chunks.lastIndex) durationMs else startTimes[index + 1]
            SubtitleCue(start, end, chunk.joinToString(" ") { it.value })
        }
    }
}
