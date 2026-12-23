package com.raza.melogist.desktop.playback

import com.raza.melogist.desktop.utils.SentryManager
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.playback.PlaybackErrorContext
import com.raza.melogist.shared.playback.PlaybackFailure
import com.raza.melogist.shared.playback.SentryPlaybackErrorReporter
import com.raza.melogist.shared.utils.redactDiagnosticText
import com.raza.melogist.shared.youtube.playback.PlaybackResource
import com.raza.melogist.shared.youtube.playback.toPlaybackLogDetails

internal object PlaybackErrorReporter {
    fun setActivePlayback(
        song: SongItem,
        resource: PlaybackResource?,
    ) {
        if (!SentryManager.isEnabled) return
        SentryPlaybackErrorReporter.setActivePlayback(song, resource)
    }

    fun clearActivePlayback() {
        if (!SentryManager.isEnabled) return
        SentryPlaybackErrorReporter.clearActivePlayback()
    }

    fun report(
        error: Throwable,
        context: PlaybackErrorContext,
    ) {
        if (!SentryManager.isEnabled) return
        capture(error, context)
    }

    fun report(
        failure: PlaybackFailure,
        context: PlaybackErrorContext,
    ) {
        if (!SentryManager.isEnabled || !failure.isReportable) return
        capture(
            error = failure.cause ?: DesktopPlaybackException(failure.message),
            context =
                context.copy(
                    sourceName = failure.sourceName ?: context.sourceName,
                    code = failure.code ?: context.code,
                ),
            failure = failure,
        )
    }

    private fun capture(
        error: Throwable,
        context: PlaybackErrorContext,
        failure: PlaybackFailure? = null,
    ) {
        SentryPlaybackErrorReporter.report(
            error,
            context,
            extras =
                buildMap {
                    error.message?.let { put("playback.failure_detail", redactDiagnosticText(it)) }
                    failure?.toPlaybackLogDetails()?.forEach { (key, value) -> put("playback.$key", value) }
                    context.sourceName?.let { put("playback.source", it) }
                    context.retryCount?.let { put("playback.retry_count", it.toString()) }
                },
        )
    }
}

private class DesktopPlaybackException(
    message: String,
) : IllegalStateException(message)
