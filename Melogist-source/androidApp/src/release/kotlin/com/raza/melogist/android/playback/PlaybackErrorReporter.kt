package com.raza.melogist.android.playback

import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.playback.PlaybackErrorContext
import com.raza.melogist.shared.playback.SentryPlaybackErrorReporter
import com.raza.melogist.shared.utils.isCrashReportingAvailable
import com.raza.melogist.shared.youtube.playback.PlaybackResource

internal object PlaybackErrorReporter {
    private var lastPlaybackBreadcrumbKey: String? = null

    fun setActivePlayback(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        if (!isCrashReportingAvailable()) return
        val breadcrumbKey = "${song.id}:${resource.clientName}:${resource.profileId}:${resource.itag}"
        val recordBreadcrumb = lastPlaybackBreadcrumbKey != breadcrumbKey
        lastPlaybackBreadcrumbKey = breadcrumbKey
        SentryPlaybackErrorReporter.setActivePlayback(song, resource, recordBreadcrumb)
    }

    fun clearActivePlayback() {
        lastPlaybackBreadcrumbKey = null
        if (!isCrashReportingAvailable()) return
        SentryPlaybackErrorReporter.clearActivePlayback()
    }

    fun report(
        error: Throwable,
        context: PlaybackErrorContext,
    ) {
        if (!isCrashReportingAvailable()) return
        SentryPlaybackErrorReporter.report(
            error,
            context,
            tags =
                buildMap {
                    context.sourceName?.let { put("playback.source", it) }
                    context.retryCount?.let { put("playback.retry_count", it.toString()) }
                },
        )
    }
}
