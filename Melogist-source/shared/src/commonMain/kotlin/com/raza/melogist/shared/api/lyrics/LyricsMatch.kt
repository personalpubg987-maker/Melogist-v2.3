/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.shared.api.lyrics

/**
 * Song matching for lyrics lookups.
 *
 * Wrong lyrics are worse than none, so a search hit is only accepted when the title really is
 * the same song and the artist/length agree. Version tags (remix, live, sped up, ...) must match
 * exactly, otherwise "Tum Hi Ho" would resolve to "Tum Hi Ho (Remix)".
 *
 * Kept dependency-free so it runs on every platform: no java.text.Normalizer.
 */
internal object LyricsMatch {
    private const val MAX_DURATION_DIFF_SEC = 6.0

    private val NOISE_BRACKETS =
        Regex(
            """\s*[(\[【（][^)\]】）]*\b(official|video|audio|lyrics?|lyrical|visuali[sz]er|hd|4k|mv|feat|ft|prod|from|remaster(ed)?|full song)\b[^)\]】）]*[)\]】）]""",
            RegexOption.IGNORE_CASE,
        )
    private val TRAILING_NOISE = Regex("""\s+[-–]\s*(official.*|lyrics?.*|audio|video)$""", RegexOption.IGNORE_CASE)
    private val TRAILING_FEAT = Regex("""\s+(feat\.?|ft\.)\s+.*$""", RegexOption.IGNORE_CASE)
    private val TOPIC_SUFFIX = Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE)
    private val ARTIST_SPLIT = Regex("""\s*(?:,|&|;|、|/|\s(?:x|feat\.?|ft\.?)\s)\s*""", RegexOption.IGNORE_CASE)

    private val VERSION_TAGS =
        listOf(
            "remix", "live", "acoustic", "slowed", "reverb", "sped up", "nightcore", "lofi", "lo fi",
            "karaoke", "instrumental", "cover", "unplugged", "reprise", "mashup", "piano", "version",
        )

    /** "Pasoori | Coke Studio | Season 14" -> "Pasoori"; "Song (Official Video)" -> "Song". */
    fun cleanTitle(raw: String): String =
        raw.substringBefore('|')
            .ifBlank { raw }
            .replace(NOISE_BRACKETS, "")
            .replace(TRAILING_NOISE, "")
            .replace(TRAILING_FEAT, "")
            .trim()
            .ifEmpty { raw.trim() }

    fun cleanArtist(raw: String): String =
        raw.replace(TOPIC_SUFFIX, "")
            .replace("VEVO", "")
            .trim()

    fun primaryArtist(raw: String): String = splitArtists(raw).firstOrNull() ?: cleanArtist(raw)

    private fun splitArtists(raw: String): List<String> =
        cleanArtist(raw).split(ARTIST_SPLIT).map { it.trim() }.filter { it.isNotEmpty() }

    /** Lowercase, punctuation removed; letters/marks of every script are kept. */
    fun normalize(value: String): String =
        value.lowercase()
            .replace(Regex("""[^\p{L}\p{M}\p{N}]+"""), " ")
            .trim()

    private fun String.containsWords(other: String): Boolean = other.isNotBlank() && " $this ".contains(" $other ")

    private fun versionTags(title: String): Set<String> {
        val normalized = normalize(title)
        return VERSION_TAGS.filter { normalized.containsWords(it) }.toSet()
    }

    private fun artistsOverlap(ours: String, theirs: String): Boolean {
        val a = normalize(cleanArtist(ours))
        val b = normalize(cleanArtist(theirs))
        if (a.isEmpty() || b.isEmpty()) return false
        val ourList = splitArtists(ours).map(::normalize).filter { it.isNotEmpty() }
        val theirList = splitArtists(theirs).map(::normalize).filter { it.isNotEmpty() }
        return ourList.any { b.containsWords(it) } || theirList.any { a.containsWords(it) }
    }

    /**
     * Score for one candidate, or null when it is a different song.
     * [songDurationSec] and the query duration are compared only when both are known.
     */
    fun score(
        title: String,
        artist: String,
        songDurationSec: Double?,
        wantedTitle: String,
        wantedArtist: String,
        wantedDurationSec: Long?,
    ): Int? {
        val wanted = wantedDurationSec?.takeIf { it > 0 }?.toDouble()
        val diff =
            if (wanted != null && songDurationSec != null && songDurationSec > 0) {
                kotlin.math.abs(songDurationSec - wanted)
            } else {
                null
            }
        if (diff != null && diff > MAX_DURATION_DIFF_SEC) return null

        val want = normalize(cleanTitle(wantedTitle))
        val got = normalize(cleanTitle(title))
        if (want.isEmpty() || got.isEmpty()) return null
        val exact = want == got
        if (!exact && !got.containsWords(want) && !want.containsWords(got)) return null
        if (versionTags(wantedTitle) != versionTags(title)) return null

        val artistOk = artistsOverlap(wantedArtist, artist)
        if (!exact && (!artistOk || diff == null)) return null
        if (!artistOk && !(exact && diff != null && diff <= 2)) return null

        var score = 0
        if (exact) score += 40
        if (artistOk) score += 40
        if (diff != null) score += (20 - (diff * 4).toInt()).coerceAtLeast(0)
        return score
    }

    /** The best matching candidate, or null. Ties keep the source's own ranking. */
    fun <T> best(
        wantedTitle: String,
        wantedArtist: String,
        wantedDurationSec: Long?,
        items: List<T>,
        title: (T) -> String?,
        artist: (T) -> String?,
        durationSec: (T) -> Double?,
        bonus: (T) -> Int = { 0 },
    ): T? =
        items
            .mapNotNull { item ->
                val candidateTitle = title(item) ?: return@mapNotNull null
                val score =
                    score(
                        title = candidateTitle,
                        artist = artist(item).orEmpty(),
                        songDurationSec = durationSec(item),
                        wantedTitle = wantedTitle,
                        wantedArtist = wantedArtist,
                        wantedDurationSec = wantedDurationSec,
                    ) ?: return@mapNotNull null
                (score + bonus(item)) to item
            }.maxByOrNull { it.first }
            ?.second
}
