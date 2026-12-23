package com.ktmusic.lyrics

/**
 * The song you want lyrics for. Pass [durationSec] whenever you can: it is what stops
 * the remix / live / sped-up version's lyrics from being picked.
 */
data class TrackQuery(
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationSec: Int? = null,
    /** YouTube video id, if your app has it (used by Unison and the YouTube Music source). */
    val videoId: String? = null,
)

enum class SyncType { PLAIN, LINE, WORD }

data class LyricWord(
    /** Keeps its trailing space, so joining words (or syllables) rebuilds the line. */
    val text: String,
    val startMs: Long,
    val endMs: Long? = null,
    val isBackground: Boolean = false,
)

data class LyricLine(
    val text: String,
    /** null for plain (unsynced) lyrics. */
    val startMs: Long? = null,
    val endMs: Long? = null,
    val words: List<LyricWord> = emptyList(),
)

data class Lyrics(
    val lines: List<LyricLine>,
    /** Show this to the user, e.g. "Lyrics from lrc.red". */
    val source: String,
    /** A link to show next to the lyrics. lrc.red's terms require it. */
    val creditUrl: String? = null,
    val instrumental: Boolean = false,
) {
    val sync: SyncType = when {
        lines.any { it.words.size > 1 } -> SyncType.WORD
        lines.mapNotNull { it.startMs }.distinct().size > 1 -> SyncType.LINE
        else -> SyncType.PLAIN
    }

    /**
     * Standard LRC, the format most Metrolist / InnerTune style apps already store and parse.
     * [wordTags] adds `<mm:ss.xx>` word stamps ("enhanced LRC") where the source has them.
     */
    fun toLrc(wordTags: Boolean = false): String {
        if (instrumental && lines.isEmpty()) return "[00:00.00]♪"
        return lines.joinToString("\n") { line ->
            val start = line.startMs
            when {
                start == null || sync == SyncType.PLAIN -> line.text
                wordTags && line.words.isNotEmpty() -> buildString {
                    append('[').append(lrcTime(start)).append(']')
                    line.words.forEach { append('<').append(lrcTime(it.startMs)).append('>').append(it.text) }
                    line.words.last().endMs?.let { append('<').append(lrcTime(it)).append('>') }
                }
                else -> "[${lrcTime(start)}]${line.text}"
            }
        }
    }

    fun toPlainText(): String = lines.joinToString("\n") { it.text }

    private fun lrcTime(ms: Long): String {
        val cs = ms.coerceAtLeast(0) / 10
        return "%02d:%02d.%02d".format(java.util.Locale.ROOT, cs / 6000, cs / 100 % 60, cs % 100)
    }
}
