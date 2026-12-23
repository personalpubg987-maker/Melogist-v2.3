/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.shared.api.lyrics

import com.raza.melogist.shared.settings.PerformancePolicy as OptPolicy
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import com.raza.melogist.shared.model.LyricsWithProvider
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

@Serializable
data class LrcLibResponse(
    val id: Long,
    val name: String,
    val artistName: String,
    val albumName: String? = null,
    val duration: Float,
    val instrumental: Boolean,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
    val hasWordSync: Boolean = false,
    val lyricsfile: String? = null,
    val ttml: String? = null,
)

class LrcLibLyricsProvider(
    private val httpClient: HttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val baseUrl = "https://lrclib.net/api"

    private val transport = HybridHttp(httpClient)

    suspend fun getLyrics(title:String,artist:String,duration:Long?,album:String?=null,singleAttempt:Boolean=false):String? =
        resolve(title,artist,duration,album,singleAttempt)?.lyrics

    internal suspend fun resolve(title:String,artist:String,duration:Long?,album:String?,singleAttempt:Boolean):LyricsWithProvider? {
        if (title.isBlank() || artist.isBlank() || title.length>512 || artist.length>512) return null
        val platform=LyricsPlatform.current
        val memo = if (OptPolicy.active(OptPolicy.normalize)) mutableMapOf<String,String>() else null
        fun n(s:String):String {
            if (memo == null || s.length > 512 || memo.size >= 128) return platform?.normalize(s) ?: s
            return memo.getOrPut(s) { platform?.normalize(s) ?: s }
        }
        val name=Recording.clean(n(title))
        val fields=linkedMapOf("track_name" to name,"artist_name" to n(artist))
        if (!album.isNullOrBlank()) fields["album_name"]=album.trim()
        val ms=duration?.takeIf { it>0 }
        val queries=mutableListOf<Pair<String,Map<String,String>>>()
        if (!album.isNullOrBlank() && ms!=null && !singleAttempt) queries.add("get" to (fields + ("duration" to (ms/1000).toString())))
        if (queries.isEmpty()) queries.add("search" to fields)
        if (!singleAttempt) {
            val relaxed=mapOf("track_name" to stripFeatAndDecorators(name),"artist_name" to (Recording.artists(artist).firstOrNull() ?: artist))
            if (queries.first().first=="get" || relaxed.mapValues { it.value.lowercase() }!=fields.mapValues { it.value.lowercase() }) queries.add("search" to relaxed)
        }
        var failure:Exception?=null
        var plain:LyricsWithProvider?=null
        val hosts=listOf(OWN_CATALOGUE,baseUrl).filter { it.startsWith("https://") }.distinct()
        for (host in hosts) {
            try {
                val paths=if(host==baseUrl) queries else listOf("search" to fields)
                for (i in 0..paths.size) {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val roman=i==paths.size
                    val (path,args)=if (!roman) paths[i] else {
                        if (host!=baseUrl || singleAttempt || ms==null) break
                        val latin=platform?.roman(name) ?: break
                        "search" to mapOf("track_name" to latin,"artist_name" to (platform.roman(artist) ?: artist))
                    }
                    val page=transport.read(host,path,args)
                    val body=page.text ?: continue
                    val rows=if(body.startsWith('[')) json.decodeFromString<List<LrcLibResponse>>(body) else listOf(json.decodeFromString<LrcLibResponse>(body))
                    val ranked=rows.take(60).map { row -> row to Recording.score(if (roman) args.getValue("track_name") else n(title),if(roman) args.getValue("artist_name") else n(artist),album,ms,n(row.name),n(row.artistName),row.albumName,row.duration.toDouble()) }
                        .filter { it.second>=75 }.sortedWith(compareByDescending<Pair<LrcLibResponse,Int>> { it.second }.thenByDescending { it.first.ttml!=null || it.first.hasWordSync }.thenByDescending { !it.first.syncedLyrics.isNullOrBlank() })
                    for ((row,_) in ranked) {
                        if (row.instrumental && ranked.first().first==row && ranked.first().second>=90) return plain
                        if (row.instrumental) continue
                        val value=try {
                            if (host!=baseUrl) row.ttml ?: row.syncedLyrics ?: row.plainLyrics else candidateToMlx(row,title,artist)
                        } catch (e:CancellationException) { throw e } catch (_:Exception) { null } ?: continue
                        val lines=LyricsUtils.parseLyrics(value)
                        if (lines.none { it.text.isNotBlank() } || lines.any { line ->
                            val limit=(ms ?: 86400000L)+2000
                            line.time>limit || line.endTime?.let { it<line.time || it>limit }==true ||
                                line.words.orEmpty().any { !it.startTime.isFinite() || !it.endTime.isFinite() || it.startTime<0 || it.endTime<it.startTime || it.endTime*1000>limit }
                        }) continue
                        val result=LyricsWithProvider(value,if(host==baseUrl) "LrcLib" else "Owner catalogue",isComplete=page.allowRoom)
                        if (LyricsUtils.hasPlaybackTiming(lines)) return result
                        if (plain==null) plain=result
                    }
                    if (plain!=null) break
                }
            } catch (e:CancellationException) { throw e } catch (e:Exception) { failure=e }
        }
        if (plain==null) failure?.let { throw it }
        return plain
    }

    private fun candidateToMlx(
        candidate: LrcLibResponse,
        title: String,
        artist: String,
    ): String? {
        if (candidate.hasWordSync) {
            candidate.lyricsfile
                ?.let { runCatching { lyricsfileToMlx(it, title, artist, sourceId = candidate.id.toString()) }.getOrNull() }
                ?.takeIf(MlxParser::isMlxFormat)
                ?.let { return it }
        }
        candidate.syncedLyrics
            ?.takeIf { it.isNotBlank() }
            ?.let { lrcToMlx(it, title, artist, source = "LrcLib", sourceId = candidate.id.toString()) }
            ?.let { return it }
        val plain = candidate.plainLyrics?.takeIf { it.isNotBlank() } ?: return null
        return MlxBuilder()
            .meta("LrcLib", sourceId = candidate.id.toString())
            .song(title = title, artist = artist)
            .apply { plain.lines().forEach { line -> if (line.isNotBlank()) unsyncedLine(line.trim()) } }
            .build()
    }

    private fun stripFeatAndDecorators(raw: String): String =
        raw
            .replace(BRACKETED_FEAT_REGEX, " ")
            .replace(TRAILING_FEAT_REGEX, " ")
            .trim()
            .ifEmpty { raw }

    private companion object {
        val ARTIST_DELIMITER_REGEX = Regex("""(?i)[,&/+]|\b(?:feat\.?|ft\.?|featuring|with|and|x)\b""")
        val BRACKETED_FEAT_REGEX = Regex("""[\(\[](?:feat\.?|ft\.?|featuring|with)\b[^\)\]]*[\)\]]""", RegexOption.IGNORE_CASE)
        val TRAILING_FEAT_REGEX = Regex("""\s+\b(?:feat\.?|ft\.?|featuring)\b.*$""", RegexOption.IGNORE_CASE)
    }
}

@Serializable
private data class Lyricsfile(
    val version: String? = null,
    val metadata: LyricsfileMetadata? = null,
    val lines: List<LyricsfileLine>? = null,
)

@Serializable
private data class LyricsfileMetadata(
    val instrumental: Boolean = false,
)

@Serializable
private data class LyricsfileLine(
    val text: String? = null,
    @SerialName("start_ms") val startMs: Long? = null,
    @SerialName("end_ms") val endMs: Long? = null,
    val words: List<LyricsfileWord>? = null,
)

@Serializable
private data class LyricsfileWord(
    val text: String? = null,
    @SerialName("start_ms") val startMs: Long? = null,
    @SerialName("end_ms") val endMs: Long? = null,
)

private val lyricsfileYaml = Yaml(configuration = YamlConfiguration(strictMode = false))

/** Converts LRCLIB's YAML Lyricsfile; words without `end_ms` end where the next word or the line ends. */
internal fun lyricsfileToMlx(
    lyricsfile: String,
    title: String?,
    artist: String?,
    sourceId: String? = null,
): String? {
    val document = lyricsfileYaml.decodeFromString(Lyricsfile.serializer(), lyricsfile)
    // The draft spec forbids reading unknown versions as 1.0; returning null lets the caller use legacy LRC.
    if (document.version != "1.0" || document.metadata?.instrumental == true) return null
    val lines =
        document.lines
            .orEmpty()
            .filter { it.startMs != null }
            .sortedBy { it.startMs }
    val builder = MlxBuilder().meta("LrcLib", sourceId = sourceId).song(title = title, artist = artist)
    var hasLyrics = false
    lines.forEach { line ->
        val start = line.startMs ?: return@forEach
        // The spec allows overlapping lines, so a missing end comes from this line's words, never the next line.
        val lineEnd = line.endMs?.takeIf { it >= start }
        val timedWords = line.words.orEmpty().filter { !it.text.isNullOrEmpty() && it.startMs != null }
        val words = mutableListOf<MlxWord>()
        timedWords.forEachIndexed { wordIndex, word ->
            val raw = word.text!!
            // Spacing may be its own segment or sit before a word; MLX carries it as the previous word's trailing space.
            if (raw.first().isWhitespace() && words.isNotEmpty()) words[words.lastIndex] = words.last().copy(hasTrailingSpace = true)
            if (raw.isBlank()) return@forEachIndexed
            val wordStart = word.startMs!!
            val end =
                word.endMs?.takeIf { it >= wordStart }
                    ?: timedWords.getOrNull(wordIndex + 1)?.startMs?.takeIf { it > wordStart }
                    ?: lineEnd?.takeIf { it > wordStart }
                    ?: (wordStart + 500L)
            words += MlxWord(raw.trim(), wordStart, end, hasTrailingSpace = raw.last().isWhitespace())
        }
        val text = line.text?.trim().orEmpty()
        when {
            words.isNotEmpty() -> {
                builder.line(
                    minOf(start, words.minOf { it.startMs }),
                    maxOf(lineEnd ?: 0L, words.maxOf { it.endMs }),
                    words = words,
                )
            }

            text.isEmpty() -> {
                return@forEach
            }

            lineEnd != null -> {
                builder.line(start, lineEnd, text)
            }

            else -> {
                builder.line(start, text)
            }
        }
        hasLyrics = true
    }
    return if (hasLyrics) builder.build() else null
}
