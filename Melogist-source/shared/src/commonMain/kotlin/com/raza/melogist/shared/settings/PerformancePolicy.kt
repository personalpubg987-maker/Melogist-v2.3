package com.raza.melogist.shared.settings

import com.raza.melogist.shared.settings.Extra
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Bit assignments are persisted; never renumber or reuse them. */
object PerformancePolicy {
    const val colors = 1
    const val preload = 2
    const val scroll = 4
    const val ram = 8
    const val lists = 16
    const val battery = 32
    const val thermal = 64
    const val metered = 128
    const val lyrics = 256
    const val queue = 512
    const val dedup = 1024
    const val schedule = 2048
    const val defer = 4096
    const val shelves = 8192
    const val outlines = 16384
    const val brushes = 32768
    const val pressure = 65536
    const val coalesce = 131072
    const val cores = 262144
    const val small = 524288
    const val screen = 1048576
    const val media = 2097152
    const val fresh = 4194304
    const val counts = 8388608
    const val canvas = 16777216
    const val validators = 33554432
    const val budget = 67108864
    const val space = 134217728
    const val context = 268435456
    const val times = 536870912
    const val word = 1073741824
    // Installed once by the Android application. Shared tests and other targets keep the original policies.
    const val home = 2147483648L
    const val settle = 4294967296L
    const val glyph = 8589934592L
    const val hz = 17179869184L
    const val widgets = 34359738368L
    const val sized = 68719476736L
    const val repair = 137438953472L
    const val canonical = 274877906944L
    const val expired = 549755813888L
    const val merge = 1099511627776L
    const val priority = 2199023255552L
    const val saver = 4398046511104L
    const val batch = 8796093022208L
    const val batteryLow = 17592186044416L
    const val charge = 35184372088832L
    const val refresh = 70368744177664L
    const val bursts = 140737488355328L
    const val bytes = 281474976710656L
    const val next = 562949953421312L
    const val seek = 1125899906842624L
    const val direct = 2251799813685248L
    const val retry = 4503599627370496L
    const val artist = 9007199254740992L
    const val photo = 18014398509481984L
    const val mem = 36028797018963968L
    const val disk = 72057594037927936L
    const val preview = 144115188075855872L
    const val prune = 288230376151711744L
    const val increment = 576460752303423488L
    const val prefetch = 1152921504606846976L
    const val normalize = 2305843009213693952L
    const val integrity = 4611686018427387904L
    // Every currently assigned high bit is enabled for a fresh install. Low bits are covered by defaults below.
    const val extraDefaults = home or settle or glyph or hz or widgets or sized or repair or canonical or expired or merge or priority or saver or batch or batteryLow or charge or refresh or bursts or bytes or next or seek or direct or retry or artist or photo or mem or disk or preview or prune or increment or prefetch or normalize or integrity
    val recommended: Long get() = defaults.toLong() or extraDefaults
    var profile: (() -> Long)? = null
    fun active(bit: Long) = ((profile?.invoke() ?: recommended) and bit) != 0L
    // A saved V2 profile always wins. With no V2 value, migrate the legacy low bits and enable all new high bits.
    fun restoreLegacy(old: Int, saved: Long) = if (saved >= 0L) saved else (old and Int.MAX_VALUE).toLong() or extraDefaults
    fun eligible(hasThermal: Boolean) = Long.MAX_VALUE and (if (hasThermal) -1L else thermal.toLong().inv())
    fun change(value: Long, bit: Long, on: Boolean) = if (on) value or bit else value and bit.inv()
    fun complete(value: Long, bits: Long) = value and bits == bits
    fun partial(value: Long, bits: Long) = value and bits != 0L && !complete(value,bits)
    fun bufferTarget(video: Boolean, original: Int, low: Boolean, adaptive: Boolean) =
        if (!video && low && adaptive) minOf(original,12 * 1024 * 1024) else original
    fun artworkCap(count: Int, rate: Float, highRefresh: Boolean, conserve: Boolean, charging: Boolean, percent: Int): Int = when {
        conserve && !charging && percent in 0..14 -> 0
        highRefresh && rate > 90f -> minOf(count,4)
        else -> count
    }
    var readFlags: (() -> Int)? = null
    var lowRam = false
    fun enabled(bit: Int) = (readFlags?.invoke() ?: defaults) and bit != 0
    fun pageLimit(mask: Int, low: Boolean) = if (low && mask and budget != 0) 8 else 24
    fun paletteLimit(mask: Int, low: Boolean) = if (low && mask and small != 0) 8 else 32
    fun queueLimit(mask: Int, processors: Int) = if (processors in 1..4 && mask and cores != 0) 1 else parallelism(mask)
    var processors = 8
    const val queueBits = queue or dedup or schedule
    fun queueUrls(mask: Int, urls: List<String>): List<String> = when {
        mask and queue == 0 -> emptyList()
        mask and dedup != 0 -> urls.distinct()
        else -> urls
    }
    fun parallelism(mask: Int) = if (mask and schedule != 0) 2 else 5
    // Bits 0..30 are exactly the 31 currently assigned low-bit switches; fresh installs start with all of them ON.
    const val defaults = Int.MAX_VALUE
    fun supported(hasThermal: Boolean) = Int.MAX_VALUE and (if (hasThermal) -1 else thermal.inv())
    fun set(mask: Int, bits: Int, on: Boolean) = if (on) mask or bits else mask and bits.inv()
    fun all(mask: Int, bits: Int) = mask and bits == bits
    fun mixed(mask: Int, bits: Int) = mask and bits != 0 && !all(mask, bits)
    fun window(mask: Int, moving: Boolean, low: Boolean, saving: Boolean, hot: Boolean, restricted: Boolean): Int {
        if (mask and preload == 0 || saving && mask and battery != 0 ||
            hot && mask and thermal != 0 || restricted && mask and metered != 0) return 0
        if (moving && mask and scroll != 0) return 2
        if (low && mask and ram != 0) return 3
        return 10
    }
}

/** Single serialized preference, including reserved expansion space. */
data class PerformanceChoice(val main: Long, val more: Int) {
    fun encode() = "$main:$more"
    fun withMain(bit: Long, enabled: Boolean) = copy(main = PerformancePolicy.change(main,bit,enabled))
    fun withExtra(bit: Int, enabled: Boolean) = copy(more = PerformancePolicy.set(more,bit,enabled))
    fun all(bits: Long) = PerformancePolicy.complete(main,bits) && more and Extra.all == Extra.all
    fun mixed(bits: Long) = (main and bits != 0L || more and Extra.all != 0) && !all(bits)
    fun bulk(bits: Long, enabled: Boolean) = withMain(bits,enabled).withExtra(Extra.all,enabled)
    companion object {
        val defaults get() = PerformanceChoice(PerformancePolicy.recommended,Extra.defaults)
        fun decode(value: String, legacy: Int): PerformanceChoice {
            if (value.length !in 3..30 || value.any { it != ':' && it !in '0'..'9' }) {
                return PerformanceChoice(PerformancePolicy.restoreLegacy(legacy, -1L), Extra.defaults)
            }
            val main = value.substringBefore(':').toLongOrNull()
            val ext = value.substringAfter(':', "").toIntOrNull()
            if (main == null || main < 0 || ext == null || ext < 0) return PerformanceChoice(PerformancePolicy.restoreLegacy(legacy,-1L),Extra.defaults)
            return PerformanceChoice(main,ext)
        }
    }
}

object Extra {
    const val fast = 1
    const val lazyArt = 2
    const val front = 4
    const val asyncIcon = 8
    const val presence = 16
    const val background = 32
    const val resolution = 64
    const val decode = 128
    const val offlineArt = 256
    const val partials = 512
    const val audit = 1024
    const val monitor = 2048
    const val history = 4096
    const val health = 8192
    const val startupTime = 16384
    const val heap = 32768
    data class Samples(val hits: Long = 0, val misses: Long = 0, val pressure: Long = 0,
                       val durations: List<Long> = emptyList(), val startup: Long? = null, val heapMb: Long? = null)
    private val local = MutableStateFlow(Samples())
    fun samples() = local.value
    fun palette(hit: Boolean) {
        if (on(monitor)) local.update { if (hit) it.copy(hits=it.hits+1) else it.copy(misses=it.misses+1) }
    }
    fun trim() { if (on(health)) local.update { it.copy(pressure=it.pressure+1) } }
    fun duration(ms: Long) { if (on(history)) local.update { it.copy(durations=(it.durations + ms).takeLast(16)) } }
    fun splash(ms: Long, memory: Long) {
        if (on(startupTime)) local.update { it.copy(startup=ms) }
        if (on(heap)) local.update { it.copy(heapMb=memory) }
    }
    const val all = 4194303
    // All 22 additional switches, including local diagnostics, are ON in the fresh default profile.
    const val defaults = all
    const val metaBatch = 65536
    const val searchHit = 131072
    const val albumHit = 262144
    const val queryBind = 524288
    const val prefixIndex = 1048576
    const val recoverPart = 2097152
    var read: (() -> Int)? = null
    fun on(bit: Int) = (read?.invoke() ?: defaults) and bit != 0
}
