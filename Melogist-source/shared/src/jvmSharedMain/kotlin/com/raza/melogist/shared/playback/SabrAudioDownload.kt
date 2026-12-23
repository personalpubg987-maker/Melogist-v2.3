package com.raza.melogist.shared.playback

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrChunk
import com.metrolist.innertubex.sabr.SabrFailureKind
import com.metrolist.innertubex.sabr.SabrProtocolException
import com.raza.melogist.shared.settings.Settings
import com.raza.melogist.shared.state.GlobalYouTube
import com.raza.melogist.shared.state.GlobalYouTubeRepository
import com.raza.melogist.shared.youtube.logging.MelogistInnerTubeLogger
import com.raza.melogist.shared.youtube.playback.PlaybackResource
import com.raza.melogist.shared.youtube.playback.sabrAudioPlaybackChunks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@OptIn(ExperimentalSabrApi::class)
suspend fun downloadSabrAudio(
    resource: PlaybackResource,
    destination: File,
    awaitReady: suspend () -> Unit = {},
    onProgress: (Long, Long?) -> Unit = { _, _ -> },
    maxBytes: Long = 512L * 1024 * 1024,
    audioQuality: AudioQuality? = null,
) {
    val bootstrap = requireNotNull(resource.sabrBootstrap)
    val quality =
        audioQuality
            ?: runCatching { AudioQuality.valueOf(Settings.shared.audioQuality) }.getOrDefault(AudioQuality.AUTO)
    val chunks =
        renewingSabrDownload(
            resource,
            openStream = { current, positionMs ->
                sabrAudioPlaybackChunks(
                    httpClient = GlobalYouTube.client,
                    bootstrap = checkNotNull(current.sabrBootstrap),
                    playbackPositionMs = null,
                    initialPlayerTimeMs = positionMs,
                    tokenSupplier = current.sabrTokenSupplier,
                    logger = MelogistInnerTubeLogger,
                    onAttestationPending = current.onSabrAttestationPending,
                )
            },
            renew = { current ->
                val resolver =
                    GlobalYouTubeRepository.streamResolver
                        ?: throw IncompleteAudioDownloadException("SABR download renewal is unavailable")
                resolver.resolveRemote(
                    current.videoId,
                    ContentHints(
                        wantVideo = false,
                        sabrFirst = true,
                        playbackClientOverrideId = current.profileId.removeSuffix("__nopo").removeSuffix("__po"),
                    ).withStreamCapabilities(allowHls = false, allowSabr = true, allowBoundedRange = true),
                    quality,
                    refresh = true,
                )
            },
        )
    writeSabrAudio(
        chunks = chunks,
        destination = destination,
        contentLength = bootstrap.contentLengthBytes ?: resource.contentLengthBytes,
        expectedDurationMs = bootstrap.durationMs,
        awaitReady = awaitReady,
        onProgress = onProgress,
        maxBytes = maxBytes,
    )
}

internal suspend fun writeSabrAudio(
    chunks: Flow<SabrChunk>,
    destination: File,
    contentLength: Long?,
    expectedDurationMs: Long? = null,
    awaitReady: suspend () -> Unit = {},
    onProgress: (Long, Long?) -> Unit = { _, _ -> },
    maxBytes: Long = 512L * 1024 * 1024,
    expectedDurationMs: Long? = null,
) {
    try {
        withContext(Dispatchers.IO) {
            destination.outputStream().buffered().use { output ->
                collectSabrAudio(
                    chunks = chunks,
                    contentLength = contentLength,
                    maxBytes = maxBytes,
                    expectedDurationMs = expectedDurationMs,
                    awaitReady = awaitReady,
                    onProgress = onProgress,
                ) { _, bytes, length ->
                    if (destination.absoluteFile.parentFile!!.usableSpace <= length + 16L * 1024 * 1024) {
                        throw IOException("Insufficient space for audio download")
                    }
                    output.write(bytes, 0, length)
                }
            }
        }
    } catch (error: Throwable) {
        destination.delete()
        throw error
    }
}
