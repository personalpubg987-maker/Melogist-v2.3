package com.raza.melogist.android

import com.raza.melogist.shared.settings.Extra
import com.raza.melogist.shared.settings.PerformancePolicy as OptPolicy
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.work.*
import com.raza.melogist.shared.api.lyrics.LyricsPlatform
import com.raza.melogist.shared.repository.LyricsRepository
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.koin.core.context.GlobalContext

/** Optional owner-built SQLite pack. Immutable, checksummed files installed in app-private storage. */
internal class AndroidLyrics(private val app:Context) : LyricsPlatform {
    override fun normalize(text:String):String = java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFC)
    override fun roman(text:String):String? {
        if (android.os.Build.VERSION.SDK_INT < 29 || text.none { it.code>127 }) return null
        return try {
            android.icu.text.Transliterator.getInstance("Any-Latin; Latin-ASCII").transliterate(text).takeIf { it!=text && it.isNotBlank() }
        } catch (_:IllegalArgumentException) { null }
    }
    private val cleanupStarted = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var checked:Triple<String,Long,Long>?=null
    private var verifiedAt = 0L
    @Synchronized private fun verified(file:File,hash:String,force:Boolean=false):Boolean {
        val fingerprint = Triple(hash, file.length(), file.lastModified())
        val prior = checked
        val now = System.nanoTime()
        if (!force && prior == fingerprint && (!OptPolicy.active(OptPolicy.integrity) || now - verifiedAt in 0L until 900000000000L)) return true
        checked = null
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buf=ByteArray(65536)
            while(true) { val n=input.read(buf); if(n<0) break; digest.update(buf,0,n) }
        }
        if(digest.digest().joinToString("") { "%02x".format(it) }!=hash) return false
        if (file.length()!=fingerprint.second || file.lastModified()!=fingerprint.third) return false
        verifiedAt = now
        checked=fingerprint
        return true
    }
    // Optional signed APK asset, installed lazily. Explicit private packs take precedence.
    private var bundled:File?=null
    @Volatile private var scanned=false
    @Synchronized private fun bundledPack(dir:File):File? {
        if (scanned) return bundled
        val hash=try { app.assets.open("lyrics/current").bufferedReader().use { it.readLine()?.trim() } }
            catch (_:java.io.FileNotFoundException) { scanned=true;return null }
        if (hash==null || !hash.matches(Regex("[0-9a-f]{64}"))) return null
        dir.mkdirs()
        val dest=File(dir,"$hash.sqlite")
        if (!dest.exists()) {
            if (Extra.on(Extra.recoverPart)) {
                val part = dir.listFiles()?.asSequence()?.take(64)?.firstOrNull {
                    it.name.matches(Regex("pack[0-9]+[.]part")) && it.isFile && it.length() in 1L..67108864L && it.canonicalFile == it.absoluteFile
                }
                if (part != null) {
                    val valid = try {
                        verified(part,hash,true)
                    } catch (_: java.io.IOException) { false }
                    if (valid && !dest.exists() && part.renameTo(dest)) {
                        bundled=dest
                        scanned=true
                        return dest
                    }
                    checked = null
                }
            }
            val tmp=File.createTempFile("pack", ".part",dir)
            try {
                app.assets.open("lyrics/$hash.sqlite").use { src -> tmp.outputStream().use { src.copyTo(it) } }
                if (!verified(tmp,hash,true) || !tmp.renameTo(dest)) return null
            } finally { tmp.delete() }
        }
        bundled=dest
        scanned=true
        return dest
    }
    override suspend fun local(id:String):String? = withContext(Dispatchers.IO) {
        if (id.matches(Regex("[a-zA-Z0-9_-]{1,128}"))) {
            val folder=app.getExternalFilesDir(null)?.let { File(it,"Lyrics") }
            if (folder?.isDirectory==true) {
                for (ext in listOf("ttml","dfxp","mlx","json","lrc","vtt","srt","ass","ssa","xml","txt")) {
                    ensureActive()
                    val f=File(folder,"$id.$ext")
                    val bytes = try {
                        val size = f.length()
                        val modified = f.lastModified()
                        if (!f.isFile || size !in 1L..524288L || f.canonicalFile.parentFile != folder.canonicalFile) continue
                        val data = ByteArray(size.toInt())
                        val complete = f.inputStream().use { stream ->
                            java.io.DataInputStream(stream).readFully(data)
                            stream.read() == -1
                        }
                        if (!complete || f.length() != size || f.lastModified() != modified) continue
                        data
                    } catch (_: java.io.IOException) { continue }
                    ensureActive()
                    val bom=bytes.size>=2 && ((bytes[0].toInt()==-1 && bytes[1].toInt()==-2) || (bytes[0].toInt()==-2 && bytes[1].toInt()==-1))
                    val text=String(bytes,if(bom) Charsets.UTF_16 else Charsets.UTF_8).removePrefix('\uFEFF'.toString())
                    if(text.isNotBlank() && !text.contains('\u0000') && !text.contains('\uFFFD'))return@withContext text
                }
            }
        }
        val dir=File(app.noBackupFilesDir,"lyrics")
        if (Extra.on(Extra.partials) && cleanupStarted.compareAndSet(false,true)) {
            val before = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7)
            val pattern = Regex("pack[0-9]+[.]part")
            if (dir.isDirectory) dir.listFiles()?.asSequence()?.take(128)?.forEach { candidate ->
                ensureActive()
                if (pattern.matches(candidate.name) && candidate.isFile && candidate.canonicalFile == candidate.absoluteFile &&
                    candidate.lastModified() in 1L until before) candidate.delete()
            }
        }
        val pointer=File(dir,"current")
        val file=if (pointer.isFile && pointer.length()<=80) {
            val hash=pointer.readText().trim()
            if (!hash.matches(Regex("[0-9a-f]{64}"))) return@withContext null
            File(dir,"$hash.sqlite")
        } else bundledPack(dir) ?: return@withContext null
        if(!file.isFile || !verified(file,file.nameWithoutExtension)) return@withContext null
        ensureActive()
        SQLiteDatabase.openDatabase(file.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use { db ->
            db.rawQuery("SELECT raw FROM tracks WHERE video=? AND length(CAST(raw AS BLOB)) BETWEEN 1 AND 524288 LIMIT 1",arrayOf(id)).use { c ->
                if(c.moveToFirst()) c.getString(0) else null
            }
        }
    }
    override fun schedule(id:String,due:Long) {
        if (!LyricsPlatform.canRefreshOffline || id.length !in 1..128) return
        val work=OneTimeWorkRequestBuilder<LyricsRefreshWorker>()
            .setInitialDelay((due-System.currentTimeMillis()).coerceAtLeast(60000),TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).setRequiresBatteryNotLow(true).setRequiresStorageNotLow(true).build())
            .setInputData(workDataOf("id" to id,"due" to due)).build()
        WorkManager.getInstance(app).enqueueUniqueWork("lyrics-$id-$due",ExistingWorkPolicy.KEEP,work)
    }
}
class LyricsRefreshWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params) {
    override suspend fun doWork():Result {
        val id=inputData.getString("id") ?: return Result.failure()
        val due=inputData.getLong("due",0L)
        if(!LyricsPlatform.canRefreshOffline || System.currentTimeMillis()-due !in 0L..86400000L) return Result.success()
        return try {
            withTimeoutOrNull(20000L) { GlobalContext.get().get<LyricsRepository>().refreshDue(id,due) }
            Result.success()
        } catch(e:CancellationException){ throw e } catch(_:Exception){ Result.failure() }
    }
}
