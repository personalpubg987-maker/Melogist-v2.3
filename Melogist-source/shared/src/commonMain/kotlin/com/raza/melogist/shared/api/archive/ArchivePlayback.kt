/*
 * Melogist (C) 2026 — Internet Archive (archive.org) source
 * Licensed under GPL-3.0
 */

package com.raza.melogist.shared.api.archive

import com.raza.melogist.shared.youtube.playback.PlaybackResource

/**
 * Builds a direct-stream [PlaybackResource] for Internet Archive song ids.
 *
 * Returns null for every non-archive id, so the resolver keeps using the normal
 * YouTube extraction path for everything else.
 */
fun archivePlaybackResource(videoId: String): PlaybackResource? {
    val parsed = InternetArchiveClient.parse(videoId) ?: return null
    val (identifier, fileName) = parsed
    val lower = fileName.lowercase()
    val mimeType =
        when {
            lower.endsWith(".ogg") || lower.endsWith(".oga") || lower.endsWith(".opus") -> "audio/ogg"
            lower.endsWith(".flac") -> "audio/flac"
            lower.endsWith(".m4a") || lower.endsWith(".mp4") || lower.endsWith(".aac") -> "audio/mp4"
            lower.endsWith(".wav") -> "audio/wav"
            else -> "audio/mpeg"
        }
    return PlaybackResource(
        videoId = videoId,
        url = InternetArchiveClient.download(identifier, fileName),
        headers = mapOf("User-Agent" to InternetArchiveClient.userAgent()),
        loudnessDb = null,
        expiresAt = null,
        mimeType = mimeType,
        clientName = "internet-archive",
        profileId = "archive-direct",
        requireBoundedRange = false,
        useRangeChunks = false,
        allowPlaybackTrackingFallback = true,
    )
}
