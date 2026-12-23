package com.ktmusic.lyrics.parse

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.LyricWord

/**
 * Apple Music style TTML (what lrc.red, BetterLyrics, Unison and AMLL serve): word or syllable
 * timing, background vocals (`x-bg`); translations and romanizations are skipped.
 * A small tokenizer instead of javax.xml, so it behaves the same on Android and desktop.
 */
object TtmlParser {
    private val TOKEN = Regex("""<!--[\s\S]*?-->|<[^>]*>|[^<]+""")
    private val ATTR = Regex("""([\w:.-]+)\s*=\s*("([^"]*)"|'([^']*)')""")

    private data class Span(val begin: Long?, val end: Long?, val role: String?)

    private class Line(val begin: Long?, val end: Long?) {
        val words = mutableListOf<LyricWord>()
        val text = StringBuilder()

        fun add(chunk: String, span: Span?, background: Boolean) {
            text.append(chunk)
            if (chunk.isBlank()) {
                // Space between spans = a word boundary; keep it on the previous word.
                words.lastOrNull()?.takeIf { !it.text.endsWith(' ') }?.let { words[words.lastIndex] = it.copy(text = it.text + " ") }
            } else if (span?.begin != null) {
                words += LyricWord(chunk, span.begin, span.end, background)
            }
        }

        fun build(): LyricLine? {
            val full = text.toString().replace(Regex("\\s+"), " ").trim()
            if (full.isEmpty() && begin == null) return null
            val trimmed = words.toMutableList()
            if (trimmed.isNotEmpty()) trimmed[trimmed.lastIndex] = trimmed.last().let { it.copy(text = it.text.trimEnd()) }
            return LyricLine(full, begin ?: trimmed.firstOrNull()?.startMs, end, trimmed)
        }
    }

    fun parse(xml: String): List<LyricLine> {
        val lines = mutableListOf<LyricLine>()
        val spans = ArrayDeque<Span>()
        var line: Line? = null
        var inBody = false
        for (match in TOKEN.findAll(xml)) {
            val token = match.value
            if (token.startsWith("<!--")) continue
            if (!token.startsWith("<")) {
                val current = line ?: continue
                if (spans.any { it.role == "x-translation" || it.role == "x-roman" }) continue
                val chunk = unescape(token).replace(Regex("\\s+"), " ")
                current.add(chunk, spans.lastOrNull { it.begin != null }, spans.any { it.role == "x-bg" })
                continue
            }
            val closing = token.startsWith("</")
            val selfClosing = token.endsWith("/>")
            val name = token.removePrefix("</").removePrefix("<")
                .takeWhile { !it.isWhitespace() && it != '>' && it != '/' }
                .substringAfter(':')
            when {
                name == "body" -> inBody = !closing
                !inBody -> Unit
                name == "p" && closing -> {
                    line?.build()?.let { lines += it }
                    line = null
                    spans.clear()
                }
                name == "p" && !selfClosing -> attributes(token).let {
                    line = Line(it["begin"]?.let(::time), it["end"]?.let(::time))
                }
                name == "span" && closing -> spans.removeLastOrNull()
                name == "span" && !selfClosing -> attributes(token).let {
                    spans.addLast(Span(it["begin"]?.let(::time), it["end"]?.let(::time), it["ttm:role"] ?: it["role"]))
                }
                name == "br" -> line?.add(" ", null, false)
            }
        }
        return if (lines.all { it.startMs != null }) lines.sortedBy { it.startMs } else lines
    }

    private fun attributes(tag: String): Map<String, String> =
        ATTR.findAll(tag).associate { it.groupValues[1] to unescape(it.groupValues[3].ifEmpty { it.groupValues[4] }) }

    /** "27.395", "1:02.5", "1:02:03.5", "12.5s" or "450ms" -> milliseconds. */
    internal fun time(value: String): Long? {
        val t = value.trim()
        if (t.endsWith("ms")) return t.dropLast(2).toDoubleOrNull()?.toLong()
        val parts = t.removeSuffix("s").split(':')
        var seconds = 0.0
        for (part in parts) seconds = seconds * 60 + (part.toDoubleOrNull() ?: return null)
        return Math.round(seconds * 1000)
    }

    private val ENTITY = Regex("&(#x[0-9a-fA-F]+|#\\d+|amp|lt|gt|quot|apos|nbsp);")

    /** XML / HTML entities (QQ Music also sends lyrics this way). */
    internal fun unescape(s: String): String = if ('&' !in s) s else ENTITY.replace(s) { m ->
        when (val e = m.groupValues[1]) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            "nbsp" -> " "
            else -> {
                val code = if (e.startsWith("#x")) e.drop(2).toInt(16) else e.drop(1).toInt()
                String(Character.toChars(code))
            }
        }
    }
}
