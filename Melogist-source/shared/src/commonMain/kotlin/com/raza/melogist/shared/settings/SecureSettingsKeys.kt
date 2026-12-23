package com.raza.melogist.shared.settings

import com.raza.melogist.shared.constants.DelegatedSessionDataSyncIdKey
import com.raza.melogist.shared.constants.DelegatedSessionIdKey
import com.raza.melogist.shared.constants.DiscordPendingAuthSessionKey
import com.raza.melogist.shared.constants.LyricsOpenRouterOAuthKey
import com.raza.melogist.shared.constants.LyricsOpenRouterOAuthSessionKey
import com.raza.melogist.shared.constants.RemoteApiClientsKey
import com.raza.melogist.shared.constants.SonosphereTokenKey
import com.raza.melogist.shared.constants.TealAppPasswordKey

internal val secureSettingsKeys =
    setOf(
        DiscordPendingAuthSessionKey,
        "innerTubeCookie",
        "visitorData",
        "dataSyncId",
        DelegatedSessionIdKey,
        DelegatedSessionDataSyncIdKey,
        "innerTubeAuthUser",
        "lastFmSession",
        "listenBrainzToken",
        SonosphereTokenKey,
        TealAppPasswordKey,
        "lyricsAiApiKey",
        "lyricsAiApiKeys",
        LyricsOpenRouterOAuthKey,
        LyricsOpenRouterOAuthSessionKey,
        "lyricsDeepLApiKey",
        "accountName",
        "accountEmail",
        "accountChannelHandle",
        "accountThumbnail",
        "discordAccessToken",
        "discordRefreshToken",
        "listenTogetherDesktopSession",
        "listenTogetherServerUrl",
        "listenTogetherCustomServers",
        "listenTogetherServerMetadata",
        "deviceConnectPairedDevices",
        RemoteApiClientsKey,
        "listenTogetherPairedRoomCode",
        "spotifySession",
    )
