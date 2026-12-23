package com.raza.melogist.android.playback

import com.metrolist.innertubex.extraction.ContentHints
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class DownloadTransportPolicyTest {
    @Test
    fun directDownloadDoesNotEnableSabrUntilTheRefreshedFallback() {
        val direct = ContentHints(wantVideo = true).forAudioDownload()
        assertFalse(direct.wantVideo)
        assertFalse(direct.allowHls)
        assertFalse(direct.allowSabr)
        assertTrue(direct.allowBoundedRange)
        assertFalse(direct.allowProgressive)

        val fallback = ContentHints(wantVideo = true).forAudioDownload(preferSabr = true)
        assertTrue(fallback.sabrFirst)
        assertTrue(fallback.allowSabr)
        assertFalse(fallback.allowHls)
        assertTrue(fallback.allowBoundedRange)
    }

    @Test
    fun incompleteDirectTransferGetsOneRefreshedSabrCapableAttempt() =
        runBlocking {
            val resolutions = mutableListOf<Boolean>()
            val downloads = mutableListOf<String>()

            downloadWithResourceRefresh(
                resolve = { refresh ->
                    resolutions += refresh
                    if (refresh) "sabr-resource" else "direct-resource"
                },
                download = { resource ->
                    downloads += resource
                    if (resource == "direct-resource") {
                        throw DownloadTransferException(IOException("incomplete direct audio"))
                    }
                },
            )

            assertEquals(listOf(false, true), resolutions)
            assertEquals(listOf("direct-resource", "sabr-resource"), downloads)
        }
}
