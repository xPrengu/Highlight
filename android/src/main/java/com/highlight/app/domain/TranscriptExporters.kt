package com.highlight.app.domain

enum class ExportFormat(val extension: String, val mimeType: String) {
    TXT("txt", "text/plain"),
    SRT("srt", "application/x-subrip"),
    CSV("csv", "text/csv"),
    JSON("json", "application/json")
}

data class ExportHighlight(
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val category: String,
    val score: Int,
    val explanation: String,
    val manual: Boolean,
    val favorite: Boolean,
    val accepted: Boolean,
    val dismissed: Boolean,
    val transcript: String
)

object TranscriptExporters {
    fun transcriptTxt(segments: List<TimedText>, startMs: Long = 0, endMs: Long = Long.MAX_VALUE): String =
        segments.filter { it.endMs > startMs && it.startMs < endMs }.joinToString("\n") { segment ->
            "[${clock(segment.startMs)}] ${segment.text.trim()}"
        }.trimEnd() + "\n"

    fun srt(segments: List<TimedText>, startMs: Long = 0, endMs: Long = Long.MAX_VALUE, clipRelative: Boolean = false): String {
        val selected = segments.filter { it.endMs > startMs && it.startMs < endMs }
        return selected.mapIndexed { index, segment ->
            val from = maxOf(segment.startMs, startMs)
            val to = minOf(segment.endMs, endMs)
            val shift = if (clipRelative) startMs else 0L
            "${index + 1}\n${srtTime((from - shift).coerceAtLeast(0))} --> ${srtTime((to - shift).coerceAtLeast(0))}\n${segment.text.trim()}"
        }.joinToString("\n\n").let { if (it.isBlank()) it else "$it\n" }
    }

    fun highlightsCsv(items: List<ExportHighlight>): String = buildString {
        appendLine("number,title,start_time,end_time,duration,category,relevance_score,manual,favorite,explanation")
        items.forEachIndexed { index, item ->
            val row = listOf(
                (index + 1).toString(), item.title, clock(item.startMs), clock(item.endMs), clock(item.endMs - item.startMs),
                item.category, item.score.toString(), item.manual.toString(), item.favorite.toString(), item.explanation
            )
            appendLine(row.joinToString(",") { csv(it) })
        }
    }

    fun highlightsJson(items: List<ExportHighlight>): String = items.joinToString(",\n", "[\n", "\n]\n") { item ->
        """  {"title":"${json(item.title)}","startMs":${item.startMs},"endMs":${item.endMs},"durationMs":${item.endMs - item.startMs},"category":"${json(item.category)}","relevanceScore":${item.score},"manual":${item.manual},"favorite":${item.favorite},"accepted":${item.accepted},"dismissed":${item.dismissed},"explanation":"${json(item.explanation)}","transcript":"${json(item.transcript)}"}"""
    }

    fun clock(ms: Long): String {
        val totalSeconds = ms.coerceAtLeast(0) / 1000
        return "%02d:%02d:%02d".format(totalSeconds / 3600, (totalSeconds / 60) % 60, totalSeconds % 60)
    }

    private fun srtTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0)
        return "%02d:%02d:%02d,%03d".format(safe / 3_600_000, (safe / 60_000) % 60, (safe / 1_000) % 60, safe % 1_000)
    }

    private fun csv(value: String) = "\"${value.replace("\"", "\"\"")}\""
    private fun json(value: String): String = buildString {
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char.code < 0x20) append("\\u%04x".format(char.code)) else append(char)
            }
        }
    }
}

