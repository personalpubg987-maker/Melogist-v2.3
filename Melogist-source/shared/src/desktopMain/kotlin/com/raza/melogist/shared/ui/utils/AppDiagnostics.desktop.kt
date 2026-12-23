package com.raza.melogist.shared.ui.utils

import com.raza.melogist.shared.crash.FileCrashStore
import com.raza.melogist.shared.utils.XdgUtils
import java.io.File

internal actual suspend fun diagnosticDeviceInfo(): DiagnosticDeviceInfo =
    DiagnosticDeviceInfo(
        platform = System.getProperty("os.name"),
        version = System.getProperty("os.version"),
        device = System.getProperty("os.arch"),
        crashes = runCatching { FileCrashStore(File(XdgUtils.getXdgDataHome(), "metrolist/crashes")).count() }.getOrNull(),
    )
