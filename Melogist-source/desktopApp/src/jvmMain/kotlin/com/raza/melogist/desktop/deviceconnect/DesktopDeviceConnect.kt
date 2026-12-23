package com.raza.melogist.desktop.deviceconnect

import com.raza.melogist.desktop.state.playback.ListenTogetherState
import com.raza.melogist.shared.deviceconnect.DeviceConnectDeviceType
import com.raza.melogist.shared.deviceconnect.DeviceConnectManager

object DesktopDeviceConnect {
    val manager: DeviceConnectManager =
        DeviceConnectManager(localDeviceType = DeviceConnectDeviceType.DESKTOP).also {
            it.remote.transferBlocked = { ListenTogetherState.listenTogetherManager.hasActiveOrPendingRoom }
        }
}
