/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.raza.melogist.shared.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import com.raza.melogist.shared.generated.resources.cpo_avatar
import com.raza.melogist.shared.generated.resources.credits_cpo
import com.raza.melogist.shared.generated.resources.creator_avatar
import com.raza.melogist.shared.generated.resources.Res
import com.raza.melogist.shared.generated.resources.about
import com.raza.melogist.shared.generated.resources.brand_discord
import com.raza.melogist.shared.generated.resources.brand_github
import com.raza.melogist.shared.generated.resources.brand_telegram
import com.raza.melogist.shared.generated.resources.credits_android_designer
import com.raza.melogist.shared.generated.resources.credits_android_developer
import com.raza.melogist.shared.generated.resources.credits_android_lead
import com.raza.melogist.shared.generated.resources.credits_collaborators_section
import com.raza.melogist.shared.generated.resources.credits_creator
import com.raza.melogist.shared.generated.resources.credits_upstream_creator
import com.raza.melogist.shared.generated.resources.credits_creator_section
import com.raza.melogist.shared.generated.resources.credits_desktop_developer
import com.raza.melogist.shared.generated.resources.credits_desktop_lead
import com.raza.melogist.shared.generated.resources.credits_leads_section
import com.raza.melogist.shared.generated.resources.credits_license_desc
import com.raza.melogist.shared.generated.resources.credits_license_name
import com.raza.melogist.shared.generated.resources.credits_lyrics_ui_services
import com.raza.melogist.shared.generated.resources.credits_macos_developer
import com.raza.melogist.shared.generated.resources.credits_multiplatform_developer
import com.raza.melogist.shared.generated.resources.credits_wearos_designer
import com.raza.melogist.shared.generated.resources.credits_windows_developer
import com.raza.melogist.shared.generated.resources.discord_rpc_title
import com.raza.melogist.shared.generated.resources.open_github_profile
import com.raza.melogist.shared.generated.resources.open_website
import com.raza.melogist.shared.generated.resources.sponsor_developer
import com.raza.melogist.shared.ui.components.ModalBottomSheet
import com.raza.melogist.shared.ui.components.PlayerMenuAction
import com.raza.melogist.shared.ui.components.PlayerMenuPrimaryActions
import com.raza.melogist.shared.ui.components.images.AsyncImage
import com.raza.melogist.shared.ui.icons.MelogistIcons
import com.raza.melogist.shared.ui.icons.MelogistIconsBrand
import org.jetbrains.compose.resources.stringResource as sharedStringResource

@Composable
fun rememberAboutScreenText(): AboutScreenText =
    AboutScreenText(
        title = sharedStringResource(Res.string.about),
        creatorSection = sharedStringResource(Res.string.credits_creator_section),
        leadsSection = sharedStringResource(Res.string.credits_leads_section),
        collaborators = sharedStringResource(Res.string.credits_collaborators_section),
        creatorRole = sharedStringResource(Res.string.credits_creator),
        cpoRole = sharedStringResource(Res.string.credits_cpo),
        upstreamCreatorRole = sharedStringResource(Res.string.credits_upstream_creator),
        androidLeadRole = sharedStringResource(Res.string.credits_android_lead),
        desktopLeadRole = sharedStringResource(Res.string.credits_desktop_lead),
        discordRichPresenceRole = sharedStringResource(Res.string.discord_rpc_title),
        androidDevelopmentRole = sharedStringResource(Res.string.credits_android_developer),
        desktopDevelopmentRole = sharedStringResource(Res.string.credits_desktop_developer),
        multiplatformDevelopmentRole = sharedStringResource(Res.string.credits_multiplatform_developer),
        macosDevelopmentRole = sharedStringResource(Res.string.credits_macos_developer),
        windowsDevelopmentRole = sharedStringResource(Res.string.credits_windows_developer),
        lyricsUiServicesRole = sharedStringResource(Res.string.credits_lyrics_ui_services),
        androidDesignerRole = sharedStringResource(Res.string.credits_android_designer),
        wearOsDesignerRole = sharedStringResource(Res.string.credits_wearos_designer),
        discord = sharedStringResource(Res.string.brand_discord),
        telegram = sharedStringResource(Res.string.brand_telegram),
        github = sharedStringResource(Res.string.brand_github),
        license = sharedStringResource(Res.string.credits_license_name),
        licenseDescription = sharedStringResource(Res.string.credits_license_desc),
    )

enum class AboutContributorRole {
    CREATOR,
    CPO,
    UPSTREAM_CREATOR,
    ANDROID_LEAD,
    DESKTOP_LEAD,
    DISCORD_RICH_PRESENCE,
    ANDROID_DEVELOPMENT,
    DESKTOP_DEVELOPMENT,
    MULTIPLATFORM_DEVELOPMENT,
    MACOS_DEVELOPMENT,
    WINDOWS_DEVELOPMENT,
    LYRICS_UI_SERVICES,
    ANDROID_DESIGNER,
    WEAROS_DESIGNER,
}

enum class AboutAvatarShape {
    COOKIE_4_SIDED,
    COOKIE_6_SIDED,
    COOKIE_9_SIDED,
    BURST,
    PUFFY_DIAMOND,
    SUNNY,
    GEM,
}

data class AboutContributor(
    val name: String,
    val role: AboutContributorRole,
    val githubHandle: String? = null,
    val websiteUrl: String? = null,
    val sponsorUrl: String? = null,
    val avatarShape: AboutAvatarShape,
    val customAvatarUrl: String? = null,
    val localAvatar: DrawableResource? = null,
    val favoriteSongVideoId: String? = null,
) {
    val avatarUrl: String? =
        customAvatarUrl
            ?: githubHandle?.let { "https://github.com/$it.png" }
    val githubUrl: String? = githubHandle?.let { "https://github.com/$it" }
}

object AboutContributors {
    val lead: AboutContributor =
        AboutContributor(
            name = "Raza",
            role = AboutContributorRole.CREATOR,
            localAvatar = Res.drawable.creator_avatar,
            avatarShape = AboutAvatarShape.COOKIE_9_SIDED,
        )

    val cpo: AboutContributor =
        AboutContributor(
            name = "RAUF MAHAR",
            role = AboutContributorRole.CPO,
            localAvatar = Res.drawable.cpo_avatar,
            avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
        )

    // Octavia fork: only the fork owner is listed. Upstream contributors stay
    // credited in the repository LICENSE, git history and REBRAND.md (GPL-3.0 attribution).
    val leads: List<AboutContributor> = emptyList()

    val collaborators: List<AboutContributor> = emptyList()

    val all: List<AboutContributor> = listOf(lead, cpo) + leads + collaborators
}

enum class AboutCommunityLinkKind {
    DISCORD,
    TELEGRAM,
    REPOSITORY,
    LICENSE,
}

data class AboutCommunityLink(
    val kind: AboutCommunityLinkKind,
    val url: String,
)

// Octavia fork: upstream Discord / Telegram / repository links removed.
val aboutCommunityLinks: List<AboutCommunityLink> = emptyList()

val aboutLicenseLink: AboutCommunityLink =
    AboutCommunityLink(AboutCommunityLinkKind.LICENSE, "https://github.com/gtav527724-sys/octavia-v1.1")

data class AboutScreenText(
    val title: String,
    val creatorSection: String,
    val leadsSection: String,
    val collaborators: String,
    val creatorRole: String,
    val cpoRole: String,
    val upstreamCreatorRole: String,
    val androidLeadRole: String,
    val desktopLeadRole: String,
    val discordRichPresenceRole: String,
    val androidDevelopmentRole: String,
    val desktopDevelopmentRole: String,
    val multiplatformDevelopmentRole: String,
    val macosDevelopmentRole: String,
    val windowsDevelopmentRole: String,
    val lyricsUiServicesRole: String,
    val androidDesignerRole: String,
    val wearOsDesignerRole: String,
    val discord: String,
    val telegram: String,
    val github: String,
    val license: String,
    val licenseDescription: String,
) {
    fun roleLabel(role: AboutContributorRole): String =
        when (role) {
            AboutContributorRole.CREATOR -> creatorRole
            AboutContributorRole.CPO -> cpoRole
            AboutContributorRole.UPSTREAM_CREATOR -> upstreamCreatorRole
            AboutContributorRole.ANDROID_LEAD -> androidLeadRole
            AboutContributorRole.DESKTOP_LEAD -> desktopLeadRole
            AboutContributorRole.DISCORD_RICH_PRESENCE -> discordRichPresenceRole
            AboutContributorRole.ANDROID_DEVELOPMENT -> androidDevelopmentRole
            AboutContributorRole.DESKTOP_DEVELOPMENT -> desktopDevelopmentRole
            AboutContributorRole.MULTIPLATFORM_DEVELOPMENT -> multiplatformDevelopmentRole
            AboutContributorRole.MACOS_DEVELOPMENT -> macosDevelopmentRole
            AboutContributorRole.WINDOWS_DEVELOPMENT -> windowsDevelopmentRole
            AboutContributorRole.LYRICS_UI_SERVICES -> lyricsUiServicesRole
            AboutContributorRole.ANDROID_DESIGNER -> androidDesignerRole
            AboutContributorRole.WEAROS_DESIGNER -> wearOsDesignerRole
        }

    fun communityLabel(kind: AboutCommunityLinkKind): String =
        when (kind) {
            AboutCommunityLinkKind.DISCORD -> discord
            AboutCommunityLinkKind.TELEGRAM -> telegram
            AboutCommunityLinkKind.REPOSITORY -> github
            AboutCommunityLinkKind.LICENSE -> license
        }
}

@Composable
internal fun CommunitySection(
    text: AboutScreenText,
    onOpenLink: (AboutCommunityLink) -> Unit,
) {
    PlayerMenuPrimaryActions(
        actions =
            aboutCommunityLinks.map { link ->
                PlayerMenuAction(
                    icon =
                        when (link.kind) {
                            AboutCommunityLinkKind.DISCORD -> MelogistIconsBrand.Discord
                            AboutCommunityLinkKind.TELEGRAM -> MelogistIconsBrand.Telegram
                            AboutCommunityLinkKind.REPOSITORY -> MelogistIconsBrand.Github
                            AboutCommunityLinkKind.LICENSE -> MelogistIcons.Outlined.Info
                        },
                    title = text.communityLabel(link.kind),
                    onClick = { onOpenLink(link) },
                )
            },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthorInfoSheet(
    contributor: AboutContributor,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onProfileClick: (() -> Unit)? = null,
) {
    val roleLabel =
        when (contributor.role) {
            AboutContributorRole.CREATOR -> sharedStringResource(Res.string.credits_creator)
            AboutContributorRole.CPO -> sharedStringResource(Res.string.credits_cpo)
            AboutContributorRole.UPSTREAM_CREATOR -> sharedStringResource(Res.string.credits_upstream_creator)
            AboutContributorRole.ANDROID_LEAD -> sharedStringResource(Res.string.credits_android_lead)
            AboutContributorRole.DESKTOP_LEAD -> sharedStringResource(Res.string.credits_desktop_lead)
            AboutContributorRole.DISCORD_RICH_PRESENCE -> sharedStringResource(Res.string.discord_rpc_title)
            AboutContributorRole.ANDROID_DEVELOPMENT -> sharedStringResource(Res.string.credits_android_developer)
            AboutContributorRole.DESKTOP_DEVELOPMENT -> sharedStringResource(Res.string.credits_desktop_developer)
            AboutContributorRole.MULTIPLATFORM_DEVELOPMENT -> sharedStringResource(Res.string.credits_multiplatform_developer)
            AboutContributorRole.MACOS_DEVELOPMENT -> sharedStringResource(Res.string.credits_macos_developer)
            AboutContributorRole.WINDOWS_DEVELOPMENT -> sharedStringResource(Res.string.credits_windows_developer)
            AboutContributorRole.LYRICS_UI_SERVICES -> sharedStringResource(Res.string.credits_lyrics_ui_services)
            AboutContributorRole.ANDROID_DESIGNER -> sharedStringResource(Res.string.credits_android_designer)
            AboutContributorRole.WEAROS_DESIGNER -> sharedStringResource(Res.string.credits_wearos_designer)
        }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = onProfileClick != null) { onProfileClick?.invoke() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val avatarShape = contributorShape(contributor)
                    if (contributor.localAvatar != null) {
                        Image(
                            painter = painterResource(contributor.localAvatar),
                            contentDescription = contributor.name,
                            modifier = Modifier.size(72.dp).clip(avatarShape),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        AsyncImage(
                            url = contributor.avatarUrl,
                            modifier = Modifier.size(72.dp).clip(avatarShape),
                            contentDescription = contributor.name,
                            shape = avatarShape,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = contributor.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = sharedStringResource(Res.string.open_website),
                            color = colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            contributor.githubUrl?.let { url ->
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUrl(url) },
                    shape = MaterialTheme.shapes.medium,
                    color = colorScheme.primaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = MelogistIconsBrand.Github,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = sharedStringResource(Res.string.open_github_profile),
                            color = colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            contributor.sponsorUrl?.let { url ->
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUrl(url) },
                    shape = MaterialTheme.shapes.medium,
                    color = colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (url.contains("buymeacoffee.com", ignoreCase = true)) {
                            Icon(
                                imageVector = MelogistIconsBrand.BuyMeACoffee,
                                contentDescription = null,
                                tint = colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = sharedStringResource(Res.string.sponsor_developer),
                            color = colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
