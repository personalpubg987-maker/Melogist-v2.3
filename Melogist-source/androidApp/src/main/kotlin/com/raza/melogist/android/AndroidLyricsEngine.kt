package com.raza.melogist.android

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.LyricWord
import com.ktmusic.lyrics.Lyrics
import com.ktmusic.lyrics.LyricsEngine
import com.ktmusic.lyrics.LyricsKit
import com.ktmusic.lyrics.SyncType
import com.ktmusic.lyrics.TrackQuery
import com.raza.melogist.shared.api.lyrics.LyricsEngineBridge
import com.raza.melogist.shared.api.lyrics.MlxBuilder
import com.raza.melogist.shared.api.lyrics.MlxWord
import com.raza.melogist.shared.api.lyrics.YouTubeLyricsApi
import com.raza.melogist.shared.api.lyrics.YouTubeLyricsProvider
import com.raza.melogist.shared.model.LyricsProvider
import com.raza.melogist.shared.model.LyricsWithProvider
import com.raza.melogist.shared.network.QuietHttpFailures
import com.raza.melogist.shared.network.createHttpClient
import com.raza.melogist.shared.settings.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.context.GlobalContext

/** The User-Agent the lyrics and audio services ask for: the app and where to reach its developers. */
internal val APP_USER_AGENT = "Melogist/${BuildConfig.VERSION_NAME} (https://github.com/personalpubg987-maker/Melogist-v2.3)"

/** Connects the [LyricsEngine] library to the app's lyrics lookup, provider names and saved format. */
internal class AndroidLyricsEngine : LyricsEngineBridge {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + QuietHttpFailures)
    private val inFlight = mutableMapOf<Any, Deferred<LyricsWithProvider?>>()
    private val httpClient by lazy { createHttpClient() }
    private val wordFirst by lazy { createEngine(preferWordSync = true) }
    private val lineFirst by lazy { createEngine(preferWordSync = false) }

    private fun createEngine(preferWordSync: Boolean) =
        LyricsKit.create(
            client = httpClient,
            userAgent = APP_USER_AGENT,
            youTubeLyrics = { videoId -> YouTubeLyricsProvider(GlobalContext.get().get<YouTubeLyricsApi>()).getLyrics(videoId)?.toLrc() },
            preferWordSync = preferWordSync,
        )

    override fun supports(provider: LyricsProvider): Boolean = provider in ENGINE_IDS

    override suspend fun lyricsFor(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long?,
        videoId: String?,
        order: List<LyricsProvider>,
    ): LyricsWithProvider? {
        val ids = order.mapNotNull(ENGINE_IDS::get)
        if (ids.isEmpty()) return null
        val query =
            TrackQuery(
                title = title,
                artist = artist,
                album = album,
                durationSec = durationMs?.takeIf { it > 0 }?.let { ((it + 500) / 1000).toInt() },
                videoId = videoId,
            )
        val preferWordSync = Settings.shared.preferWordSyncedLyrics
        // A prefetch and the lyrics screen often ask for one song at once; they share one lookup.
        val key = Triple(query, ids, preferWordSync)
        val lookup =
            synchronized(inFlight) {
                inFlight.getOrPut(key) {
                    scope.async(start = CoroutineStart.LAZY) { find(if (preferWordSync) wordFirst else lineFirst, query, ids) }.also { job ->
                        job.invokeOnCompletion { synchronized(inFlight) { inFlight.remove(key, job) } }
                    }
                }
            }
        return lookup.await()
    }

    private suspend fun find(
        engine: LyricsEngine,
        query: TrackQuery,
        ids: List<String>,
    ): LyricsWithProvider? {
        var order = ids
        repeat(MAX_REJECTED_RESULTS + 1) {
            val lyrics =
                try {
                    withTimeoutOrNull(LOOKUP_TIMEOUT_MS) { engine.lyricsFor(query, order) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                } ?: return null
            val id = engineId(lyrics.source)
            val provider = ENGINE_IDS.entries.firstOrNull { it.value == id }?.key ?: return null
            cleanLyrics(lyrics)?.let { return LyricsWithProvider(it.toMlx(query, provider), providerName(provider)) }
            order = order - checkNotNull(id)
        }
        return null
    }

    override fun resetCooldowns() {
        wordFirst.resetCooldowns()
        lineFirst.resetCooldowns()
    }

    private companion object {
        const val LOOKUP_TIMEOUT_MS = 25_000L
        const val MAX_REJECTED_RESULTS = 3
    }
}

private val ENGINE_IDS =
    mapOf(
        LyricsProvider.LRCRED to "lrcred",
        LyricsProvider.BINILYRICS to "binilyrics",
        LyricsProvider.BETTERLYRICS to "betterlyrics",
        LyricsProvider.PORTATO to "portato",
        LyricsProvider.LYRICSPLUS to "lyricsplus",
        LyricsProvider.UNISON to "unison",
        LyricsProvider.YOUTUBESUBTITLE to "ytcaptions",
        LyricsProvider.YOUTUBE to "youtube",
        LyricsProvider.KUGOU to "kugou",
        LyricsProvider.LRCLIB to "lrclib",
        LyricsProvider.GENIUS to "genius",
        LyricsProvider.NETEASE to "netease",
        LyricsProvider.QQ to "qq",
    )

/** [Lyrics.source] is a display name; LyricsPlus appends its own source and NetEase may answer from the AMLL database. */
internal fun engineId(source: String): String? =
    when (source.substringBefore(" (")) {
        "lrc.red" -> "lrcred"
        "BiniLyrics" -> "binilyrics"
        "BetterLyrics" -> "betterlyrics"
        "BetterLyrics Portato", "Portato" -> "portato"
        "LyricsPlus" -> "lyricsplus"
        "Unison" -> "unison"
        "YouTube captions" -> "ytcaptions"
        "YouTube Music" -> "youtube"
        "KuGou" -> "kugou"
        "LRCLIB" -> "lrclib"
        "Genius" -> "genius"
        "NetEase", "AMLL TTML DB" -> "netease"
        "QQ Music" -> "qq"
        else -> null
    }

/** A name [LyricsProvider.parseTokenFromSettings] reads back, so saved lyrics keep their source. */
private fun providerName(provider: LyricsProvider): String =
    when (provider) {
        LyricsProvider.LRCRED -> "lrc.red"
        LyricsProvider.BINILYRICS -> "BiniLyrics"
        LyricsProvider.BETTERLYRICS -> "BetterLyrics"
        LyricsProvider.PORTATO -> "Portato"
        LyricsProvider.LYRICSPLUS -> "LyricsPlus"
        LyricsProvider.UNISON -> "Unison"
        LyricsProvider.YOUTUBESUBTITLE -> "YouTube Subtitle"
        LyricsProvider.YOUTUBE -> "YouTube Music"
        LyricsProvider.KUGOU -> "KuGou"
        LyricsProvider.LRCLIB -> "LrcLib"
        LyricsProvider.GENIUS -> "Genius"
        LyricsProvider.NETEASE -> "NetEase"
        LyricsProvider.QQ -> "QQ Music"
        else -> provider.name
    }

/** The app's YouTube lookup answers in MLX; the engine reads LRC and plain text. */
private fun String.toLrc(): String {
    val entries = com.raza.melogist.shared.api.lyrics.LyricsUtils.parseLyrics(this)
    val timed = com.raza.melogist.shared.api.lyrics.LyricsUtils.hasPlaybackTiming(entries)
    return Lyrics(entries.map { LyricLine(it.text, it.time.takeIf { timed }) }, "").toLrc()
}

private val TIMING_TAG = Regex("""\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?]|<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>""")
private val METADATA_LINE = Regex("""^\[(?:ar|al|ti|au|by|re|ve|length|offset|la|id):.*]$""", RegexOption.IGNORE_CASE)
private val HTML_TAG = Regex("""</?[a-zA-Z][^<>]{0,200}>""")
private val URL = Regex("""(?:https?://|www\.)\S+""", RegexOption.IGNORE_CASE)
private val CREDIT_LINE =
    Regex(
        """^\s*(?:lyrics?|written|composed|produced|composer|lyricist|producer|arranger|subtitles?|synced|transcribed|作词|作曲|编曲|制作人|词|曲)""" +
            """(?:\s+(?:by|from))?\s*[:：].*$""",
        RegexOption.IGNORE_CASE,
    )
private val JSON_PIECE = Regex("""^\s*[{\[]?\s*"[\w-]+"\s*:.*$""")

private fun cleanText(raw: String): String =
    raw
        .replace("\\n", " ")
        .replace(TIMING_TAG, "")
        .replace(HTML_TAG, "")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")

/** Lyrics safe to show, or null when what is left is not lyrics. Timings are only kept, never made up. */
internal fun cleanLyrics(lyrics: Lyrics): Lyrics? {
    if (lyrics.lines.isEmpty()) return null
    val lines =
        lyrics.lines.flatMap { line ->
            // A plain block with literal "\n" in it is several lines, not one.
            if (line.startMs == null && "\\n" in line.text) line.text.split("\\n").map { LyricLine(it) } else listOf(line)
        }.mapNotNull { line ->
            val trimmed = line.text.trim()
            if (METADATA_LINE.matches(trimmed) || CREDIT_LINE.matches(trimmed) || JSON_PIECE.matches(trimmed) || URL.containsMatchIn(trimmed)) {
                return@mapNotNull null
            }
            val words = line.words.map { it.copy(text = cleanText(it.text)) }.filter { it.text.isNotEmpty() }
            line.copy(text = cleanText(line.text).trim(), words = words)
        }
    val kept = lines.filterIndexed { index, line ->
        val previous = lines.getOrNull(index - 1)
        // Blank lines separate verses in plain text; one is enough. A repeat at the same time is a duplicate.
        !(line.text.isEmpty() && (previous == null || previous.text.isEmpty())) &&
            !(line.startMs != null && previous?.startMs == line.startMs && previous.text == line.text)
    }
    val texts = kept.map { it.text }.filter { it.isNotEmpty() }
    val letters = texts.sumOf { text -> text.count(Char::isLetter) }
    if (letters < MIN_LYRICS_LETTERS || texts.any { it.length > MAX_LINE_LENGTH }) return null
    if (texts.count { '{' in it || '}' in it || '\uFFFD' in it } * 5 > texts.size) return null
    return lyrics.copy(lines = kept)
}

private const val MIN_LYRICS_LETTERS = 12
private const val MAX_LINE_LENGTH = 1_000

private fun List<LyricWord>.toMlxWords(lineEndMs: Long): List<MlxWord> =
    mapIndexed { index, word ->
        val end = word.endMs ?: getOrNull(index + 1)?.startMs ?: lineEndMs
        MlxWord(word.text.trimEnd(), word.startMs, maxOf(end, word.startMs), hasTrailingSpace = word.text.last().isWhitespace())
    }

/** The app's own saved format: unlike LRC it keeps the credit link and the backing vocals. */
internal fun Lyrics.toMlx(
    query: TrackQuery,
    provider: LyricsProvider,
): String {
    val builder =
        MlxBuilder()
            .meta(providerName(provider), sourceId = creditUrl?.takeIf { it.startsWith("https://") && it.none(Char::isWhitespace) })
            .song(title = query.title, artist = query.artist)
    if (sync == SyncType.PLAIN) {
        lines.forEach { builder.unsyncedLine(it.text) }
        return builder.build()
    }
    val timed = lines.filter { it.startMs != null }
    timed.forEachIndexed { index, line ->
        val start = checkNotNull(line.startMs)
        val next = timed.getOrNull(index + 1)?.startMs
        val main = line.words.filterNot(LyricWord::isBackground)
        val backing = line.words.filter(LyricWord::isBackground)
        val end = line.endMs ?: line.words.mapNotNull(LyricWord::endMs).maxOrNull() ?: next
        when {
            main.isNotEmpty() && line.words.size > 1 -> {
                val lineEnd = maxOf(end ?: (main.last().startMs + LAST_WORD_MS), start)
                builder.line(start, lineEnd, words = main.toMlxWords(lineEnd), backgroundWords = backing.toMlxWords(lineEnd))
            }
            line.endMs != null -> builder.line(start, maxOf(line.endMs, start), line.text)
            else -> builder.line(start, line.text)
        }
    }
    return builder.build()
}

private const val LAST_WORD_MS = 1_000L
