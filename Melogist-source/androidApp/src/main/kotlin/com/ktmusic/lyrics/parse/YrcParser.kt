package com.ktmusic.lyrics.parse

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.LyricWord

/** NetEase's word-timed format: `[lineStart,lineDur](wordStart,wordDur,0)word(...)word`. */
object YrcParser {
    private val LINE = Regex("""^\[(\d+),(\d+)\](.*)$""")
    private val WORD = Regex("""\((\d+),(\d+),-?\d+\)""")

    fun parse(text: String): List<LyricLine> = text.lineSequence().mapNotNull { raw ->
        val (start, duration, body) = LINE.find(raw.trim())?.destructured ?: return@mapNotNull null // skips JSON credit lines
        val tags = WORD.findAll(body).toList()
        val words = tags.mapIndexed { i, tag ->
            val end = tags.getOrNull(i + 1)?.range?.first ?: body.length
            val at = tag.groupValues[1].toLong()
            LyricWord(body.substring(tag.range.last + 1, end), at, at + tag.groupValues[2].toLong())
        }.foldSpaces()
        val begin = start.toLong()
        val lineText = if (words.isEmpty()) body else words.joinToString("") { it.text }
        LyricLine(lineText.trim(), begin, begin + duration.toLong(), words)
    }.toList()
}
