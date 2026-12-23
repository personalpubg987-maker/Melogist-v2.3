package com.raza.melogist.shared.api.lyrics

import com.raza.melogist.shared.settings.PerformancePolicy as OptPolicy
import com.raza.melogist.shared.api.parseRetryAfter
import com.raza.melogist.shared.network.readTextLimited
import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

// Set only to a trusted, authorized deployment. Neither credentials nor third-party proxies are bundled.
internal const val OWN_CATALOGUE = ""
internal data class Page(val text:String?,val allowRoom:Boolean=false,val etag:String?=null,val modified:String?=null,val fresh:Long=0)
internal class HybridHttp(private val client:HttpClient) {
    private val gate = LyricsGate<Page>()
    private var lastPublic = 0L
    private val pages = linkedMapOf<String,Page>()
    private val mutex = Mutex()
    private fun now() = Clock.System.now().toEpochMilliseconds()
    suspend fun read(base:String,path:String,args:Map<String,String>):Page {
        val key = (listOf(base,path)+args.toSortedEntries()).joinToString("") { "${it.length}:$it" }
        val prior = mutex.withLock { pages.remove(key)?.also { pages[key]=it } }
        if (OptPolicy.enabled(OptPolicy.fresh) && prior!=null && prior.fresh>now()) return prior
        return gate.run(base,key) {
            val old = mutex.withLock { pages[key] }
            if (OptPolicy.enabled(OptPolicy.fresh) && old!=null && old.fresh>now()) return@run old
            if (base=="https://lrclib.net/api") {
                delay((lastPublic+400L-now()).coerceIn(0L,400L))
                lastPublic=now()
            }
            val conditional = OptPolicy.enabled(OptPolicy.validators) &&
                (old?.etag != null || old?.modified != null)
            val r = client.prepareGet("$base/$path") {
                expectSuccess=false
                expectMissingLyrics()
                header("User-Agent","Melogist v2.3 (https://github.com/gtav527724-sys/Melogist)")
                if (conditional) {
                    old?.etag?.let { header("If-None-Match",it) }
                    old?.modified?.let { header("If-Modified-Since",it) }
                }
                args.forEach { (k,v) -> parameter(k,v) }
            }.readTextLimited(1024*1024)
            val code = r.status.value
            val body = when(code) {
                304 -> {
                    check(conditional) { "Unexpected unvalidated response" }
                    checkNotNull(old).text
                }
                404,204 -> null
                200 -> checkNotNull(r.body).trim().also { require(it.startsWith('{') || it.startsWith('[')) }
                else -> throw UpstreamFailure(code,parseRetryAfter(r.headers["Retry-After"]) ?: 0L)
            }
            val cc = r.headers.getAll("Cache-Control").orEmpty().joinToString(",").lowercase()
            val noStore = "no-store" in cc || r.headers.getAll("Vary").orEmpty().any { it.isNotBlank() }
            val mustCheck = "no-cache" in cc || "must-revalidate" in cc
            val ageHeaders = r.headers.getAll("Age").orEmpty()
            val age = if (ageHeaders.isEmpty()) 0L else ageHeaders.singleOrNull()?.trim()?.toLongOrNull()?.takeIf { it >= 0L } ?: 3600L
            val ages = cc.split(',').map { it.trim() }.filter { it.substringBefore('=').trim() == "max-age" }
            val max = if (ages.isEmpty()) null else ages.singleOrNull()?.substringAfter('=', "")?.trim()?.removeSurrounding("\"")?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val ttl = if (mustCheck || (code==304 && max==null)) 0 else ((max ?: if (body==null) 120L else 600L).coerceAtMost(3600)-age).coerceAtLeast(0)
            val persist = !noStore && !mustCheck && max==null && base==OWN_CATALOGUE && r.headers["X-Lyrics-Offline"]=="allowed"
            val page = Page(body,persist,r.headers["ETag"] ?: old?.etag.takeIf { code==304 },r.headers["Last-Modified"] ?: old?.modified.takeIf { code==304 },now()+ttl*1000)
            mutex.withLock {
                pages.remove(key)
                if (OptPolicy.active(OptPolicy.expired)) {
                    val at = now()
                    pages.entries.removeAll { (_, p) -> p.fresh <= at && p.etag == null && p.modified == null }
                }
                if (!noStore && (body?.length ?: 0)<=128*1024) pages[key]=page
                while (pages.size>OptPolicy.pageLimit(OptPolicy.readFlags?.invoke() ?: OptPolicy.defaults, OptPolicy.lowRam)) pages.remove(pages.keys.first())
            }
            page
        }
    }
    private fun Map<String,String>.toSortedEntries() = keys.sorted().flatMap { listOf(it,getValue(it)) }
}
