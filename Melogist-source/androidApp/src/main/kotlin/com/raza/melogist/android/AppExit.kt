package com.raza.melogist.android

import android.app.Activity
import com.raza.melogist.android.utils.isAndroidTv
import com.raza.melogist.shared.settings.Settings

internal fun Activity.exitApp() {
    if (isAndroidTv() && Settings.shared.stopMusicOnTaskClear) {
        // TV has no recents gesture; a confirmed root Back exit removes the task instead.
        finishAndRemoveTask()
    } else {
        finish()
    }
}
