package com.raza.melogist.shared.settings

import com.raza.melogist.shared.api.artwork.CanvasContentSource
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsDefaultsTest {
    @Test
    fun screenshotPlayerAndArtworkDefaultsRemainEditable() {
        val settings = Settings(MapSettings())

        assertEquals(PlayerType.MODERN, settings.playerType)
        assertFalse(settings.playerActionsAtBottom)
        assertEquals(PlayerThumbnailStyle.FULLSCREEN, settings.playerThumbnailStyle)
        assertFalse(settings.useRoundedRectPlayButton)
        assertFalse(settings.immersivePlayer)
        assertTrue(settings.showPlayerCastButton)
        assertTrue(settings.musicVideoPlaybackEnabled)
        assertTrue(settings.showPlayerVideoButton)
        assertEquals(MusicVideoQuality.AUTO, settings.musicVideoQuality)
        assertEquals(PlayerBackgroundStyle.ANIMATED_GRADIENT, settings.playerBackgroundStyle)
        assertEquals(SliderStyle.DEFAULT, settings.sliderStyle)
        assertEquals(5f, settings.sliderTrackThicknessDp)

        assertEquals("AUTO", settings.audioQuality)
        assertEquals(10, settings.seekDurationSeconds)
        assertTrue(settings.sponsorBlockEnabled)
        assertTrue(settings.skipSilence)
        assertFalse(settings.skipSilenceInstant)
        assertFalse(settings.autoSkipNextOnError)
        assertFalse(settings.keepPausedOnSongChange)
        assertFalse(settings.varispeed)

        assertTrue(settings.playerCanvasEnabled)
        assertTrue(settings.enableAnimatedCovers)
        assertTrue(settings.disableAnimatedArtworkOnMobileData)
        assertEquals(AnimatedCoverResolution.HIGH_1080, settings.animatedCoverResolution)
        assertEquals(
            "APPLE_MUSIC,YOUTUBE_MUSIC_VIDEO,SPOTIFY_CANVAS",
            settings.canvasContentOrder,
        )
        assertEquals(CanvasContentSource.entries.toSet(), CanvasContentSource.parseEnabled(settings.canvasEnabledSources))
        assertEquals(MusicVideoQuality.P2160, settings.youtubeCanvasQuality)
        assertEquals(YouTubeCanvasMode.FULL_VIDEO, settings.youtubeCanvasMode)
        assertTrue(settings.enableAppleMusicArtistImages)
        assertTrue(settings.enableAppleMusicArtistVideos)
        assertEquals(AnimatedCoverResolution.HIGH_1080, settings.appleMusicArtistVideoResolution)

        settings.sponsorBlockEnabled = false
        assertFalse(settings.sponsorBlockEnabled)
        settings.playerCanvasEnabled = false
        assertFalse(settings.playerCanvasEnabled)
        settings.youtubeCanvasMode = YouTubeCanvasMode.SHORT_CLIPS
        assertEquals(YouTubeCanvasMode.SHORT_CLIPS, settings.youtubeCanvasMode)
    }
}
