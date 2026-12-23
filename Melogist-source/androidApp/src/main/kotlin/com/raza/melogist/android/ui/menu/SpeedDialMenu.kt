package com.raza.melogist.android.ui.menu

import androidx.compose.runtime.Composable
import com.raza.melogist.shared.db.MusicDatabase
import com.raza.melogist.shared.model.YTItem
import com.raza.melogist.shared.ui.menu.SpeedDialToggle
import org.koin.compose.koinInject
import com.raza.melogist.shared.ui.menu.rememberSpeedDialToggle as rememberSharedSpeedDialToggle

@Composable
internal fun rememberSpeedDialToggle(item: YTItem): SpeedDialToggle = rememberSharedSpeedDialToggle(item, koinInject<MusicDatabase>())
