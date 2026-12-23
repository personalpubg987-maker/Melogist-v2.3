package com.raza.melogist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class HybridHttpTest {
    @Test fun cooldownIsScoped()= runTest {
        var calls=0
        val client=HttpClient(MockEngine { request ->
            calls++
            if(request.url.host=="a.invalid") respond("",HttpStatusCode.TooManyRequests,headersOf("Retry-After","3600")) else respond("[]")
        })
        try {
            val h=HybridHttp(client)
            repeat(20) { assertFailsWith<UpstreamFailure> { h.read("https://a.invalid","search",mapOf("q" to "$it")) } }
            repeat(10) { assertEquals("[]",h.read("https://b.invalid","search",emptyMap()).text) }
            assertEquals(2,calls)
        } finally { client.close() }
    }
    @Test fun validatorsAndNoStore()= runTest {
        var calls=0
        val client=HttpClient(MockEngine { request ->
            when(++calls) {
                1 -> respond("[]",headers=headersOf("Cache-Control" to listOf("no-cache"),"ETag" to listOf("xy")))
                2 -> { assertEquals("xy",request.headers["If-None-Match"]);respond("",HttpStatusCode.NotModified,headersOf("Cache-Control","no-store")) }
                else -> respond("[{}]")
            }
        })
        try {
            val h=HybridHttp(client)
            repeat(2) { assertEquals("[]",h.read("https://a.invalid","search",emptyMap()).text) }
            assertEquals("[{}]",h.read("https://a.invalid","search",emptyMap()).text)
            assertEquals(3,calls)
        } finally { client.close() }
    }
    @Test fun ambiguousCachingNeverReusesBodies() = runTest {
        for (headers in listOf(
            headersOf("Cache-Control" to listOf("max-age=600", "no-store")),
            headersOf("Cache-Control", "max-age=600, max-age=0"),
            headersOf("Cache-Control", "max-age=600broken"),
            headersOf("Cache-Control", "max-age=\"0\""),
            headersOf("Vary", "Accept-Language"),
            headersOf("Age", "999999999999999999999999"),
            headersOf("Age" to listOf("1", "5000")),
        )) {
            var calls = 0
            val client = HttpClient(MockEngine { respond("[${++calls}]", headers = headers) })
            try {
                val h = HybridHttp(client)
                assertEquals("[1]", h.read("https://a.invalid", "search", emptyMap()).text)
                assertEquals("[2]", h.read("https://a.invalid", "search", emptyMap()).text)
            } finally { client.close() }
        }
    }
    @Test fun rejectUnsolicitedNotModified() = runTest {
        var calls = 0
        val client = HttpClient(MockEngine {
            if (++calls == 1) respond("[]", headers = headersOf("Cache-Control", "max-age=0"))
            else respond("", HttpStatusCode.NotModified)
        })
        try {
            val http = HybridHttp(client)
            http.read("https://a.invalid", "query", emptyMap())
            assertFailsWith<IllegalStateException> { http.read("https://a.invalid", "query", emptyMap()) }
        } finally { client.close() }
    }

    @Test fun offsetsAreBounded() {
        val limits = listOf(Long.MIN_VALUE, -1L, 0L, 1L, Long.MAX_VALUE)
        for (start in limits) for (offset in limits.filter { it != 0L }) {
            val line = com.raza.melogist.shared.model.LyricsEntry(time = start, text = "a", endTime = start)
            val doc = com.raza.melogist.shared.model.MlxDocument(lines = listOf(line))
            val shifted = doc.withLrcOffset(offset).lines.single()
            assertTrue(shifted.time >= 0L)
            assertEquals(shifted.time, shifted.endTime)
            if (start == Long.MAX_VALUE && offset > 0L) assertEquals(Long.MAX_VALUE, shifted.time)
            if (start < 0L && offset < 0L) assertEquals(0L, shifted.time)
        }
    }
}
