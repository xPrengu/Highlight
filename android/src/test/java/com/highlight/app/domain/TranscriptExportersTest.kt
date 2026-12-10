package com.highlight.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptExportersTest {
    private val rows = listOf(
        TimedText(12_500, 15_200, "This is the first sentence."),
        TimedText(15_200, 18_000, "This is the second sentence.")
    )

    @Test fun srtUsesValidMillisecondsAndClipRelativeTimes() {
        val srt = TranscriptExporters.srt(rows, startMs = 12_500, endMs = 18_000, clipRelative = true)
        assertTrue(srt.startsWith("1\n00:00:00,000 --> 00:00:02,700"))
        assertTrue(srt.contains("2\n00:00:02,700 --> 00:00:05,500"))
    }

    @Test fun csvEscapesQuotesAndJsonEscapesNewlines() {
        val item = ExportHighlight("A \"story\"", 1_000, 2_000, "Funny", 71, "line\none", true, false, false, false, "quote \"me\"")
        assertTrue(TranscriptExporters.highlightsCsv(listOf(item)).contains("\"A \"\"story\"\"\""))
        assertTrue(TranscriptExporters.highlightsJson(listOf(item)).contains("line\\none"))
    }

    @Test fun plainTextKeepsOriginalTimestamps() {
        assertEquals("[00:00:12] This is the first sentence.\n", TranscriptExporters.transcriptTxt(rows, 12_500, 15_200))
    }
}

