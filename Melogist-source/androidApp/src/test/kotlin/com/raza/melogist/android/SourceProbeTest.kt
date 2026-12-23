package com.raza.melogist.android

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class SourceProbeTest {
    @Test
    fun probe() {
        val file = System.getenv("LIVE_REPORT").orEmpty()
        assumeTrue(file.isNotEmpty())
        val out = StringBuilder()
        fun get(url: String, referer: String): String {
            val c = URL(url).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 8000; c.readTimeout = 8000
            c.setRequestProperty("Referer", referer); c.setRequestProperty("User-Agent", APP_USER_AGENT)
            return runCatching {
                val code = c.responseCode
                "$code ${c.contentType} loc=${c.getHeaderField("Location")} " + (if (code < 400) c.inputStream else c.errorStream)?.readBytes()?.decodeToString().orEmpty()
            }.getOrElse { "$it" }
        }
        fun show(name: String, body: String, n: Int = 700) = out.append("## ").append(name).append(' ').append(body.length).append(' ').append(body.take(n).replace("\n", " ")).append('\n')
        val s = get("https://www.jiosaavn.com/api.php?__call=search.getResults&cc=in&n=10&p=1&q=Tum%20Hi%20Ho%20Arijit%20Singh&_format=json&ctx=wap6&_marker=0", "https://www.jiosaavn.com/")
        show("saavn search", s, 60)
        val token = Regex("\"encrypted_media_url\":\"([^\"]+)\"").find(s)?.groupValues?.get(1)?.replace("\\/", "/")
        if (token != null) {
            val auth = get("https://www.jiosaavn.com/api.php?__call=song.generateAuthToken&url=${java.net.URLEncoder.encode(token, "UTF-8")}&bitrate=128&api_version=4&_format=json&ctx=web6dot0&_marker=0", "https://www.jiosaavn.com/")
            val link = Regex("\"auth_url\":\"([^\"]+)\"").find(auth)?.groupValues?.get(1)?.replace("\\/", "/").orEmpty()
            for (referer in listOf(null, "https://www.jiosaavn.com/")) {
            val media = URL(link).openConnection() as HttpURLConnection
            if (referer != null) media.setRequestProperty("Referer", referer)
            media.setRequestProperty("User-Agent", APP_USER_AGENT); media.setRequestProperty("Range", "bytes=0-4000")
            val bytes = runCatching { media.inputStream.readBytes() }.getOrElse { ByteArray(0) }
            val text = bytes.decodeToString()
            out.append("## saavn media ref=$referer ${media.responseCode} ${media.contentType} ${media.headerFields.filterKeys { it in setOf("Server", "X-Cache", "Via") }} ${runCatching { media.errorStream.readBytes().decodeToString().take(300).replace("\n", " ") }.getOrNull()} ${media.getHeaderField("Content-Range")} encrypted=${"enca" in text || "sinf" in text} ${Regex("[a-z0-9]{4}").findAll(text).map { it.value }.take(30).joinToString(",")}\n")
            }
        }
        out.append("## duration " + Regex("\"(duration|vlink|media_preview_url)\":\"([^\"]+)\"").findAll(s).map { it.value }.take(4).joinToString() + "\n")
        val n = get("https://music.163.com/api/search/get?s=Blinding%20Lights%20The%20Weeknd&type=1&limit=5", "https://music.163.com/")
        show("netease", n, 60)
        for (id in Regex("\"id\":(\\d{5,})").findAll(n).map { it.groupValues[1] }.take(2)) show("netease url", get("https://music.163.com/song/media/outer/url?id=$id.mp3", "https://music.163.com/"), 250)
        val q = get("https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?format=json&key=%E6%99%B4%E5%A4%A9%20%E5%91%A8%E6%9D%B0%E4%BC%A6", "https://y.qq.com/")
        show("qq", q, 60)
        val mid = Regex("\"mid\":\"(\\w{14})\"").find(q)?.groupValues?.get(1)
        if (mid != null) {
            val data = """{"req_0":{"module":"vkey.GetVkeyServer","method":"CgiGetVkey","param":{"guid":"10000","songmid":["$mid"],"songtype":[0],"uin":"0","loginflag":1,"platform":"20"}},"comm":{"uin":0,"format":"json","ct":24,"cv":0}}"""
            show("qq vkey", get("https://u.y.qq.com/cgi-bin/musicu.fcg?format=json&data=${java.net.URLEncoder.encode(data, "UTF-8")}", "https://y.qq.com/").let { it.drop(maxOf(0, it.indexOf("purl") - 300)) }, 700)
        }
        val http = com.raza.melogist.android.playback.sources.SourceHttp(io.ktor.client.HttpClient(io.ktor.client.engine.okhttp.OkHttp), okhttp3.OkHttpClient(), APP_USER_AGENT)
        val song = com.ktmusic.lyrics.TrackQuery("Tum Hi Ho", "Arijit Singh", "Aashiqui 2", 262)
        out.append("## resolve ").append(runCatching { kotlinx.coroutines.runBlocking { com.raza.melogist.android.playback.sources.JioSaavnSource(http).resolve(song) } }.toString().take(200)).append('\n')
        for (d in listOf(258, 260, 262, 264)) out.append("score $d ").append(com.ktmusic.lyrics.match.Matching.score(song, "Tum Hi Ho", "Mithoon, Arijit Singh", d.toDouble())).append('\n')
        File("$file.probe").writeText(out.toString())
    }
}
