package com.raza.melogist.shared.api

class PlaylistNotFoundException(
    val playlistId: String,
) : Exception()
