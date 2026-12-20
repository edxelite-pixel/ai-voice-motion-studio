package com.edxelite.aivoicemotionstudio

/**
 * Splits imported batch text into the exact units that will receive individual voices.
 * Blank lines separate paragraphs; line mode keeps each non-empty physical line.
 */
object BatchTextSplitter {
    fun paragraphs(source: String): List<String> {
        val normalized = normalizeNewlines(source)
        return normalized
            .split(Regex("\\n[\\t ]*\\n+"))
            .map(String::trim)
            .filter(String::isNotEmpty)
    }

    fun lines(source: String): List<String> =
        normalizeNewlines(source)
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .toList()

    private fun normalizeNewlines(source: String): String =
        source.replace("\r\n", "\n").replace('\r', '\n')
}
