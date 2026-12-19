package com.edxelite.aivoicemotionstudio.subtitles

object SubtitleGenerator {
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
}
