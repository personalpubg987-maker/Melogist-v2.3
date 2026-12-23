package com.ktmusic.lyrics.parse

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.LyricWord

/** NetEase / QQ / KuGou put credit lines ("作词: ...") and notices inside the lyrics. */
internal object Credits {
    private val CREDIT = Regex(
        """^\s*(作词|作曲|编曲|制作人|混音|母带|监制|和声|吉他|贝斯|鼓|键盘|录音|出品|发行|词|曲|原唱|演唱|Lyrics by|Composed by|Produced by|Written by)\s*(?::|：)""",
        RegexOption.IGNORE_CASE,
    )
    private val NOTICE = Regex("""QQ音乐享有|未经.*(许可|授权)|TME享有""")
    private const val INSTRUMENTAL = "纯音乐，请欣赏"

    fun isInstrumentalNotice(lines: List<LyricLine>) = lines.any { INSTRUMENTAL in it.text }

    fun strip(lines: List<LyricLine>, artist: String): List<LyricLine> = lines.filterIndexed { index, line ->
        val header = index == 0 && (line.startMs ?: 1000) < 1000 && " - " in line.text // "Title - Artist"
        val artistOnly = index < 3 && line.text.trim().equals(artist.trim(), ignoreCase = true)
        !header && !artistOnly && !CREDIT.containsMatchIn(line.text) && !NOTICE.containsMatchIn(line.text)
    }
}

/** Some sources send spaces as their own "words": fold those into the word before. */
internal fun List<LyricWord>.foldSpaces(): List<LyricWord> = fold(mutableListOf()) { out, word ->
    if (word.text.isNotBlank()) out += word
    else if (out.isNotEmpty()) out[out.lastIndex] = out.last().let { it.copy(text = it.text + word.text) }
    out
}
