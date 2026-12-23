package com.raza.melogist.shared.api.lyrics

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*
import kotlin.math.abs
import kotlin.random.Random
import kotlin.time.Clock

internal object Recording {
    private val noise = Regex("""(?i)\b(?:official (?:music video|audio|lyrics|video)|lyrics? video|lyrical video|full (?:video|audio)|visualizer|latest (?:punjabi|hindi) song|hd|[48]k)\b""")
    private val versions = Regex("""\b(?:remix|live|cover|acoustic|slowed|reverb|sped up|nightcore|mashup|instrumental|extended|radio edit|remastered|unplugged)\b""")
    private val split = Regex("""(?i)\s+(?:feat\.?|ft\.?|featuring|with|x|and)\s+|[,;&×/]""")
    private val punctuation = Regex("""[^\p{L}\p{M}\p{N}]+""")
    private fun norm(s: String) = punctuation.replace(s.lowercase(), " ").trim()
    fun clean(s: String) = noise.replace(s," ").replace(Regex("""\(\s*\)|\[\s*]""")," ").trim(' ','-','|','–','—').ifBlank { s }
    fun artists(s: String) = s.replace(Regex("(?i)\\s*[-–—]\\s*topic$"), "").split(split).map(::norm).filter(String::isNotBlank)
    fun score(title:String, artist:String, album:String?, duration:Long?, other:String, by:String, record:String?, seconds:Double):Int {
        val a = norm(clean(title)); val b = norm(clean(other))
        if (a.isEmpty() || b.isEmpty() || !seconds.isFinite() || seconds < 0) return -1
        if (versions.findAll(a).map { it.value }.toSet() != versions.findAll(b).map { it.value }.toSet()) return -1
        val same = a == b
        if (!same && a.substringBefore(" feat ").substringBefore(" ft ") != b.substringBefore(" feat ").substringBefore(" ft ")) return -1
        val artists = artists(artist); val others = artists(by)
        val main = artists.firstOrNull() ?: return -1
        if (main !in others && norm(artist) != norm(by)) return -1
        val albumMatch = !album.isNullOrBlank() && norm(album) == norm(record.orEmpty())
        val delta = duration?.takeIf { it > 0 }?.let { abs(it - seconds*1000) }
        val time = when {
            delta == null -> if (same && main == others.firstOrNull()) 12 else return -1
            delta <= 1000 -> 25
            delta <= 2000 -> 22
            delta <= 5000 && same && albumMatch -> 14
            else -> return -1
        }
        return (if (same) 35 else 31) + (if (main == others.firstOrNull()) 25 else 20) + time + (if (albumMatch) 10 else 0) + 5
    }
}

internal object Discovery {
    private val hours = listOf(6,24,72,168,336,720)
    fun stamp(key:String, previous:String?, now:Long): Pair<String,Long> {
        val n = if (previous?.startsWith("$key\n") == true) (previous.substringAfterLast(':').toIntOrNull() ?: 0).coerceIn(0,5) else 0
        return "$key\n$now:${n+1}" to (now + hours[n]*3600000L)
    }
    fun valid(key:String, saved:String?, until:Long?, now:Long): Boolean =
        saved?.substringBefore('\n') == key && until != null && now < until && until-now <= 720*3600000L &&
            (saved.substringAfter('\n',"").substringBefore(':').toLongOrNull() ?: now) <= now
}

internal class UpstreamFailure(val code:Int,val afterMs:Long=0):Exception()
internal data class Health(val ok:Long=0,val errors:Long=0,val limited:Long=0,val until:Long=0,val streak:Int=0,val totalMs:Long=0)

/** One flight per request. A cancelled owner releases its slot; surviving waiters can elect a new owner. */
internal class LyricsGate<T>(private val now:()->Long = { Clock.System.now().toEpochMilliseconds() }) {
    private val lock = Mutex()
    private val active = mutableMapOf<Pair<String,String>,CompletableDeferred<T>>()
    private val lanes = mutableMapOf<String,Mutex>()
    private val stats = mutableMapOf<String,Health>()
    private val pool = Semaphore(3)
    suspend fun health(source:String) = lock.withLock { stats[source] ?: Health() }
    suspend fun run(source:String,key:String,block:suspend ()->T):T {
        val id = source to key
        while (true) {
            currentCoroutineContext().ensureActive()
            val mine = CompletableDeferred<T>()
            val existing = lock.withLock { active.getOrPut(id) { mine } }
            if (existing !== mine) {
                try { return existing.await() } catch (e:CancellationException) { currentCoroutineContext().ensureActive(); continue }
            }
            try {
                val lane = lock.withLock { lanes.getOrPut(source) { Mutex() } }
                val value = lane.withLock {
                    val h = health(source)
                    if (now() < h.until) throw UpstreamFailure(429,h.until-now())
                    pool.withPermit {
                        val start = now()
                        try {
                            val result = withContext(Dispatchers.Default) { withTimeoutOrNull(7000L) { Pair(block(),Unit) } } ?: throw UpstreamFailure(408)
                            lock.withLock { stats[source]=h.copy(ok=h.ok+1,until=0,streak=0,totalMs=h.totalMs+(now()-start).coerceAtLeast(0)) }
                            result.first
                        } catch (e:CancellationException) { throw e }
                        catch (e:Exception) {
                            val f = e as? UpstreamFailure
                            val backoff = when (f?.code) {
                                401,403 -> 3600000L
                                429 -> 60000L
                                400 -> 0L
                                else -> (2000L shl h.streak.coerceAtMost(8)) + Random.nextLong(1000)
                            }
                            val delay = maxOf(backoff,f?.afterMs ?: 0L)
                            val t = now()
                            lock.withLock { stats[source]=h.copy(errors=h.errors+1,limited=h.limited+(if(f?.code==429) 1 else 0),until=t+minOf(delay,Long.MAX_VALUE-t),streak=h.streak+1) }
                            throw e
                        }
                    }
                }
                mine.complete(value)
                return value
            } catch (e:Throwable) {
                withContext(NonCancellable) { lock.withLock { active.remove(id) } }
                mine.completeExceptionally(e)
                throw e
            } finally {
                withContext(NonCancellable) { lock.withLock { if (active[id] === mine) active.remove(id) } }
            }
        }
    }
}
