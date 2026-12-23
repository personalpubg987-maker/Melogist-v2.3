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
        show("saavn search", s, 900)
        val token = Regex("\"encrypted_media_url\":\"([^\"]+)\"").find(s)?.groupValues?.get(1)?.replace("\\/", "/")
        if (token != null) show("saavn auth", get("https://www.jiosaavn.com/api.php?__call=song.generateAuthToken&url=${java.net.URLEncoder.encode(token, "UTF-8")}&bitrate=128&api_version=4&_format=json&ctx=web6dot0&_marker=0", "https://www.jiosaavn.com/"))
        val n = get("https://music.163.com/api/search/get?s=Blinding%20Lights%20The%20Weeknd&type=1&limit=5", "https://music.163.com/")
        show("netease", n, 600)
        for (id in Regex("\"id\":(\\d{5,})").findAll(n).map { it.groupValues[1] }.take(2)) show("netease url", get("https://music.163.com/song/media/outer/url?id=$id.mp3", "https://music.163.com/"), 250)
        val q = get("https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?format=json&key=%E6%99%B4%E5%A4%A9%20%E5%91%A8%E6%9D%B0%E4%BC%A6", "https://y.qq.com/")
        show("qq", q, 500)
        val mid = Regex("\"mid\":\"(\\w{14})\"").find(q)?.groupValues?.get(1)
        if (mid != null) {
            val data = """{"req_0":{"module":"vkey.GetVkeyServer","method":"CgiGetVkey","param":{"guid":"10000","songmid":["$mid"],"songtype":[0],"uin":"0","loginflag":1,"platform":"20"}},"comm":{"uin":0,"format":"json","ct":24,"cv":0}}"""
            show("qq vkey", get("https://u.y.qq.com/cgi-bin/musicu.fcg?format=json&data=${java.net.URLEncoder.encode(data, "UTF-8")}", "https://y.qq.com/"), 700)
        }
        File("$file.probe").writeText(out.toString())
    }
}
