package com.raza.melogist.shared.api.lyrics

import com.raza.melogist.shared.model.LyricsProvider
import com.raza.melogist.shared.model.LyricsWithProvider

/**
 * The multi-source lyrics engine, asked after the saved lyrics and before [LyricsClient].
 * Installed once by the application before Koin starts; null on platforms without it.
 */
interface LyricsEngineBridge {
    fun supports(provider: LyricsProvider): Boolean

    /** The best lyrics among [order], or null. Failures are never thrown: a source that cannot answer counts as a miss. */
    suspend fun lyricsFor(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long?,
        videoId: String?,
        order: List<LyricsProvider>,
    ): LyricsWithProvider?

    /** Call when the network returns, so sources that failed while offline are asked again. */
    fun resetCooldowns()

    companion object {
        var current: LyricsEngineBridge? = null
    }
}
