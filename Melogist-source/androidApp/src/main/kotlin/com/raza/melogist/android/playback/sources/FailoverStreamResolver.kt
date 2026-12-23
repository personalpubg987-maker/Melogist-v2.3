package com.raza.melogist.android.playback.sources

import com.ktmusic.lyrics.TrackQuery
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.raza.melogist.android.APP_USER_AGENT
import com.raza.melogist.android.BuildConfig
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.model.isLive
import com.raza.melogist.shared.model.isPodcast
import com.raza.melogist.shared.model.isVideoSong
import com.raza.melogist.shared.network.QuietHttpFailures
import com.raza.melogist.shared.network.createHttpClient
import com.raza.melogist.shared.network.sharedOkHttpClient
import com.raza.melogist.shared.playback.PlaybackFailureCategory
import com.raza.melogist.shared.youtube.playback.PlaybackNetworkStateStore
import com.raza.melogist.shared.youtube.playback.PlaybackResource
import com.raza.melogist.shared.youtube.playback.StreamResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.time.Instant

private const val PROFILE_PREFIX = "alternate-"

/** Audio or video from another service than the song's own: never saved as the song and never counted as YouTube's failure. */
internal val PlaybackResource.alternateSourceId: String?
    get() = profileId.takeIf { it.startsWith(PROFILE_PREFIX) }?.removePrefix(PROFILE_PREFIX)

/**
 * Keeps songs playing when YouTube cannot serve them. YouTube always goes first and wins whenever it answers in time;
 * the other services are asked only when it fails or is still silent after [HEAD_START_MS].
 */
internal class FailoverStreamResolver(
    private val delegate: StreamResolver,
) : StreamResolver by delegate {
    private val http by lazy { SourceHttp(createHttpClient(), sharedOkHttpClient, APP_USER_AGENT) }
    private val audio by lazy { AudioEngine(audioSources(http, BuildConfig.JAMENDO_CLIENT_ID), ::log) }
    private val video by lazy { AudioEngine(videoSources(http), ::log) }

    override suspend fun resolve(
        videoId: String,
        hints: ContentHints,
        audioQuality: AudioQuality,
        sourceSong: SongItem?,
    ): PlaybackResource =
        withFailover(videoId, hints, sourceSong, HEAD_START_MS) { delegate.resolve(videoId, hints, audioQuality, sourceSong) }

    override suspend fun resolveRemote(
        videoId: String,
        hints: ContentHints,
        audioQuality: AudioQuality,
        sourceSong: SongItem?,
        refresh: Boolean,
        excludedProfiles: Set<String>,
    ): PlaybackResource =
        withFailover(videoId, hints, sourceSong, if (refresh) RECOVERY_HEAD_START_MS else HEAD_START_MS) {
            delegate.resolveRemote(videoId, hints, audioQuality, sourceSong, refresh, excludedProfiles)
        }

    override suspend fun prewarm() {
        delegate.prewarm()
        withContext(Dispatchers.IO + QuietHttpFailures) {
            // Opens the connections the first failover would otherwise wait for.
            listOf("https://www.jiosaavn.com/robots.txt", "https://music.163.com/robots.txt")
                .map { url -> launch { runCatching { http.redirectOf(url) } } }
                .joinAll()
        }
    }

    override suspend fun reportPlaybackFailure(
        videoId: String,
        clientName: String?,
        responseCode: Int?,
        profileId: String?,
        hints: ContentHints,
        category: PlaybackFailureCategory,
    ) {
        if (profileId?.startsWith(PROFILE_PREFIX) == true) return
        delegate.reportPlaybackFailure(videoId, clientName, responseCode, profileId, hints, category)
    }

    override suspend fun reportPlaybackSuccess(
        profileId: String?,
        hints: ContentHints,
    ) {
        if (profileId?.startsWith(PROFILE_PREFIX) == true) return
        delegate.reportPlaybackSuccess(profileId, hints)
    }

    /** [song] from another service, for a stream that failed while playing. */
    suspend fun alternateAudio(song: SongItem): PlaybackResource? {
        if (!song.hasAlternates()) return null
        val query = song.toAudioQuery()
        val handle = onIo { audio.resolve(query) }
        log("audio for ${song.id} from ${handle?.sourceId ?: "nowhere"}")
        return handle?.toResource(song)
    }

    suspend fun alternateVideo(song: SongItem): PlaybackResource? {
        if (!song.hasAlternates()) return null
        val query = song.toQuery()
        return onIo { video.resolve(query) }?.let { handle ->
            handle.toResource(song).copy(
                videoUrl = handle.url,
                videoMimeType = handle.mimeType,
                videoHeight = handle.height,
                videoWidth = handle.height?.let { it * 16 / 9 },
            )
        }
    }

    /** [resource] did not play, so its service is not asked for [song] again for a while. */
    fun reject(
        song: SongItem,
        resource: PlaybackResource?,
    ) {
        val sourceId = resource?.alternateSourceId ?: return
        if (resource.hasVideo) video.reject(song.toQuery(), sourceId) else audio.reject(song.toAudioQuery(), sourceId)
    }

    private suspend fun withFailover(
        videoId: String,
        hints: ContentHints,
        song: SongItem?,
        headStartMs: Long,
        regular: suspend () -> PlaybackResource,
    ): PlaybackResource {
        if (song == null || song.id != videoId || !song.hasAlternates() || hints.wantVideo || hints.isLive == true ||
            hints.isUploaded == true || hints.playbackClientOverrideId != null
        ) {
            return regular()
        }
        return supervisorScope {
            val youtube = async { regular() }
            val alternate =
                async {
                    withTimeoutOrNull(headStartMs) { youtube.join() }
                    alternateAudio(song)
                }
            try {
                select {
                    youtube.onJoin { if (youtube.isCancelled) alternate.await() ?: youtube.await() else youtube.await() }
                    alternate.onAwait { it ?: youtube.await() }
                }
            } finally {
                youtube.cancel()
                alternate.cancel()
            }
        }
    }

    private fun log(message: String) = Timber.tag("Failover").d(message)

    private suspend fun <T> onIo(block: suspend () -> T): T = withContext(Dispatchers.IO + QuietHttpFailures) { block() }

    private fun SongItem.hasAlternates() =
        PlaybackNetworkStateStore.current.connected && !isLocal && !isUploaded && !isPodcast && !isLive &&
            !id.startsWith("local_") && !id.startsWith("ia:") && artists.isNotEmpty()

    private fun SongItem.toQuery() =
        TrackQuery(
            title = title,
            artist = artists.joinToString { it.name },
            album = album?.name,
            durationSec = duration?.takeIf { it > 0 }?.toInt(),
            videoId = id,
        )

    /** A music video often has an intro the song has not, so its length says nothing about the song's. */
    private fun SongItem.toAudioQuery() = if (isVideoSong) toQuery().copy(durationSec = null) else toQuery()

    private fun StreamHandle.toResource(song: SongItem) =
        PlaybackResource(
            videoId = song.id,
            url = url,
            headers = mapOf("User-Agent" to APP_USER_AGENT) + headers,
            loudnessDb = null,
            expiresAt = expiresAtMs.takeIf { it > 0 }?.let(Instant::fromEpochMilliseconds),
            mimeType = mimeType,
            bitrate = qualityKbps?.times(1_000),
            clientName = sourceId,
            profileId = PROFILE_PREFIX + sourceId,
            requireBoundedRange = false,
            allowPlaybackTrackingFallback = true,
        )

    private companion object {
        const val HEAD_START_MS = 1_500L
        const val RECOVERY_HEAD_START_MS = 800L
    }
}
