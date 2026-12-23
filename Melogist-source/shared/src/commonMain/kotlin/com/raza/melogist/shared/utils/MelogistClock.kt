package com.raza.melogist.shared.utils

import kotlin.time.Clock

object MelogistClock {
    fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()
}
