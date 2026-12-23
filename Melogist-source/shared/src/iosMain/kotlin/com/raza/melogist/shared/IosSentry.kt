package com.raza.melogist.shared

import com.raza.melogist.shared.utils.isCrashReportingAvailable

/** Sideloading changes bundle IDs and drops version suffixes, so neither identifies the release. */
fun iosSentryRelease(): String = "com.raza.melogist.ios@${BuildConfig.APP_VERSION}"

fun iosCrashReportingAvailable(): Boolean = isCrashReportingAvailable()
