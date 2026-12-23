package com.raza.melogist.android.utils

import com.raza.melogist.android.BuildConfig
import com.raza.melogist.shared.utils.isCrashReportingAvailable

/** The FOSS flavor ships without the Sentry SDK, so it never offers crash reporting. */
internal fun isAndroidCrashReportingAvailable(): Boolean = BuildConfig.FLAVOR != "foss" && isCrashReportingAvailable()
