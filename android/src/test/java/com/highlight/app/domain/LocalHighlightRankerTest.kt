package com.highlight.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalHighlightRankerTest {
    @Test fun returnsRankedMomentsInsideDurationBounds() {
        val segments = (0 until 8).map { index ->
            TimedText(index * 6_000L, (index + 1) * 6_000L, "I never expected this funny story to happen, and here's why it changed everything.")
        }
        val moments = LocalHighlightRanker.rank("project", segments, minimumMs = 20_000, maximumMs = 50_000)
        assertTrue(moments.isNotEmpty())
        assertTrue(moments.all { it.endMs - it.startMs in 20_000..50_000 })
        assertTrue(moments.all { it.score in 1..100 })
        assertTrue(moments.any { it.category == "Funny" || it.category == "Surprising" })
    }

    @Test fun emptyTranscriptProducesNoSuggestions() {
        assertEquals(emptyList<RankedMoment>(), LocalHighlightRanker.rank("project", emptyList()))
    }
}

