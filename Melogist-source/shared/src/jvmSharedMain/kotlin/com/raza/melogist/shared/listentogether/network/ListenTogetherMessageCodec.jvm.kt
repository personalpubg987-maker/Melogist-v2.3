package com.raza.melogist.shared.listentogether.network

import com.raza.melogist.listentogether.codec.MessageCodec

internal actual fun createListenTogetherMessageCodec(): ListenTogetherMessageCodec = MessageCodec()
