package com.ktmusic.lyrics.parse

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.LyricWord

/** LRC and "enhanced" LRC (`<mm:ss.xx>` word stamps), plus plain text. */
object LrcParser {
    private val LINE_TIME = Regex("""\[(\d{1,3}):(\d{2})(?:(?:\.|:)(\d{1,3}))?\]""")
    private val WORD_TIME = Regex("""<(\d{1,3}):(\d{2})(?:(?:\.|:)(\d{1,3}))?>""")
    private val OFFSET = Regex("""\[offset:\s*([+-]?\d+)\s*\]""")
    private val METADATA = Regex("""^\[(ti|ar|al|by|au|id|hash|sign|qq|total|offset|length|re|ve|tool)\s*:.*\]$""", RegexOption.IGNORE_CASE)

    /** LRC if it has timestamps, plain text otherwise. */
    fun parseAuto(text: String): List<LyricLine> = if (LINE_TIME.containsMatchIn(text)) parse(text) else plain(text)

    fun plain(text: String): List<LyricLine> = text.trim().lines()
        .map { it.trim() }
        .filterNot { METADATA.matches(it) }
        .map { LyricLine(it) }

    fun parse(text: String): List<LyricLine> {
        // [offset:+500] means "show 500 ms earlier" in the LRC convention.
        val offset = OFFSET.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0
        val out = mutableListOf<LyricLine>()
        for (raw in text.lineSequence()) {
            var rest = raw.trim()
            val stamps = mutableListOf<Long>()
            while (true) {
                val m = LINE_TIME.matchAt(rest, 0) ?: break
                stamps += (toMs(m) - offset).coerceAtLeast(0)
                rest = rest.substring(m.value.length).trimStart()
            }
            stamps.forEach { out += line(it, rest, offset) }
        }
        return out.sortedBy { it.startMs }
    }

    private fun line(startMs: Long, body: String, offset: Long): LyricLine {
        val tags = WORD_TIME.findAll(body).toList()
        if (tags.isEmpty()) return LyricLine(body, startMs)
        val words = mutableListOf<LyricWord>()
        val head = body.substring(0, tags.first().range.first)
        if (head.isNotBlank()) words += LyricWord(head, startMs)
        for ((i, tag) in tags.withIndex()) {
            val end = tags.getOrNull(i + 1)?.range?.first ?: body.length
            val segment = body.substring(tag.range.last + 1, end)
            val time = (toMs(tag) - offset).coerceAtLeast(0)
            if (segment.isBlank()) {
                // A stamp with nothing after it marks where the previous word ends.
                words.lastOrNull()?.let { words[words.lastIndex] = it.copy(text = it.text + segment, endMs = it.endMs ?: time) }
            } else {
                words += LyricWord(segment, time)
            }
        }
        return LyricLine(words.joinToString("") { it.text }.trim(), startMs, words.lastOrNull()?.endMs, words)
    }

    private fun toMs(m: MatchResult): Long {
        val (min, sec, frac) = m.destructured
        val millis = when (frac.length) {
            0 -> 0L
            1 -> frac.toLong() * 100
            2 -> frac.toLong() * 10
            else -> frac.toLong()
        }
        return (min.toLong() * 60 + sec.toLong()) * 1000 + millis
    }
}
