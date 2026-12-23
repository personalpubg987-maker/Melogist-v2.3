package com.raza.melogist.shared.api.lyrics

/** Installed once by the application before Koin initialization. */
interface LyricsPlatform {
    fun normalize(text:String):String
    fun roman(text:String):String?
    suspend fun local(id:String):String?
    fun schedule(id:String, due:Long)
    companion object {
        var current:LyricsPlatform?=null
        val canRefreshOffline get()=OWN_CATALOGUE.startsWith("https://")
    }
}
