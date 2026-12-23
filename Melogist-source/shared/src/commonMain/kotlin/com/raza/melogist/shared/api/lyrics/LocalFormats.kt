package com.raza.melogist.shared.api.lyrics

/** Display conversion only. Keep the original source in storage. */
internal object LocalFormats {
    private val timestamp = Regex("""(?:(\d{1,3}):)?(\d{1,2}):(\d{2})[.,](\d{1,3})""")
    private val cue = Regex("""(?m)^\s*([0-9:.,]+)\s+-->\s+([0-9:.,]+)[^\n]*\n""")
    private val karaoke = Regex("""\{\\[kK](?:f|o)?(\d{1,6})\}([^{}]*)""")
    private fun ms(t:String):Long {
        val g=requireNotNull(timestamp.matchEntire(t)).groupValues
        require(g[2].toInt()<60 && g[3].toInt()<60)
        return ((g[1].toLongOrNull() ?: 0)*3600 + g[2].toLong()*60 + g[3].toLong())*1000 + g[4].padEnd(3,'0').toLong()
    }
    fun display(raw:String):String {
        val text=raw.removePrefix("\uFEFF").trimStart()
        if (text.length>1024*1024) return raw
        if (text.startsWith("<") && !text.startsWith("<0")) {
            if (!isTtmlWithinLimits(text)) return ""
            val root=parseXml(text)
            if (root.localName=="tt") return parseTtmlToMlx(text,"","","Local",ignoreRetiming=true)
            if (root.localName!="song") return ""
            val output=MlxBuilder().meta("OpenLyrics")
            root.children.filter { it.localName=="lyrics" }.flatMap { it.children }.forEach { verse ->
                verse.children.filter { it.localName=="lines" }.forEach { line ->
                    val content=line.childNodes.joinToString("") { node -> when(node) {
                        is XmlText -> node.value
                        is XmlElement -> when(node.localName) { "br" -> "\n"; "comment" -> ""; else -> node.textContent }
                    } }
                    content.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { output.unsyncedLine(it) }
                }
            }
            return output.build()
        }
        val ass=text.startsWith("[Script Info]") || text.startsWith("[Events]")
        if (!ass && !text.startsWith("WEBVTT") && !text.take(1024).contains(" --> ")) return raw.removePrefix("\uFEFF")
        val output=MlxBuilder().meta("Local")
        val clean=text.replace("\r\n","\n").replace('\r','\n')
        if (ass) {
            clean.lineSequence().filter { it.startsWith("Dialogue:") }.take(5000).forEach { line ->
                val f=line.split(',',limit=10)
                if (f.size!=10) return@forEach
                val start=ms(f[1].trim()); val end=ms(f[2].trim()); if(end<=start) return@forEach
                var time=start
                val words=karaoke.findAll(f[9]).mapNotNull { match ->
                    val piece=match.groupValues[2]; val begin=time; time+=match.groupValues[1].toLong()*10
                    if(piece.isBlank() || begin>=time) null else MlxWord(piece.trimEnd(),begin,time,piece.last().isWhitespace())
                }.toList()
                val plain=f[9].replace(Regex("""\{[^{}]*}"""),"").replace("\\N"," ")
                if(words.isNotEmpty() && time<=end && words.joinToString(""){it.text.trim()}==plain.replace(" ","")) output.line(start,end,words=words)
                else if(plain.isNotBlank()) output.line(start,end,plain)
            }
        } else {
            clean.split(Regex("\n[ \\t]*\n")).take(5000).forEach { block ->
                val m=cue.find(block) ?: return@forEach
                val start=ms(m.groupValues[1]); val end=ms(m.groupValues[2]); val words=block.substring(m.range.last+1).replace('\n',' ').replace(Regex("<[^<>]*>"),"").trim()
                if(end>start && words.isNotBlank()) output.line(start,end,words)
            }
        }
        return output.build()
    }
}
