package com.raza.melogist.shared.api.lyrics
import kotlinx.coroutines.*
fun main() = runBlocking {
    var now=0L; val gate=LyricsGate<String>{now}; var count=0
    val work=List(80) { async { gate.run("A","same") { count++; delay(40); "ok" } } }
    check(work.awaitAll().all {it=="ok"} && count==1)
    repeat(50) { try { gate.run("A","$it") { count++; throw UpstreamFailure(429,120000) } } catch (_:UpstreamFailure) {} }
    check(count==2 && gate.health("A").limited==1L)
    check(gate.run("B","same") { "fallback" }=="fallback")
    now=120000; check(gate.run("A","same") { "back" }=="back")
    val owner=launch { gate.run("A","cancel"){ awaitCancellation() } }; yield()
    val follower=async { gate.run("A","cancel"){ "survived" } }; yield(); owner.cancelAndJoin(); check(follower.await()=="survived")
    println("80 concurrent requests -> 1 operation; 50 calls -> 1 rate limit; fallback, expiry and cancellation passed")
    var prev:String?=null
    for (hours in listOf(6,24,72,168,336,720,720)) {
        val (key,until)=Discovery.stamp("id",prev,now)
        check(until-now==hours*3600000L && Discovery.valid("id",key,until,now) && !Discovery.valid("id",key,until,until) && !Discovery.valid("id2",key,until,now));prev=key;now=until
    }
    for (name in listOf("ਪੰਜਾਬੀ","हिंदी","人生","دل","Canción","한글","தமிழ்","Song")) {
        fun score(other:String,sec:Double=180.0,by:String="A")=Recording.score("$name (Official Video)","A × B","album",180000,other,by,"album",sec)
        check(score(name)==100 && score("$name Remix")==-1 && score(name,186.0)==-1 && score(name,by="C")==-1)
    }
    println("7 retry stages; 8 scripts x 4 identity checks passed")
    val xml="""<tt><body><div><p begin="1s" dur="2s"><span><span begin="1s" dur="500ms">la</span><span begin="1.5s" end="2.0s">la</span></span></p></div></body></tt>"""
    val mlx=LocalFormats.display(xml); check("la" in mlx && "01.500" in mlx && "03.000" in mlx){mlx}
    check(runCatching { LocalFormats.display("<!DOCTYPE tt [<!ENTITY x SYSTEM 'file:///not-read'>]>"+xml) }.getOrNull().isNullOrEmpty())
    for (raw in listOf("1\n00:00:01,000 --> 00:00:03,000\nhello","WEBVTT\n\n00:01.000 --> 00:03.000\nhello","[Events]\nDialogue: 0,0:00:01.00,0:00:03.00,a,b,c,d,e,f,{\\k50}hello","<song><lyrics><verse><lines>hello<br/>world</lines></verse></lyrics></song>")) check("hello" in LocalFormats.display(raw))
    println("nested TTML, dur, entity rejection, SRT, VTT, karaoke, OpenLyrics passed")
}
