package com.raza.melogist.shared.db

fun interface OfflineSongAvailability {
    suspend fun songIds(): Set<String>
}
