package com.raza.melogist.shared.backup

import com.raza.melogist.shared.constants.ArtistNameAliasesJsonKey
import com.raza.melogist.shared.settings.ArtistNameAliases
import com.raza.melogist.shared.settings.PortableSetting
import com.raza.melogist.shared.settings.PortableSettings
import com.raza.melogist.shared.settings.SettingType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

fun PortableSettings?.withLegacyArtistNameAliases(serialized: String): PortableSettings {
    val aliases = ArtistNameAliases.deserialize(serialized)
    val settings = this ?: PortableSettings(entries = emptyList())
    return settings.copy(
        entries =
            settings.entries.filterNot { it.key == ArtistNameAliasesJsonKey } +
                PortableSetting(ArtistNameAliasesJsonKey, SettingType.STRING, Json.encodeToString(aliases)),
    )
}
