package com.edxelite.aivoicemotionstudio

import org.junit.Assert.assertEquals
import org.junit.Test

class BatchTextSplitterTest {
    @Test
    fun paragraphModeSplitsOnlyOnBlankLines() {
        assertEquals(
            listOf("First paragraph\ncontinues here.", "Second paragraph.", "Third paragraph."),
            BatchTextSplitter.paragraphs(
                "  First paragraph\r\ncontinues here.\r\n \r\n\r\nSecond paragraph.\rThird paragraph.  "
            )
        )
    }

    @Test
    fun lineModeKeepsEachNonEmptyPhysicalLine() {
        assertEquals(
            listOf("First line", "Second line", "Third line"),
            BatchTextSplitter.lines("First line\r\n\r\n Second line \rThird line")
        )
    }

    @Test
    fun emptyAndWhitespaceOnlyInputProducesNoSegments() {
        assertEquals(emptyList<String>(), BatchTextSplitter.paragraphs(" \r\n \t\r\n"))
        assertEquals(emptyList<String>(), BatchTextSplitter.lines("\n  \r\n\t"))
    }
}
