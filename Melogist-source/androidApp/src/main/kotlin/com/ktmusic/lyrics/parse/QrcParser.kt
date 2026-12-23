package com.ktmusic.lyrics.parse

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.LyricWord

/**
 * QQ Music's QRC word-timed format, which the BetterLyrics-compatible `/qq` ("Portato")
 * endpoints serve: `[lineStart,lineDur]head(wordStart,wordDur)word(wordStart,wordDur)word2`.
 * Same line stamps as NetEase YRC, but word tags carry two numbers instead of three,
 * and the text before the first tag belongs to the line head.
 */
object QrcParser {
    private val LINE = Regex("""^\[(\d+),(\d+)\](.*)$""")
    private val WORD = Regex("""\((\d+),(\d+)\)""")

    fun parse(text: String): List<LyricLine> = text.lineSequence().mapNotNull { raw ->
        val (start, duration, body) = LINE.find(raw.trim())?.destructured ?: return@mapNotNull null
        val begin = start.toLong()
        val tags = WORD.findAll(body).toList()
        val words = mutableListOf<LyricWord>()
        val headEnd = tags.firstOrNull()?.range?.first ?: body.length
        val head = body.substring(0, headEnd)
        if (head.isNotBlank()) words += LyricWord(head, begin, begin + duration.toLong())
        tags.forEachIndexed { i, tag ->
            val end = tags.getOrNull(i + 1)?.range?.first ?: body.length
            val at = tag.groupValues[1].toLong()
            val segment = body.substring(tag.range.last + 1, end)
            if (segment.isNotBlank()) words += LyricWord(segment, at, at + tag.groupValues[2].toLong())
        }
        val folded = words.foldSpaces()
        val lineText = if (folded.isEmpty()) body else folded.joinToString("") { it.text }
        val cleaned = lineText.trim()
        if (cleaned.isEmpty()) null
        else LyricLine(cleaned, begin, begin + duration.toLong(), folded)
    }.toList()
}
