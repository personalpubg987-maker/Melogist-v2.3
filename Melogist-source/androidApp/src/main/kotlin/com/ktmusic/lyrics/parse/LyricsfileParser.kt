package com.ktmusic.lyrics.parse

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.LyricWord

/**
 * The `lines:` section of LRCLIB's Lyricsfile (YAML), only to get word timing.
 * Handles the simple layout LRCLIB writes; anything unusual returns null and the
 * caller falls back to the ordinary line-synced LRC. No YAML library needed.
 */
object LyricsfileParser {
    private val ENTRY = Regex("""^( *)(- )?([a-z_]+):(?: (.*))?$""")

    private class Entry(var text: String = "", var start: Long? = null, var end: Long? = null) {
        val words = mutableListOf<Entry>()
    }

    fun parse(yaml: String): List<LyricLine>? {
        val rows = yaml.replace("\r", "").split('\n')
        val from = rows.indexOf("lines:").takeIf { it >= 0 } ?: return null
        val lines = mutableListOf<Entry>()
        var current: Entry? = null // the line or word the next keys belong to
        for (row in rows.drop(from + 1)) {
            if (row.isBlank()) continue
            if (!row.startsWith(" ") && !row.startsWith("- ")) break // next top-level key, e.g. "plain:"
            val (indent, dash, key, value) = ENTRY.find(row)?.destructured ?: return null
            if (dash.isNotEmpty()) {
                current = Entry()
                if (indent.isEmpty()) lines += current else lines.lastOrNull()?.words?.add(current) ?: return null
            } else if (indent.length == 2 && key != "words") {
                current = lines.lastOrNull() // a key of the line, after its words block
            }
            val entry = current ?: return null
            when (key) {
                "text" -> entry.text = scalar(value) ?: return null
                "start_ms" -> entry.start = value.toLongOrNull() ?: return null
                "end_ms" -> entry.end = value.toLongOrNull()
            }
        }
        val result = lines.map { line ->
            val words = line.words.map { LyricWord(it.text, it.start ?: return null, it.end) }
            LyricLine(line.text.trim(), line.start ?: return null, line.end, words)
        }
        return result.takeIf { r -> r.any { it.words.isNotEmpty() } }
    }

    private fun scalar(v: String): String? = when {
        v.startsWith("'") -> if (v.length >= 2 && v.endsWith("'")) v.substring(1, v.length - 1).replace("''", "'") else null
        v.startsWith("\"") -> if (v.length >= 2 && v.endsWith("\"")) unquote(v.substring(1, v.length - 1)) else null
        v.startsWith("|") || v.startsWith(">") -> null
        else -> v
    }

    private fun unquote(s: String): String? {
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '\\') {
                out.append(c)
                i++
                continue
            }
            when (s.getOrNull(i + 1)) {
                'n' -> out.append('\n')
                't' -> out.append('\t')
                '"' -> out.append('"')
                '\\' -> out.append('\\')
                'u' -> {
                    out.append(s.substring(i + 2, (i + 6).coerceAtMost(s.length)).toIntOrNull(16)?.toChar() ?: return null)
                    i += 4
                }
                else -> return null
            }
            i += 2
        }
        return out.toString()
    }
}
