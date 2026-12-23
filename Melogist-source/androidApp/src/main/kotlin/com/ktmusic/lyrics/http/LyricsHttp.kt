package com.ktmusic.lyrics.http

import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.isSuccess
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.io.IOException

class RateLimitedException(val host: String, val retryAfterSec: Long) :
    IOException("429 from $host, retry after ${retryAfterSec}s")

class HttpStatusException(val status: Int, val host: String) : IOException("HTTP $status from $host")

/** Thin wrapper over your app's Ktor client: identification, timeouts, 404 = "not found", 429 = back off. */
class LyricsHttp(
    private val client: HttpClient,
    private val userAgent: String,
    private val timeoutMs: Long = 8_000,
) {
    /** Body text, or null if the status is in [missing] (the source simply doesn't have the song). */
    suspend fun get(
        url: String,
        vararg params: Pair<String, Any?>,
        headers: Map<String, String> = emptyMap(),
        missing: Set<Int> = setOf(404),
    ): String? = run(missing) {
        client.get(url) {
            common(headers)
            params.forEach { (key, value) -> parameter(key, value) }
        }
    }

    suspend fun getJson(
        url: String,
        vararg params: Pair<String, Any?>,
        headers: Map<String, String> = emptyMap(),
        missing: Set<Int> = setOf(404),
    ): JsonElement? = get(url, *params, headers = headers, missing = missing)?.let { Json.parseToJsonElement(it) }

    suspend fun postForm(url: String, form: Parameters, headers: Map<String, String> = emptyMap()): JsonElement? =
        run(setOf(404)) {
            client.post(url) {
                common(headers)
                setBody(FormDataContent(form))
            }
        }?.let { Json.parseToJsonElement(it) }

    private fun HttpRequestBuilder.common(headers: Map<String, String>) {
        expectSuccess = false
        headers.forEach { (key, value) -> header(key, value) }
        // Per-request headers win (youtube.com / genius.com want a browser identity);
        // everyone else gets the app's identifying User-Agent.
        if (headers.keys.none { it.equals(HttpHeaders.UserAgent, ignoreCase = true) }) {
            header(HttpHeaders.UserAgent, userAgent)
        }
    }

    private class Body(val text: String?)

    private suspend fun run(missing: Set<Int>, request: suspend () -> HttpResponse): String? {
        val body = withTimeoutOrNull(timeoutMs) {
            val response = request()
            val host = response.request.url.host
            val status = response.status.value
            when {
                status in missing -> Body(null)
                status == 429 -> throw RateLimitedException(host, response.headers[HttpHeaders.RetryAfter]?.toLongOrNull() ?: 60)
                !response.status.isSuccess() -> throw HttpStatusException(status, host)
                else -> Body(response.bodyAsText())
            }
        } ?: throw IOException("Timed out after ${timeoutMs}ms")
        return body.text
    }
}
