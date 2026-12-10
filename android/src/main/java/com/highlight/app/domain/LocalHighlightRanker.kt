package com.highlight.app.domain

import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

data class TimedText(val startMs: Long, val endMs: Long, val text: String)

data class RankedMoment(
    val id: String,
    val startMs: Long,
    val endMs: Long,
    val title: String,
    val category: String,
    val score: Int,
    val explanation: String,
    val transcript: String
)

/** A transparent transcript-signal ranker. Its score is relevance, never a virality probability. */
object LocalHighlightRanker {
    private val signals = linkedMapOf(
        "Funny" to listOf("funny", "hilarious", "laugh", "joke", "ridiculous", "absurd"),
        "Surprising" to listOf("surprise", "unexpected", "never", "actually", "turns out", "realized"),
        "Controversial" to listOf("controversial", "conflict", "debate", "offend", "disagree", "divisive"),
        "Emotional" to listOf("love", "hate", "afraid", "worried", "beautiful", "proud", "regret", "excited", "angry", "hope"),
        "Inspirational" to listOf("inspire", "overcome", "achieved", "keep going", "never give up", "possible", "success"),
        "Educational" to listOf("learn", "explain", "means", "example", "step", "method", "tip", "because"),
        "Storytelling" to listOf("when i was", "one day", "i remember", "then", "eventually", "the story"),
        "Strong opinion" to listOf("i believe", "my opinion", "wrong", "should", "must", "the truth", "always")
    )
    private val stopWords = setOf("about", "after", "again", "also", "because", "been", "being", "could", "does", "from", "have", "into", "just", "more", "most", "only", "other", "over", "really", "some", "than", "that", "their", "there", "these", "they", "this", "very", "what", "when", "where", "which", "with", "would", "your")
    private val hookPhrases = listOf("here's why", "the thing is", "i never", "i realized", "what if", "you need to", "the reason", "let me explain", "i didn't expect")

    fun rank(
        projectId: String,
        segments: List<TimedText>,
        minimumMs: Long = 20_000,
        preferredMs: Long = 45_000,
        maximumMs: Long = 90_000,
        limit: Int = 12
    ): List<RankedMoment> {
        if (segments.size < 2 || minimumMs <= 0 || maximumMs < minimumMs || limit <= 0) return emptyList()
        val ordered = segments.filter { it.endMs > it.startMs && it.text.isNotBlank() }.sortedBy { it.startMs }
        val candidates = mutableListOf<RankedMoment>()
        for (start in ordered.indices) {
            var end = start
            while (end < ordered.size) {
                val duration = ordered[end].endMs - ordered[start].startMs
                if (duration > maximumMs) break
                if (duration >= minimumMs) {
                    val window = ordered.subList(start, end + 1)
                    val text = window.joinToString(" ") { it.text.trim() }.replace(Regex("\\s+"), " ").trim()
                    val words = Regex("[\\p{L}\\p{N}']+").findAll(text.lowercase()).map { it.value }.toList()
                    if (words.size >= 18) candidates += score(projectId, ordered[start].startMs, ordered[end].endMs, text, words, duration, preferredMs)
                }
                end++
            }
        }
        val selected = mutableListOf<RankedMoment>()
        for (candidate in candidates.sortedByDescending { it.score }) {
            val overlapsTooMuch = selected.any { prior ->
                val overlap = (minOf(prior.endMs, candidate.endMs) - maxOf(prior.startMs, candidate.startMs)).coerceAtLeast(0)
                overlap.toFloat() / (candidate.endMs - candidate.startMs).coerceAtLeast(1) > 0.55f
            }
            if (!overlapsTooMuch) selected += candidate
            if (selected.size >= limit) break
        }
        return selected.sortedBy { it.startMs }
    }

    private fun score(projectId: String, start: Long, end: Long, text: String, words: List<String>, duration: Long, preferredMs: Long): RankedMoment {
        val lower = text.lowercase()
        val distinctRatio = words.filter { it !in stopWords && it.length > 2 }.toSet().size.toFloat() / words.size.coerceAtLeast(1)
        val categorySignal = signals.mapValues { (_, terms) -> terms.sumOf { term -> if (lower.contains(term)) 1 else 0 } }
        val category = categorySignal.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key ?: "Interesting"
        val signalCount = categorySignal.values.sum()
        val hook = hookPhrases.any(lower::contains)
        val endsCleanly = lower.trimEnd().lastOrNull() in setOf('.', '?', '!')
        val durationFit = (1f - (abs(duration - preferredMs).toFloat() / maxOf(preferredMs, 90_000L))).coerceIn(0f, 1f)
        val score = (
            26 + distinctRatio * 24 + signalCount.coerceAtMost(5) * 5 +
                (if (hook) 12 else 0) + (if (endsCleanly) 5 else 0) + durationFit * 8
            ).roundToInt().coerceIn(1, 100)
        val reasons = buildList {
            if (hook) add("starts with a recognizable hook")
            if (signalCount > 0) add("contains ${category.lowercase()} language")
            if (distinctRatio >= 0.55f) add("uses varied wording")
            if (endsCleanly) add("ends at a sentence boundary")
            if (isEmpty()) add("forms a complete transcript window")
        }
        val title = text.split(Regex("(?<=[.!?])\\s+|\\s+")).take(8).joinToString(" ").trim().trimEnd(',', ';', ':')
            .take(72).ifBlank { "$category moment" }.let { if (it.length >= 72) "$it…" else it }
        val stableId = UUID.nameUUIDFromBytes("$projectId:$start:$end".toByteArray()).toString()
        return RankedMoment(stableId, start, end, title, category, score, "Ranked from local transcript signals: ${reasons.joinToString(", ")}.", text)
    }
}

