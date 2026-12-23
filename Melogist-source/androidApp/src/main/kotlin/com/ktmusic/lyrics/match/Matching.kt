package com.ktmusic.lyrics.match

import com.ktmusic.lyrics.TrackQuery
import java.text.Normalizer
import kotlin.math.abs

/** Makes sure a search hit really is the song that's playing. Wrong lyrics are worse than none. */
object Matching {
    private const val MAX_DURATION_DIFF = 5.0

    private val NOISE_BRACKETS = Regex(
        """\s*[(\[【（][^)\]】）]*\b(official|video|audio|lyrics?|lyrical|visuali[sz]er|hd|4k|mv|feat|ft|prod|from|remaster(ed)?|coke studio|full song)\b[^)\]】）]*[)\]】）]""",
        RegexOption.IGNORE_CASE,
    )
    private val TRAILING_NOISE = Regex("""\s+[-–]\s*(official.*|lyrics?.*|audio|video)$""", RegexOption.IGNORE_CASE)
    private val TRAILING_FEAT = Regex("""\s+(feat\.?|ft\.)\s+.*$""", RegexOption.IGNORE_CASE)
    private val ARTIST_SPLIT = Regex("""\s*(?:,|&|;|\s(?:x|feat\.?|ft\.?)\s)\s*""", RegexOption.IGNORE_CASE)
    private val VERSION_TAGS = listOf(
        "remix", "live", "acoustic", "slowed", "reverb", "sped up", "nightcore", "lofi", "lo fi",
        "karaoke", "instrumental", "cover", "unplugged", "reprise", "mashup", "piano",
    )

    /** "Pasoori | Coke Studio | Season 14" -> "Pasoori", "Song (Official Video)" -> "Song". */
    fun cleanTitle(raw: String): String = raw.substringBefore('|').ifBlank { raw }
        .replace(NOISE_BRACKETS, "")
        .replace(TRAILING_NOISE, "")
        .replace(TRAILING_FEAT, "")
        .trim()
        .ifEmpty { raw.trim() }

    fun cleanArtist(raw: String): String = raw
        .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
        .replace("VEVO", "")
        .trim()

    fun primaryArtist(raw: String): String = splitArtists(raw).firstOrNull() ?: cleanArtist(raw)

    private fun splitArtists(raw: String) = cleanArtist(raw).split(ARTIST_SPLIT).map { it.trim() }.filter { it.isNotEmpty() }

    /** Lowercase, punctuation removed. Only Latin accents are stripped, so Hindi/Urdu vowel signs survive. */
    internal fun normalize(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFKD)
        .replace(Regex("[\\u0300-\\u036f]"), "")
        .replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), " ")
        .trim()

    private fun String.containsWords(other: String) = " $this ".contains(" $other ")

    private fun versionTags(title: String): Set<String> {
        val t = normalize(title)
        return VERSION_TAGS.filter { t.containsWords(it) }.toSet()
    }

    private fun artistsOverlap(ours: String, theirs: String): Boolean {
        val a = normalize(cleanArtist(ours))
        val b = normalize(cleanArtist(theirs))
        if (a.isEmpty() || b.isEmpty()) return false
        val ourList = splitArtists(ours).map(::normalize).filter { it.isNotEmpty() }
        val theirList = splitArtists(theirs).map(::normalize).filter { it.isNotEmpty() }
        return ourList.any { b.containsWords(it) } || theirList.any { a.containsWords(it) }
    }

    /** Higher is better; null means "this is not our song". */
    fun score(query: TrackQuery, title: String, artist: String, durationSec: Double?): Int? {
        val wanted = query.durationSec?.takeIf { it > 0 }
        val diff = if (wanted != null && durationSec != null && durationSec > 0) abs(durationSec - wanted) else null
        if (diff != null && diff > MAX_DURATION_DIFF) return null

        val want = normalize(cleanTitle(query.title))
        val got = normalize(cleanTitle(title))
        if (want.isEmpty() || got.isEmpty()) return null
        val exact = want == got
        if (!exact && !got.containsWords(want) && !want.containsWords(got)) return null
        if (versionTags(query.title) != versionTags(title)) return null

        val artistOk = artistsOverlap(query.artist, artist)
        // A partial title needs the artist AND the length; a different artist needs exact title + length.
        if (!exact && (!artistOk || diff == null)) return null
        if (!artistOk && !(exact && diff != null && diff <= 2)) return null

        var score = 0
        if (exact) score += 40
        if (artistOk) score += 40
        if (diff != null) score += (20 - (diff * 4).toInt()).coerceAtLeast(0)
        return score
    }

    /** The best matching item, or null. Ties keep the source's own ranking. */
    fun <T> best(
        query: TrackQuery,
        items: List<T>,
        title: (T) -> String?,
        artist: (T) -> String?,
        durationSec: (T) -> Double?,
        bonus: (T) -> Int = { 0 },
    ): T? = items.mapNotNull { item ->
        val t = title(item) ?: return@mapNotNull null
        val s = score(query, t, artist(item).orEmpty(), durationSec(item)) ?: return@mapNotNull null
        (s + bonus(item)) to item
    }.maxByOrNull { it.first }?.second
}
