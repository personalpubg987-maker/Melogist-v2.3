package com.raza.melogist.shared.api.musicbrainz

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MusicBrainzLookupTest {
    @Test fun extractsCandidateAndDoesNotRequireOptionalFields() {
        val result = MusicBrainzLookup.parse("""{"recordings":[{"id":"12345678-1234-1234-1234-123456789abc","title":"Song","artist-credit":[{"name":"Artist"}],"first-release-date":"2022-04-01","isrcs":["USABC1234567"]}]}""")
        assertEquals(1, result.size)
        assertEquals("Artist", result[0].artists)
        assertEquals("2022-04-01", result[0].date)
        assertEquals(listOf("USABC1234567"), result[0].isrcs)
    }
    @Test fun skipsInvalidRecords() {
        assertTrue(MusicBrainzLookup.parse("""{"recordings":[{}, {"id":"not-an-id","title":"Bad"}]}""").isEmpty())
        assertTrue(MusicBrainzLookup.parse("{} ").isEmpty())
    }
}
