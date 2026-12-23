/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.raza.melogist.shared.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.raza.melogist.shared.settings.Extra
import com.raza.melogist.shared.settings.PerformanceChoice
import com.raza.melogist.shared.settings.PerformancePolicy
import androidx.compose.ui.Modifier
import com.raza.melogist.shared.generated.resources.performance_mode_description
import com.raza.melogist.shared.generated.resources.performance_mode
import com.raza.melogist.shared.generated.resources.*
import com.raza.melogist.shared.settings.AndroidRefreshRateMode
import com.raza.melogist.shared.settings.AnimatedCoverResolution
import com.raza.melogist.shared.settings.AppLayout
import com.raza.melogist.shared.settings.DensityScale
import com.raza.melogist.shared.settings.LibraryGridColumnsRange
import com.raza.melogist.shared.settings.MiniPlayerType
import com.raza.melogist.shared.settings.MusicVideoQuality
import com.raza.melogist.shared.settings.PlayerBackgroundStyle
import com.raza.melogist.shared.settings.PlayerBottomButtons
import com.raza.melogist.shared.settings.PlayerThumbnailStyle
import com.raza.melogist.shared.settings.PlayerType
import com.raza.melogist.shared.settings.Settings
import com.raza.melogist.shared.settings.SliderStyle
import com.raza.melogist.shared.settings.ThemeMode
import com.raza.melogist.shared.settings.ThemePaletteStyle
import com.raza.melogist.shared.settings.desktopDefaultOpenTab
import com.raza.melogist.shared.settings.desktopDefaultOpenTabs
import com.raza.melogist.shared.settings.isDesktopMac
import com.raza.melogist.shared.settings.normalizeDefaultOpenTab
import com.raza.melogist.shared.settings.updateDefaultOpenTab
import com.raza.melogist.shared.ui.LocalIsTv
import com.raza.melogist.shared.ui.icons.MelogistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsUiRegistryBuilder.registerAppearanceSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val showPlayerButtonsSettings =
        host.platform != SettingsPlatform.DESKTOP &&
            !LocalIsTv.current &&
            SettingsPageId.PLAYER_BUTTONS in host.availablePages
    val themeChoices =
        listOf(
            SettingsChoice(
                ThemeMode.AUTO.name,
                stringResource(Res.string.audio_quality_auto),
                preview = { ThemeModePreview(ThemeMode.AUTO) },
            ),
            SettingsChoice(
                ThemeMode.LIGHT.name,
                stringResource(Res.string.theme_mode_light),
                preview = { ThemeModePreview(ThemeMode.LIGHT) },
            ),
            SettingsChoice(
                ThemeMode.DARK.name,
                stringResource(Res.string.theme_mode_dark),
                preview = { ThemeModePreview(ThemeMode.DARK) },
            ),
            SettingsChoice(
                ThemeMode.PURE_BLACK.name,
                stringResource(Res.string.pure_black),
                preview = { ThemeModePreview(ThemeMode.PURE_BLACK) },
            ),
        )
    val selectedThemeMode = settings.themeMode
    val paletteChoices =
        listOf(
            SettingsChoice(ThemePaletteStyle.DYNAMIC.name, stringResource(Res.string.theme_palette_dynamic)),
            SettingsChoice(ThemePaletteStyle.TONAL_SPOT.name, stringResource(Res.string.theme_palette_tonal_spot)),
            SettingsChoice(ThemePaletteStyle.VIBRANT.name, stringResource(Res.string.theme_palette_vibrant)),
            SettingsChoice(ThemePaletteStyle.EXPRESSIVE.name, stringResource(Res.string.expressive_style)),
            SettingsChoice(ThemePaletteStyle.RAINBOW.name, stringResource(Res.string.theme_palette_rainbow)),
            SettingsChoice(ThemePaletteStyle.FRUIT_SALAD.name, stringResource(Res.string.theme_palette_fruit_salad)),
            SettingsChoice(ThemePaletteStyle.MONOCHROME.name, stringResource(Res.string.theme_palette_monochrome)),
            SettingsChoice(ThemePaletteStyle.NEUTRAL.name, stringResource(Res.string.theme_palette_neutral)),
            SettingsChoice(ThemePaletteStyle.CONTENT.name, stringResource(Res.string.theme_palette_content)),
        )
    val selectedPalette = paletteChoices.first { it.id == settings.themePaletteStyle.name }.label
    page(
        id = SettingsPageId.APPEARANCE,
        title = stringResource(Res.string.appearance_title),
        icon = MelogistIcons.Outlined.Palette,
        tone = SettingsTone.ORANGE,
        subtitle = stringResource(Res.string.settings_appearance_overview),
    ) {
        group("theme", stringResource(Res.string.appearance_theme)) {
            choice(
                id = "themeMode",
                title = stringResource(Res.string.theme_mode),
                valueLabel = themeChoices.first { it.id == selectedThemeMode.name }.label,
                choices = themeChoices,
                selectedChoiceId = selectedThemeMode.name,
            ) { id ->
                settings.themeMode = ThemeMode.valueOf(id)
            }
            if (host.platform == SettingsPlatform.DESKTOP) {
                switch(
                    id = "matugen",
                    title = stringResource(Res.string.matugen_colors),
                    description = stringResource(Res.string.matugen_colors_description),
                    checked = settings.matugenTheme,
                ) { settings.matugenTheme = it }
            }
            val matugenActive = host.platform == SettingsPlatform.DESKTOP && settings.matugenTheme
            switch(
                id = "materialYou",
                title = stringResource(Res.string.material_you),
                description = stringResource(Res.string.material_you_description),
                checked = settings.materialYouEnabled,
                enabled = !matugenActive,
            ) { settings.materialYouEnabled = it }
            switch(
                id = "uiEnhancements",
                title = stringResource(Res.string.ui_enhancements),
                description = stringResource(Res.string.ui_enhancements_description),
                checked = settings.uiEnhancements,
            ) { settings.uiEnhancements = it }
            switch(
                id = "performanceMode",
                title = stringResource(Res.string.performance_mode),
                description = stringResource(Res.string.performance_mode_description),
                checked = settings.performanceMode,
            ) { settings.performanceMode = it }
            if (SettingsPageId.PERFORMANCE in host.availablePages) {
                navigation(
                    id = "performanceCentre",
                    title = stringResource(Res.string.perf_title),
                    destination = SettingsPageId.PERFORMANCE,
                )
            }
            if (!settings.materialYouEnabled && !matugenActive) {
                custom(
                    id = "themeColor",
                    title = stringResource(Res.string.settings_theme_color),
                    description = stringResource(Res.string.settings_theme_color_description),
                ) {
                    ThemeSeedColorSetting(
                        title = stringResource(Res.string.settings_theme_color),
                        description = stringResource(Res.string.settings_theme_color_description),
                        selectedValue = settings.selectedThemeColor,
                        onColorSelected = { color ->
                            settings.selectedThemeColor = color
                            host.onSeedColorSelected(color)
                        },
                    )
                }
            }
            switch(
                id = "dynamicTheme",
                title = stringResource(Res.string.song_artwork_colors),
                description = stringResource(Res.string.song_artwork_colors_description),
                checked = settings.dynamicTheme,
                enabled = settings.materialYouEnabled && !matugenActive,
            ) { settings.dynamicTheme = it }
            choice(
                id = "paletteStyle",
                title = stringResource(Res.string.theme_palette_style),
                valueLabel = selectedPalette,
                choices = paletteChoices,
                selectedChoiceId = settings.themePaletteStyle.name,
                description = stringResource(Res.string.settings_palette_style_summary),
                enabled = !matugenActive,
            ) { settings.themePaletteStyle = ThemePaletteStyle.valueOf(it) }
            if (SettingsPageId.FONTS in host.availablePages) {
                navigation(
                    id = "fonts",
                    title = stringResource(Res.string.fonts),
                    destination = SettingsPageId.FONTS,
                    description = stringResource(Res.string.settings_fonts_overview),
                )
            }
        }
        group("listAppearance", stringResource(Res.string.appearance_misc)) {
            switch(
                id = "multilineSongTitles",
                title = stringResource(Res.string.multiline_song_titles),
                description = stringResource(Res.string.multiline_song_titles_description),
                checked = settings.multilineSongTitles,
            ) { settings.multilineSongTitles = it }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            group("libraryGrid", stringResource(Res.string.library)) {
                choice(
                    id = "libraryGridColumns",
                    title = stringResource(Res.string.settings_library_grid_columns),
                    valueLabel = settings.libraryGridColumns.toString(),
                    choices = LibraryGridColumnsRange.map { SettingsChoice(it.toString(), it.toString()) },
                    selectedChoiceId = settings.libraryGridColumns.toString(),
                    description = stringResource(Res.string.settings_library_density_summary),
                ) { settings.libraryGridColumns = it.toInt() }
            }
        }
        if (host.platform == SettingsPlatform.ANDROID || host.platform == SettingsPlatform.DESKTOP ||
            host.platform == SettingsPlatform.IOS
        ) {
            val densityChoices =
                DensityScale.entries.map { scale ->
                    SettingsChoice(
                        scale.name,
                        stringResource(
                            when (scale) {
                                DensityScale.MASSIVE -> Res.string.density_massive
                                DensityScale.HUGE -> Res.string.density_huge
                                DensityScale.EXTRA_LARGE -> Res.string.density_extra_large
                                DensityScale.LARGE -> Res.string.density_large
                                DensityScale.SLIGHTLY_LARGE -> Res.string.density_slightly_large
                                DensityScale.NATIVE -> Res.string.density_native
                                DensityScale.SLIGHTLY_COMPACT -> Res.string.density_slightly_compact
                                DensityScale.COMPACT -> Res.string.density_compact
                                DensityScale.VERY_COMPACT -> Res.string.density_very_compact
                                DensityScale.ULTRA_COMPACT -> Res.string.density_ultra_compact
                            },
                        ),
                    )
                }
            val selectedDensity = DensityScale.fromValue(settings.densityScaleFactor)
            group("displayDensity", stringResource(Res.string.display_settings)) {
                if (host.platform == SettingsPlatform.ANDROID) {
                    val refreshRateChoices =
                        listOf(
                            SettingsChoice(AndroidRefreshRateMode.SYSTEM.name, stringResource(Res.string.refresh_rate_system)),
                            SettingsChoice(AndroidRefreshRateMode.MAXIMUM.name, stringResource(Res.string.refresh_rate_maximum)),
                            SettingsChoice(AndroidRefreshRateMode.HZ_90.name, stringResource(Res.string.refresh_rate_90)),
                            SettingsChoice(AndroidRefreshRateMode.HZ_120.name, stringResource(Res.string.refresh_rate_120)),
                            SettingsChoice(AndroidRefreshRateMode.HZ_144.name, stringResource(Res.string.refresh_rate_144)),
                            SettingsChoice(AndroidRefreshRateMode.HZ_165.name, stringResource(Res.string.refresh_rate_165)),
                            SettingsChoice(AndroidRefreshRateMode.HZ_185.name, stringResource(Res.string.refresh_rate_185)),
                        )
                    val selectedRefreshRate = settings.androidRefreshRateMode
                    choice(
                        id = "androidRefreshRate",
                        title = stringResource(Res.string.refresh_rate_title),
                        valueLabel = refreshRateChoices.first { it.id == selectedRefreshRate.name }.label,
                        choices = refreshRateChoices,
                        selectedChoiceId = selectedRefreshRate.name,
                        description = stringResource(Res.string.refresh_rate_description),
                    ) { settings.androidRefreshRateMode = AndroidRefreshRateMode.valueOf(it) }
                }
                choice(
                    id = "densityScaleFactor",
                    title = stringResource(Res.string.display_density),
                    valueLabel = densityChoices.first { it.id == selectedDensity.name }.label,
                    choices = densityChoices,
                    selectedChoiceId = selectedDensity.name,
                    description = stringResource(Res.string.settings_interface_density_summary),
                ) { settings.densityScaleFactor = DensityScale.valueOf(it).value }
                if (host.platform == SettingsPlatform.ANDROID) {
                    switch(
                        id = "enableLandscapeScaling",
                        title = stringResource(Res.string.enable_landscape_scaling),
                        description = stringResource(Res.string.enable_landscape_scaling_desc),
                        checked = settings.enableLandscapeScaling,
                    ) { settings.enableLandscapeScaling = it }
                }
            }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            group("tabs", stringResource(Res.string.appearance_navigation_tabs)) {
                val tabChoices =
                    settings.desktopDefaultOpenTabs().map { tab ->
                        SettingsChoice(
                            tab,
                            stringResource(
                                when (tab) {
                                    "HOME" -> Res.string.home
                                    "SEARCH" -> Res.string.search
                                    "TRACKS" -> Res.string.tracks
                                    "FAVORITES" -> Res.string.favorites
                                    "DOWNLOADS" -> Res.string.downloads
                                    "ARTISTS" -> Res.string.artists
                                    "ALBUMS" -> Res.string.albums
                                    "PLAYLISTS" -> Res.string.playlists
                                    "PODCASTS" -> Res.string.podcasts
                                    else -> Res.string.library
                                },
                            ),
                        )
                    }
                val selectedTab = settings.desktopDefaultOpenTab()
                choice(
                    id = "defaultOpenTab",
                    title = stringResource(Res.string.appearance_default_open_tab),
                    valueLabel = tabChoices.first { it.id == selectedTab }.label,
                    choices = tabChoices,
                    selectedChoiceId = selectedTab,
                    description = stringResource(Res.string.settings_initial_tab_summary),
                ) { settings.updateDefaultOpenTab(it) }

                switch(
                    id = "forceBottomNavBar",
                    title = stringResource(Res.string.force_bottom_navbar),
                    checked = settings.forceBottomNavBar,
                    description = stringResource(Res.string.settings_bottom_navigation_summary),
                ) { settings.forceBottomNavBar = it }
                host.onEditSidebar?.let { onEditSidebar ->
                    action(
                        id = "editSidebar",
                        title = stringResource(Res.string.edit_sidebar),
                        description = stringResource(Res.string.edit_sidebar_summary),
                        enabled = host.editSidebarEnabled,
                        onClick = onEditSidebar,
                    )
                }
            }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            val appLayoutChoices =
                listOf(
                    SettingsChoice(AppLayout.EXPRESS.name, stringResource(Res.string.settings_layout_canvas)),
                    SettingsChoice(AppLayout.FOCUSED.name, stringResource(Res.string.settings_layout_stage)),
                )
            val selectedAppLayout =
                when (settings.appLayout) {
                    AppLayout.COMFORTABLE -> AppLayout.EXPRESS
                    AppLayout.DYNAMIC -> AppLayout.FOCUSED
                    else -> settings.appLayout
                }
            group("desktopLayouts", stringResource(Res.string.settings_layouts)) {
                choice(
                    id = "appLayout",
                    title = stringResource(Res.string.settings_app_layout),
                    valueLabel = appLayoutChoices.first { it.id == selectedAppLayout.name }.label,
                    choices = appLayoutChoices,
                    selectedChoiceId = selectedAppLayout.name,
                    description = stringResource(Res.string.settings_app_layout_summary),
                ) { settings.appLayout = AppLayout.valueOf(it) }
                switch(
                    id = "floatingSearch",
                    title = stringResource(Res.string.settings_floating_search),
                    description = stringResource(Res.string.settings_floating_search_description),
                    checked = settings.floatingSearch,
                ) { settings.floatingSearch = it }
                switch(
                    id = "systemWindowFrame",
                    title = stringResource(Res.string.settings_system_window_frame),
                    description = stringResource(Res.string.settings_system_window_frame_description),
                    checked = settings.enableSystemWindowFrame,
                ) {
                    settings.enableSystemWindowFrame = it
                    host.onSettingChanged(SettingsChangeEffect.RESTART, null)
                }
                switch(
                    id = "disableWaylandScaleFix",
                    title = stringResource(Res.string.settings_disable_wayland_fix),
                    description = stringResource(Res.string.settings_disable_wayland_fix_description),
                    checked = settings.disableWaylandScaleFix,
                ) {
                    settings.disableWaylandScaleFix = it
                    host.onSettingChanged(SettingsChangeEffect.RESTART, null)
                }
                switch(
                    id = "minimizeToTrayOnClose",
                    title = stringResource(Res.string.desktop_minimize_to_tray),
                    description = stringResource(Res.string.desktop_minimize_to_tray_desc),
                    checked = settings.minimizeToTrayOnClose,
                ) { settings.minimizeToTrayOnClose = it }
                switch(
                    id = "desktopTrayToggleOnClick",
                    title = stringResource(Res.string.desktop_tray_toggle_on_click),
                    description =
                        stringResource(
                            if (isDesktopMac()) {
                                Res.string.desktop_tray_toggle_on_click_desc_mac
                            } else {
                                Res.string.desktop_tray_toggle_on_click_desc
                            },
                        ),
                    checked = settings.desktopTrayToggleOnClick,
                ) { settings.desktopTrayToggleOnClick = it }
                switch(
                    id = "showTaskbarProgress",
                    title = stringResource(Res.string.desktop_show_taskbar_progress),
                    description = stringResource(Res.string.desktop_show_taskbar_progress_desc),
                    checked = settings.showTaskbarProgress,
                ) { settings.showTaskbarProgress = it }
            }
            if (host.supportsHyprlandMiniplayerPin) {
                group("desktopMiniplayer", stringResource(Res.string.miniplayer)) {
                    switch(
                        id = "pinMiniplayerOnHyprland",
                        title = stringResource(Res.string.pin_miniplayer_on_hyprland),
                        description = stringResource(Res.string.pin_miniplayer_on_hyprland_description),
                        checked = settings.pinMiniplayerOnHyprland,
                    ) { settings.pinMiniplayerOnHyprland = it }
                }
            }
        }
        if (host.platform != SettingsPlatform.DESKTOP) {
            group("playerAppearance", stringResource(Res.string.appearance_player)) {
                if (SettingsPageId.PLAYER_STYLE in host.availablePages) {
                    navigation(
                        id = "playerStyle",
                        title = stringResource(Res.string.appearance_player_style),
                        destination = SettingsPageId.PLAYER_STYLE,
                        description = stringResource(Res.string.appearance_player_style_description),
                    )
                }
                if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
                    navigation(
                        id = "playerArtwork",
                        title = stringResource(Res.string.artwork),
                        destination = SettingsPageId.PLAYER_ARTWORK,
                        description = stringResource(Res.string.settings_artwork_overview),
                    )
                }
                if (SettingsPageId.MINI_PLAYER_STYLE in host.availablePages) {
                    navigation(
                        id = "miniPlayerStyle",
                        title = stringResource(Res.string.appearance_mini_player),
                        destination = SettingsPageId.MINI_PLAYER_STYLE,
                        description = stringResource(Res.string.settings_mini_player_overview),
                    )
                }
                switch(
                    id = "playVideosInMiniPlayer",
                    title = stringResource(Res.string.appearance_play_videos_in_mini_player),
                    description =
                        stringResource(
                            if (settings.musicVideoPlaybackEnabled) {
                                Res.string.appearance_play_videos_in_mini_player_desc
                            } else {
                                Res.string.mini_player_video_prerequisite
                            },
                        ),
                    enabled = settings.musicVideoPlaybackEnabled,
                    checked = settings.playVideosInMiniPlayer,
                ) { settings.playVideosInMiniPlayer = it }
            }
            group("tabs", stringResource(Res.string.appearance_navigation_tabs)) {
                switch(
                    id = "showHomeTab",
                    title = stringResource(Res.string.appearance_show_home_tab),
                    checked = settings.showBottomNavHome,
                ) {
                    settings.showBottomNavHome = it
                    settings.defaultOpenTab =
                        normalizeDefaultOpenTab(settings.defaultOpenTab, it, settings.showBottomNavSearch, settings.showBottomNavLibrary)
                }
                switch(
                    id = "showSearchTab",
                    title = stringResource(Res.string.appearance_show_search_tab),
                    checked = settings.showBottomNavSearch,
                ) {
                    settings.showBottomNavSearch = it
                    settings.defaultOpenTab =
                        normalizeDefaultOpenTab(settings.defaultOpenTab, settings.showBottomNavHome, it, settings.showBottomNavLibrary)
                }
                switch(
                    id = "showLibraryTab",
                    title = stringResource(Res.string.appearance_show_library_tab),
                    checked = settings.showBottomNavLibrary,
                ) {
                    settings.showBottomNavLibrary = it
                    settings.defaultOpenTab =
                        normalizeDefaultOpenTab(settings.defaultOpenTab, settings.showBottomNavHome, settings.showBottomNavSearch, it)
                }
                val tabChoices =
                    buildList {
                        if (settings.showBottomNavHome) add(SettingsChoice("HOME", stringResource(Res.string.home)))
                        if (settings.showBottomNavSearch) add(SettingsChoice("SEARCH", stringResource(Res.string.search)))
                        if (settings.showBottomNavLibrary) {
                            add(SettingsChoice("LIBRARY", stringResource(Res.string.library)))
                            if (host.platform == SettingsPlatform.ANDROID) {
                                add(SettingsChoice("TRACKS", stringResource(Res.string.tracks)))
                                add(SettingsChoice("FAVORITES", stringResource(Res.string.favorites)))
                            }
                            add(SettingsChoice("DOWNLOADS", stringResource(Res.string.downloads)))
                            add(SettingsChoice("ARTISTS", stringResource(Res.string.artists)))
                            add(SettingsChoice("ALBUMS", stringResource(Res.string.albums)))
                            add(SettingsChoice("PLAYLISTS", stringResource(Res.string.playlists)))
                            if (!settings.hidePodcasts) {
                                add(SettingsChoice("PODCASTS", stringResource(Res.string.podcasts)))
                            }
                        }
                        if (isEmpty()) add(SettingsChoice("MYSTERIOUS", stringResource(Res.string.mysterious_fourth_tab)))
                    }
                val normalized =
                    normalizeDefaultOpenTab(
                        settings.defaultOpenTab,
                        settings.showBottomNavHome,
                        settings.showBottomNavSearch,
                        settings.showBottomNavLibrary,
                        settings.hidePodcasts,
                    )
                choice(
                    id = "defaultOpenTab",
                    title = stringResource(Res.string.appearance_default_open_tab),
                    valueLabel = tabChoices.firstOrNull { it.id == normalized }?.label,
                    choices = tabChoices,
                    selectedChoiceId = normalized,
                    description = stringResource(Res.string.settings_initial_tab_summary),
                ) { settings.updateDefaultOpenTab(it) }
                switch(
                    id = "slimNavigation",
                    title = stringResource(Res.string.appearance_slim_bottom_nav),
                    description = stringResource(Res.string.appearance_slim_bottom_nav_description),
                    checked = settings.slimNavBar,
                    enabled = !settings.floatingNavBar,
                ) { settings.slimNavBar = it }
                switch(
                    id = "floatingNavigation",
                    title = stringResource(Res.string.appearance_floating_bottom_nav),
                    description = stringResource(Res.string.appearance_floating_bottom_nav_description),
                    checked = settings.floatingNavBar,
                ) { settings.floatingNavBar = it }
                if (host.platform == SettingsPlatform.ANDROID) {
                    switch(
                        id = "floatingTopBar",
                        title = stringResource(Res.string.appearance_floating_top_bar),
                        description = stringResource(Res.string.appearance_floating_top_bar_description),
                        checked = settings.floatingTopBar,
                    ) { settings.floatingTopBar = it }
                }
                if (host.platform == SettingsPlatform.ANDROID) {
                    switch(
                        id = "forceBottomNavBar",
                        title = stringResource(Res.string.force_bottom_navbar),
                        checked = settings.forceBottomNavBar,
                        description = stringResource(Res.string.settings_bottom_navigation_summary),
                    ) { settings.forceBottomNavBar = it }
                    switch(
                        id = "voiceSearch",
                        title = stringResource(Res.string.voice_search),
                        description = stringResource(Res.string.voice_search_setting_desc),
                        checked = settings.voiceSearchEnabled,
                    ) { settings.voiceSearchEnabled = it }
                }
            }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            group("playerAppearance", stringResource(Res.string.appearance_player)) {
                if (SettingsPageId.PLAYER_STYLE in host.availablePages) {
                    navigation(
                        id = "playerStyle",
                        title = stringResource(Res.string.appearance_player_style),
                        destination = SettingsPageId.PLAYER_STYLE,
                        description = stringResource(Res.string.appearance_player_style_description),
                    )
                }
                if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
                    navigation(
                        id = "playerArtwork",
                        title = stringResource(Res.string.artwork),
                        destination = SettingsPageId.PLAYER_ARTWORK,
                        description = stringResource(Res.string.settings_artwork_overview),
                    )
                }
            }
        }
        if (host.platform != SettingsPlatform.DESKTOP) {
            group("gestures", stringResource(Res.string.song_gestures)) {
                // Applies to both the player artwork swipe and the mini player swipe.
                inlineSlider(
                    id = "swipeSensitivity",
                    title = stringResource(Res.string.appearance_mini_player_swipe_sensitivity),
                    valueLabel = "${settings.swipeSensitivity.roundToInt()}${stringResource(Res.string.percent_symbol)}",
                    value = settings.swipeSensitivity,
                    defaultValue = settings.defaultValue(settings::swipeSensitivity),
                    range = 0f..100f,
                    steps = 99,
                    description = stringResource(Res.string.settings_swipe_sensitivity_summary),
                ) { settings.swipeSensitivity = it }
                switch(
                    id = "swipeThumbnail",
                    title = stringResource(Res.string.appearance_enable_swipe_to_change_track),
                    checked = settings.swipeThumbnail,
                ) { settings.swipeThumbnail = it }
                switch(
                    id = "swipeToSong",
                    title = stringResource(Res.string.appearance_swipe_song_gesture),
                    description = stringResource(Res.string.appearance_swipe_song_gesture_description),
                    checked = settings.swipeToSong,
                ) { settings.swipeToSong = it }
                switch(
                    id = "swipeToRemoveSong",
                    title = stringResource(Res.string.appearance_swipe_song_gesture_playlists),
                    description = stringResource(Res.string.appearance_swipe_song_gesture_playlists_description),
                    checked = settings.swipeToRemoveSong,
                ) { settings.swipeToRemoveSong = it }
                switch(
                    id = "swipeToRemoveFromQueue",
                    title = stringResource(Res.string.appearance_swipe_song_gesture_queue),
                    description = stringResource(Res.string.appearance_swipe_song_gesture_queue_description),
                    checked = settings.swipeToRemoveFromQueue,
                ) { settings.swipeToRemoveFromQueue = it }
            }
        }
        if (host.platform != SettingsPlatform.DESKTOP) {
            group("misc", stringResource(Res.string.appearance_misc)) {
                switch(
                    id = "haptics",
                    title = stringResource(Res.string.appearance_enable_haptic_feedback),
                    description = stringResource(Res.string.appearance_enable_haptic_feedback_description),
                    checked = settings.enableHapticFeedback,
                ) { settings.enableHapticFeedback = it }
            }
        }
    }

    if (SettingsPageId.FONTS in host.availablePages && (host.fontPrimaryActions.isNotEmpty() || host.fontDownloadActions.isNotEmpty())) {
        page(
            id = SettingsPageId.FONTS,
            title = stringResource(Res.string.fonts),
            subtitle = stringResource(Res.string.settings_fonts_overview),
            icon = MelogistIcons.Outlined.Tune,
            tone = SettingsTone.ORANGE,
        ) {
            if (host.fontPrimaryActions.isNotEmpty()) {
                group("fonts", stringResource(Res.string.fonts)) {
                    host.fontPrimaryActions.forEach { item ->
                        action(
                            item.id,
                            item.title,
                            item.description,
                            confirmationMessage = item.confirmationMessage,
                            enabled = item.enabled,
                            onClick = item.onClick,
                        )
                    }
                }
            }
            if (host.fontDownloadActions.isNotEmpty()) {
                group("downloads", stringResource(Res.string.app_font_downloads)) {
                    host.fontDownloadActions.forEach { item ->
                        action(
                            item.id,
                            item.title,
                            item.description,
                            confirmationMessage = item.confirmationMessage,
                            enabled = item.enabled,
                            onClick = item.onClick,
                        )
                    }
                }
            }
        }
    }

    if (SettingsPageId.PLAYER_STYLE in host.availablePages) {
        val thumbnailChoices =
            listOf(
                SettingsChoice(PlayerThumbnailStyle.COMPACT.name, stringResource(Res.string.compact_rounded)),
                SettingsChoice(PlayerThumbnailStyle.FULLSCREEN.name, stringResource(Res.string.full_screen)),
                SettingsChoice(PlayerThumbnailStyle.CASSETTE.name, "Melogist Tape"),
                SettingsChoice(PlayerThumbnailStyle.RING.name, "Melogist Ring"),
            )
        val selectedThumbnailStyle =
            settings.playerThumbnailStyle.takeIf { style -> thumbnailChoices.any { it.id == style.name } }
                ?: PlayerThumbnailStyle.COMPACT
        val playerTypeChoices =
            listOf(
                SettingsChoice(PlayerType.MODERN.name, stringResource(Res.string.player_type_modern)),
                SettingsChoice(PlayerType.VINTAGE.name, stringResource(Res.string.player_type_vintage)),
                SettingsChoice(PlayerType.CLASSIC.name, stringResource(Res.string.player_type_classic)),
            )
        val selectedPlayerType = settings.playerType
        val playerBackgroundChoices =
            buildList {
                add(SettingsChoice(PlayerBackgroundStyle.BLURRED_ARTWORK.name, stringResource(Res.string.blurred_artwork)))
                add(SettingsChoice(PlayerBackgroundStyle.SOLID.name, stringResource(Res.string.settings_solid)))
                add(SettingsChoice(PlayerBackgroundStyle.GRADIENT.name, stringResource(Res.string.gradient)))
                add(SettingsChoice(PlayerBackgroundStyle.ANIMATED_GRADIENT.name, stringResource(Res.string.animated_gradient)))
                add(SettingsChoice(PlayerBackgroundStyle.LIQUID.name, stringResource(Res.string.liquid)))
            }
        val selectedBackground = settings.playerBackgroundStyle
        val selectedSliderStyle =
            when (settings.sliderStyle) {
                SliderStyle.LINEAR -> SliderStyle.SLIM
                SliderStyle.LINEAR_WAVY -> SliderStyle.WAVY
                else -> settings.sliderStyle
            }
        val sliderChoices = sliderStyleChoices()
        page(
            id = SettingsPageId.PLAYER_STYLE,
            title = stringResource(Res.string.appearance_player_style),
            subtitle = stringResource(Res.string.appearance_player_style_description),
            icon = MelogistIcons.Outlined.Tune,
            tone = SettingsTone.ROSE,
        ) {
            group("layout", stringResource(Res.string.layout)) {
                if (host.platform != SettingsPlatform.DESKTOP) {
                    switch(
                        id = "showPlayerCastButton",
                        title = stringResource(Res.string.show_player_cast_button),
                        checked = settings.showPlayerCastButton,
                        enabled = settings.castEnabled,
                        description = stringResource(Res.string.settings_player_control_summary),
                    ) { settings.showPlayerCastButton = it }
                    videoPlaybackSettings(host)
                    switch(
                        id = "showPlayerVideoButton",
                        title = stringResource(Res.string.show_player_video_button),
                        checked = settings.showPlayerVideoButton,
                        enabled = settings.musicVideoPlaybackEnabled,
                        description = stringResource(Res.string.settings_player_control_summary),
                    ) { settings.showPlayerVideoButton = it }
                }

                choice(
                    id = "playerThumbnailStyle",
                    title = stringResource(Res.string.player_thumbnail_style),
                    valueLabel = thumbnailChoices.first { it.id == selectedThumbnailStyle.name }.label,
                    choices = thumbnailChoices,
                    selectedChoiceId = selectedThumbnailStyle.name,
                    description = stringResource(Res.string.settings_thumbnail_shape_summary),
                ) { selected ->
                    val style = PlayerThumbnailStyle.valueOf(selected)
                    settings.playerThumbnailStyle = style
                }
                choice(
                    id = "playerType",
                    title = stringResource(Res.string.player_type),
                    description = stringResource(Res.string.settings_player_layout_summary),
                    valueLabel =
                        playerTypeChoices.firstOrNull { it.id == selectedPlayerType.name }?.label ?: playerTypeChoices.first().label,
                    choices = playerTypeChoices,
                    selectedChoiceId = selectedPlayerType.name,
                ) {
                    val type = PlayerType.valueOf(it)
                    settings.playerType = type
                    if (type == PlayerType.CLASSIC) {
                        settings.monochromePlayerControls = true
                    }
                }
                // The desktop player has its own layout.
                if (host.platform != SettingsPlatform.DESKTOP) {
                    switch(
                        id = "playerActionsAtBottom",
                        title = stringResource(Res.string.player_actions_at_bottom),
                        description = stringResource(Res.string.player_actions_at_bottom_description),
                        checked = settings.playerActionsAtBottom,
                        enabled = selectedPlayerType != PlayerType.CLASSIC,
                    ) { settings.playerActionsAtBottom = it }
                    if (showPlayerButtonsSettings) {
                        navigation(
                            id = "playerBottomButtons",
                            title = stringResource(Res.string.player_bottom_buttons),
                            destination = SettingsPageId.PLAYER_BUTTONS,
                            description = stringResource(Res.string.player_bottom_buttons_description),
                            enabled = selectedPlayerType != PlayerType.CLASSIC,
                        )
                    }
                }
                if (host.platform != SettingsPlatform.DESKTOP) {
                    switch(
                        id = "immersivePlayer",
                        title = stringResource(Res.string.immersive_player),
                        description = stringResource(Res.string.immersive_player_description),
                        checked = settings.immersivePlayer,
                    ) { settings.immersivePlayer = it }
                }
                if (selectedPlayerType == PlayerType.MODERN) {
                    switch(
                        id = "roundedPlayButton",
                        title = stringResource(Res.string.use_rounded_rect_play_button),
                        checked = settings.useRoundedRectPlayButton,
                    ) { settings.useRoundedRectPlayButton = it }
                }
                switch(
                    id = "monochromePlayerControls",
                    title = stringResource(Res.string.monochrome_player_controls),
                    description = stringResource(Res.string.monochrome_player_controls_description),
                    checked = settings.monochromePlayerControls,
                ) { settings.monochromePlayerControls = it }
                if (host.platform == SettingsPlatform.DESKTOP) {
                    switch(
                        id = "cropAlbumArt",
                        title = stringResource(Res.string.settings_crop_album_art),
                        description = stringResource(Res.string.settings_crop_album_art_description),
                        checked = settings.cropAlbumArt,
                    ) { settings.cropAlbumArt = it }
                    switch(
                        id = "swapPlayerControls",
                        title = stringResource(Res.string.settings_swap_player_controls),
                        description = stringResource(Res.string.settings_swap_player_controls_description),
                        checked = settings.swapPlayerControls,
                    ) { settings.swapPlayerControls = it }
                }
            }
            group("background", stringResource(Res.string.background)) {
                choice(
                    id = "playerBackground",
                    title = stringResource(Res.string.player_background_style),
                    valueLabel = playerBackgroundChoices.first { it.id == selectedBackground.name }.label,
                    choices = playerBackgroundChoices,
                    selectedChoiceId = selectedBackground.name,
                ) { settings.playerBackgroundStyle = PlayerBackgroundStyle.valueOf(it) }
            }
            group("progress", stringResource(Res.string.progress_bar)) {
                choice(
                    id = "sliderStyle",
                    title = stringResource(Res.string.slider_style),
                    valueLabel = sliderChoices.firstOrNull { it.id == selectedSliderStyle.name }?.label ?: sliderChoices.first().label,
                    choices = sliderChoices,
                    selectedChoiceId = selectedSliderStyle.name,
                ) { selected ->
                    val newStyle =
                        when (SliderStyle.valueOf(selected)) {
                            SliderStyle.WAVY -> SliderStyle.LINEAR_WAVY
                            SliderStyle.SLIM -> SliderStyle.LINEAR
                            else -> SliderStyle.valueOf(selected)
                        }
                    settings.sliderStyle = newStyle
                }
                inlineSlider(
                    id = "sliderThickness",
                    enabled = !selectedSliderStyle.isStock && selectedSliderStyle != SliderStyle.METRO,
                    title = stringResource(Res.string.slider_track_thickness),
                    valueLabel = settings.sliderTrackThicknessDp.roundToInt().toString(),
                    value = settings.sliderTrackThicknessDp.coerceIn(2f, 10f),
                    defaultValue = settings.defaultValue(settings::sliderTrackThicknessDp),
                    range = 2f..10f,
                    steps = 7,
                ) { settings.sliderTrackThicknessDp = it.roundToInt().toFloat() }
                if (settings.metroEasterEggUnlocked) {
                    switch(
                        id = "metroEasterEgg",
                        title = stringResource(Res.string.metro_easter_egg_title),
                        description = stringResource(Res.string.metro_easter_egg_description),
                        checked = selectedSliderStyle == SliderStyle.METRO,
                    ) { enabled ->
                        settings.sliderStyle = if (enabled) SliderStyle.METRO else SliderStyle.DEFAULT
                    }
                }
            }
        }
    }

    if (SettingsPageId.PERFORMANCE in host.availablePages) {
        val confirm = remember { mutableStateOf(false) }
        val samples = Extra.samples()
        val choice = settings.performanceChoice
        val mask = choice.main
        val supported = PerformancePolicy.eligible(host.performanceThermal)
        page(
            id = SettingsPageId.PERFORMANCE,
            title = stringResource(Res.string.perf_title),
            icon = MelogistIcons.Outlined.Tune,
            tone = SettingsTone.ORANGE,
        ) {
            group("perfMaster", stringResource(Res.string.perf_title)) {
                mainSwitch(
                    id = "perfAll",
                    title = stringResource(Res.string.perf_master),
                    description = stringResource(if (choice.mixed(supported)) Res.string.perf_mixed else Res.string.perf_summary),
                    checked = choice.all(supported),
                ) { settings.performanceChoice = settings.performanceChoice.bulk(supported, it) }
            }
            group("perf_startup", stringResource(Res.string.perf_group_startup)) {
                switch(
                    id = "perf_asyncicon",
                    title = stringResource(Res.string.perf_asyncicon),
                    description = stringResource(Res.string.perf_asyncicon_info),
                    checked = choice.more and Extra.asyncIcon != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.asyncIcon, it) }
                switch(
                    id = "perf_front",
                    title = stringResource(Res.string.perf_front),
                    description = stringResource(Res.string.perf_front_info),
                    checked = choice.more and Extra.front != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.front, it) }
                switch(
                    id = "perf_lazyart",
                    title = stringResource(Res.string.perf_lazyart),
                    description = stringResource(Res.string.perf_lazyart_info),
                    checked = choice.more and Extra.lazyArt != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.lazyArt, it) }
                switch(
                    id = "perf_fast",
                    title = stringResource(Res.string.perf_fast),
                    description = stringResource(Res.string.perf_fast_info),
                    checked = choice.more and Extra.fast != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.fast, it) }
                switch(
                    id = "perf_home",
                    title = stringResource(Res.string.perf_home),
                    description = stringResource(Res.string.perf_home_info),
                    checked = mask and PerformancePolicy.home != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.home, it) }
                switch(
                    id = "perf_shelves",
                    title = stringResource(Res.string.perf_shelves),
                    description = stringResource(Res.string.perf_shelves_info),
                    checked = mask and PerformancePolicy.shelves.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.shelves.toLong(), it) }
                switch(
                    id = "perf_defer",
                    title = stringResource(Res.string.perf_defer),
                    description = stringResource(Res.string.perf_defer_info),
                    checked = mask and PerformancePolicy.defer.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.defer.toLong(), it) }
            }
            group("perf_display", stringResource(Res.string.perf_group_display)) {
                switch(
                    id = "perf_widgets",
                    title = stringResource(Res.string.perf_widgets),
                    description = stringResource(Res.string.perf_widgets_info),
                    checked = mask and PerformancePolicy.widgets != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.widgets, it) }
                switch(
                    id = "perf_hz",
                    title = stringResource(Res.string.perf_hz),
                    description = stringResource(Res.string.perf_hz_info),
                    checked = mask and PerformancePolicy.hz != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.hz, it) }
                switch(
                    id = "perf_glyph",
                    title = stringResource(Res.string.perf_glyph),
                    description = stringResource(Res.string.perf_glyph_info),
                    checked = mask and PerformancePolicy.glyph != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.glyph, it) }
                switch(
                    id = "perf_settle",
                    title = stringResource(Res.string.perf_settle),
                    description = stringResource(Res.string.perf_settle_info),
                    checked = mask and PerformancePolicy.settle != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.settle, it) }
                switch(
                    id = "perf_brushes",
                    title = stringResource(Res.string.perf_brushes),
                    description = stringResource(Res.string.perf_brushes_info),
                    checked = mask and PerformancePolicy.brushes.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.brushes.toLong(), it) }
                switch(
                    id = "perf_outlines",
                    title = stringResource(Res.string.perf_outlines),
                    description = stringResource(Res.string.perf_outlines_info),
                    checked = mask and PerformancePolicy.outlines.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.outlines.toLong(), it) }
                switch(
                    id = "perf_colors",
                    title = stringResource(Res.string.perf_colors),
                    description = stringResource(Res.string.perf_colors_info),
                    checked = mask and PerformancePolicy.colors.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.colors.toLong(), it) }
            }
            group("perf_images", stringResource(Res.string.perf_group_images)) {
                switch(
                    id = "perf_offlineart",
                    title = stringResource(Res.string.perf_offlineart),
                    description = stringResource(Res.string.perf_offlineart_info),
                    checked = choice.more and Extra.offlineArt != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.offlineArt, it) }
                switch(
                    id = "perf_decode",
                    title = stringResource(Res.string.perf_decode),
                    description = stringResource(Res.string.perf_decode_info),
                    checked = choice.more and Extra.decode != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.decode, it) }
                switch(
                    id = "perf_resolution",
                    title = stringResource(Res.string.perf_resolution),
                    description = stringResource(Res.string.perf_resolution_info),
                    checked = choice.more and Extra.resolution != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.resolution, it) }
                switch(
                    id = "perf_disk",
                    title = stringResource(Res.string.perf_disk),
                    description = stringResource(Res.string.perf_disk_info),
                    checked = mask and PerformancePolicy.disk != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.disk, it) }
                switch(
                    id = "perf_mem",
                    title = stringResource(Res.string.perf_mem),
                    description = stringResource(Res.string.perf_mem_info),
                    checked = mask and PerformancePolicy.mem != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.mem, it) }
                switch(
                    id = "perf_sized",
                    title = stringResource(Res.string.perf_sized),
                    description = stringResource(Res.string.perf_sized_info),
                    checked = mask and PerformancePolicy.sized != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.sized, it) }
                switch(
                    id = "perf_dedup",
                    title = stringResource(Res.string.perf_dedup),
                    description = stringResource(Res.string.perf_dedup_info),
                    checked = mask and PerformancePolicy.dedup.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.dedup.toLong(), it) }
                switch(
                    id = "perf_queue",
                    title = stringResource(Res.string.perf_queue),
                    description = stringResource(Res.string.perf_queue_info),
                    checked = mask and PerformancePolicy.queue.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.queue.toLong(), it) }
                switch(
                    id = "perf_preload",
                    title = stringResource(Res.string.perf_preload),
                    description = stringResource(Res.string.perf_preload_info),
                    checked = mask and PerformancePolicy.preload.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.preload.toLong(), it) }
                switch(
                    id = "perf_scroll",
                    title = stringResource(Res.string.perf_scroll),
                    description = stringResource(Res.string.perf_scroll_info),
                    checked = mask and PerformancePolicy.scroll.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.scroll.toLong(), it) }
            }
            group("perf_memory", stringResource(Res.string.perf_group_memory)) {
                switch(
                    id = "perf_priority",
                    title = stringResource(Res.string.perf_priority),
                    description = stringResource(Res.string.perf_priority_info),
                    checked = mask and PerformancePolicy.priority != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.priority, it) }
                switch(
                    id = "perf_merge",
                    title = stringResource(Res.string.perf_merge),
                    description = stringResource(Res.string.perf_merge_info),
                    checked = mask and PerformancePolicy.merge != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.merge, it) }
                switch(
                    id = "perf_expired",
                    title = stringResource(Res.string.perf_expired),
                    description = stringResource(Res.string.perf_expired_info),
                    checked = mask and PerformancePolicy.expired != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.expired, it) }
                switch(
                    id = "perf_canonical",
                    title = stringResource(Res.string.perf_canonical),
                    description = stringResource(Res.string.perf_canonical_info),
                    checked = mask and PerformancePolicy.canonical != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.canonical, it) }
                switch(
                    id = "perf_small",
                    title = stringResource(Res.string.perf_small),
                    description = stringResource(Res.string.perf_small_info),
                    checked = mask and PerformancePolicy.small.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.small.toLong(), it) }
                switch(
                    id = "perf_cores",
                    title = stringResource(Res.string.perf_cores),
                    description = stringResource(Res.string.perf_cores_info),
                    checked = mask and PerformancePolicy.cores.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.cores.toLong(), it) }
                switch(
                    id = "perf_coalesce",
                    title = stringResource(Res.string.perf_coalesce),
                    description = stringResource(Res.string.perf_coalesce_info),
                    checked = mask and PerformancePolicy.coalesce.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.coalesce.toLong(), it) }
                switch(
                    id = "perf_pressure",
                    title = stringResource(Res.string.perf_pressure),
                    description = stringResource(Res.string.perf_pressure_info),
                    checked = mask and PerformancePolicy.pressure.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.pressure.toLong(), it) }
                switch(
                    id = "perf_ram",
                    title = stringResource(Res.string.perf_ram),
                    description = stringResource(Res.string.perf_ram_info),
                    checked = mask and PerformancePolicy.ram.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.ram.toLong(), it) }
                switch(
                    id = "perf_lists",
                    title = stringResource(Res.string.perf_lists),
                    description = stringResource(Res.string.perf_lists_info),
                    checked = mask and PerformancePolicy.lists.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.lists.toLong(), it) }
            }
            group("perf_power", stringResource(Res.string.perf_group_power)) {
                switch(
                    id = "perf_presence",
                    title = stringResource(Res.string.perf_presence),
                    description = stringResource(Res.string.perf_presence_info),
                    checked = choice.more and Extra.presence != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.presence, it) }
                switch(
                    id = "perf_refresh",
                    title = stringResource(Res.string.perf_refresh),
                    description = stringResource(Res.string.perf_refresh_info),
                    checked = mask and PerformancePolicy.refresh != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.refresh, it) }
                switch(
                    id = "perf_charge",
                    title = stringResource(Res.string.perf_charge),
                    description = stringResource(Res.string.perf_charge_info),
                    checked = mask and PerformancePolicy.charge != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.charge, it) }
                switch(
                    id = "perf_batterylow",
                    title = stringResource(Res.string.perf_batterylow),
                    description = stringResource(Res.string.perf_batterylow_info),
                    checked = mask and PerformancePolicy.batteryLow != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.batteryLow, it) }
                switch(
                    id = "perf_batch",
                    title = stringResource(Res.string.perf_batch),
                    description = stringResource(Res.string.perf_batch_info),
                    checked = mask and PerformancePolicy.batch != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.batch, it) }
                switch(
                    id = "perf_saver",
                    title = stringResource(Res.string.perf_saver),
                    description = stringResource(Res.string.perf_saver_info),
                    checked = mask and PerformancePolicy.saver != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.saver, it) }
                switch(
                    id = "perf_repair",
                    title = stringResource(Res.string.perf_repair),
                    description = stringResource(Res.string.perf_repair_info),
                    checked = mask and PerformancePolicy.repair != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.repair, it) }
                switch(
                    id = "perf_screen",
                    title = stringResource(Res.string.perf_screen),
                    description = stringResource(Res.string.perf_screen_info),
                    checked = mask and PerformancePolicy.screen.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.screen.toLong(), it) }
                switch(
                    id = "perf_battery",
                    title = stringResource(Res.string.perf_battery),
                    description = stringResource(Res.string.perf_battery_info),
                    checked = mask and PerformancePolicy.battery.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.battery.toLong(), it) }
                if (host.performanceThermal) {
                    switch(
                        id = "perf_thermal",
                        title = stringResource(Res.string.perf_thermal),
                        description = stringResource(Res.string.perf_thermal_info),
                        checked = mask and PerformancePolicy.thermal.toLong() != 0L,
                    ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.thermal.toLong(), it) }
                }
            }
            group("perf_audio", stringResource(Res.string.perf_group_audio)) {
                switch(
                    id = "perf_background",
                    title = stringResource(Res.string.perf_background),
                    description = stringResource(Res.string.perf_background_info),
                    checked = choice.more and Extra.background != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.background, it) }
                switch(
                    id = "perf_direct",
                    title = stringResource(Res.string.perf_direct),
                    description = stringResource(Res.string.perf_direct_info),
                    checked = mask and PerformancePolicy.direct != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.direct, it) }
                switch(
                    id = "perf_seek",
                    title = stringResource(Res.string.perf_seek),
                    description = stringResource(Res.string.perf_seek_info),
                    checked = mask and PerformancePolicy.seek != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.seek, it) }
                switch(
                    id = "perf_next",
                    title = stringResource(Res.string.perf_next),
                    description = stringResource(Res.string.perf_next_info),
                    checked = mask and PerformancePolicy.next != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.next, it) }
                switch(
                    id = "perf_bytes",
                    title = stringResource(Res.string.perf_bytes),
                    description = stringResource(Res.string.perf_bytes_info),
                    checked = mask and PerformancePolicy.bytes != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.bytes, it) }
                switch(
                    id = "perf_bursts",
                    title = stringResource(Res.string.perf_bursts),
                    description = stringResource(Res.string.perf_bursts_info),
                    checked = mask and PerformancePolicy.bursts != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.bursts, it) }
                switch(
                    id = "perf_media",
                    title = stringResource(Res.string.perf_media),
                    description = stringResource(Res.string.perf_media_info),
                    checked = mask and PerformancePolicy.media.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.media.toLong(), it) }
            }
            group("perf_network", stringResource(Res.string.perf_group_network)) {
                switch(
                    id = "perf_albumhit",
                    title = stringResource(Res.string.perf_albumhit),
                    description = stringResource(Res.string.perf_albumhit_info),
                    checked = choice.more and Extra.albumHit != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.albumHit, it) }
                switch(
                    id = "perf_searchhit",
                    title = stringResource(Res.string.perf_searchhit),
                    description = stringResource(Res.string.perf_searchhit_info),
                    checked = choice.more and Extra.searchHit != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.searchHit, it) }
                switch(
                    id = "perf_metabatch",
                    title = stringResource(Res.string.perf_metabatch),
                    description = stringResource(Res.string.perf_metabatch_info),
                    checked = choice.more and Extra.metaBatch != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.metaBatch, it) }
                switch(
                    id = "perf_photo",
                    title = stringResource(Res.string.perf_photo),
                    description = stringResource(Res.string.perf_photo_info),
                    checked = mask and PerformancePolicy.photo != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.photo, it) }
                switch(
                    id = "perf_artist",
                    title = stringResource(Res.string.perf_artist),
                    description = stringResource(Res.string.perf_artist_info),
                    checked = mask and PerformancePolicy.artist != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.artist, it) }
                switch(
                    id = "perf_retry",
                    title = stringResource(Res.string.perf_retry),
                    description = stringResource(Res.string.perf_retry_info),
                    checked = mask and PerformancePolicy.retry != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.retry, it) }
                switch(
                    id = "perf_validators",
                    title = stringResource(Res.string.perf_validators),
                    description = stringResource(Res.string.perf_validators_info),
                    checked = mask and PerformancePolicy.validators.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.validators.toLong(), it) }
                switch(
                    id = "perf_canvas",
                    title = stringResource(Res.string.perf_canvas),
                    description = stringResource(Res.string.perf_canvas_info),
                    checked = mask and PerformancePolicy.canvas.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.canvas.toLong(), it) }
                switch(
                    id = "perf_counts",
                    title = stringResource(Res.string.perf_counts),
                    description = stringResource(Res.string.perf_counts_info),
                    checked = mask and PerformancePolicy.counts.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.counts.toLong(), it) }
                switch(
                    id = "perf_fresh",
                    title = stringResource(Res.string.perf_fresh),
                    description = stringResource(Res.string.perf_fresh_info),
                    checked = mask and PerformancePolicy.fresh.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.fresh.toLong(), it) }
                switch(
                    id = "perf_schedule",
                    title = stringResource(Res.string.perf_schedule),
                    description = stringResource(Res.string.perf_schedule_info),
                    checked = mask and PerformancePolicy.schedule.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.schedule.toLong(), it) }
                switch(
                    id = "perf_metered",
                    title = stringResource(Res.string.perf_metered),
                    description = stringResource(Res.string.perf_metered_info),
                    checked = mask and PerformancePolicy.metered.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.metered.toLong(), it) }
            }
            group("perf_storage", stringResource(Res.string.perf_group_storage)) {
                switch(
                    id = "perf_prefixindex",
                    title = stringResource(Res.string.perf_prefixindex),
                    description = stringResource(Res.string.perf_prefixindex_info),
                    checked = choice.more and Extra.prefixIndex != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.prefixIndex, it) }
                switch(
                    id = "perf_querybind",
                    title = stringResource(Res.string.perf_querybind),
                    description = stringResource(Res.string.perf_querybind_info),
                    checked = choice.more and Extra.queryBind != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.queryBind, it) }
                switch(
                    id = "perf_audit",
                    title = stringResource(Res.string.perf_audit),
                    description = stringResource(Res.string.perf_audit_info),
                    checked = choice.more and Extra.audit != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.audit, it) }
                switch(
                    id = "perf_partials",
                    title = stringResource(Res.string.perf_partials),
                    description = stringResource(Res.string.perf_partials_info),
                    checked = choice.more and Extra.partials != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.partials, it) }
                switch(
                    id = "perf_increment",
                    title = stringResource(Res.string.perf_increment),
                    description = stringResource(Res.string.perf_increment_info),
                    checked = mask and PerformancePolicy.increment != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.increment, it) }
                switch(
                    id = "perf_prune",
                    title = stringResource(Res.string.perf_prune),
                    description = stringResource(Res.string.perf_prune_info),
                    checked = mask and PerformancePolicy.prune != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.prune, it) }
                switch(
                    id = "perf_preview",
                    title = stringResource(Res.string.perf_preview),
                    description = stringResource(Res.string.perf_preview_info),
                    checked = mask and PerformancePolicy.preview != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.preview, it) }
                switch(
                    id = "perf_space",
                    title = stringResource(Res.string.perf_space),
                    description = stringResource(Res.string.perf_space_info),
                    checked = mask and PerformancePolicy.space.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.space.toLong(), it) }
                switch(
                    id = "perf_budget",
                    title = stringResource(Res.string.perf_budget),
                    description = stringResource(Res.string.perf_budget_info),
                    checked = mask and PerformancePolicy.budget.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.budget.toLong(), it) }
            }
            group("perf_lyrics_group", stringResource(Res.string.perf_group_lyrics)) {
                switch(
                    id = "perf_normalize",
                    title = stringResource(Res.string.perf_normalize),
                    description = stringResource(Res.string.perf_normalize_info),
                    checked = mask and PerformancePolicy.normalize != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.normalize, it) }
                switch(
                    id = "perf_prefetch",
                    title = stringResource(Res.string.perf_prefetch),
                    description = stringResource(Res.string.perf_prefetch_info),
                    checked = mask and PerformancePolicy.prefetch != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.prefetch, it) }
                switch(
                    id = "perf_word",
                    title = stringResource(Res.string.perf_word),
                    description = stringResource(Res.string.perf_word_info),
                    checked = mask and PerformancePolicy.word.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.word.toLong(), it) }
                switch(
                    id = "perf_times",
                    title = stringResource(Res.string.perf_times),
                    description = stringResource(Res.string.perf_times_info),
                    checked = mask and PerformancePolicy.times.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.times.toLong(), it) }
                switch(
                    id = "perf_context",
                    title = stringResource(Res.string.perf_context),
                    description = stringResource(Res.string.perf_context_info),
                    checked = mask and PerformancePolicy.context.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.context.toLong(), it) }
                switch(
                    id = "perf_lyrics",
                    title = stringResource(Res.string.perf_lyrics),
                    description = stringResource(Res.string.perf_lyrics_info),
                    checked = mask and PerformancePolicy.lyrics.toLong() != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.lyrics.toLong(), it) }
            }
            group("perf_diagnostics", stringResource(Res.string.perf_group_diagnostics)) {
                switch(
                    id = "perf_recoverpart",
                    title = stringResource(Res.string.perf_recoverpart),
                    description = stringResource(Res.string.perf_recoverpart_info),
                    checked = choice.more and Extra.recoverPart != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.recoverPart, it) }
                switch(
                    id = "perf_heap",
                    title = stringResource(Res.string.perf_heap),
                    description = stringResource(Res.string.perf_heap_info) + "\n" + stringResource(Res.string.perf_heap_value, samples.heapMb?.toString() ?: "—"),
                    checked = choice.more and Extra.heap != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.heap, it) }
                switch(
                    id = "perf_startuptime",
                    title = stringResource(Res.string.perf_startuptime),
                    description = stringResource(Res.string.perf_startuptime_info) + "\n" + stringResource(Res.string.perf_startuptime_value, samples.startup?.toString() ?: "—"),
                    checked = choice.more and Extra.startupTime != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.startupTime, it) }
                switch(
                    id = "perf_health",
                    title = stringResource(Res.string.perf_health),
                    description = stringResource(Res.string.perf_health_info) + "\n" + stringResource(Res.string.perf_health_value, samples.pressure.toString()),
                    checked = choice.more and Extra.health != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.health, it) }
                switch(
                    id = "perf_history",
                    title = stringResource(Res.string.perf_history),
                    description = stringResource(Res.string.perf_history_info) + "\n" + stringResource(Res.string.perf_history_value, samples.durations.joinToString().ifEmpty { "—" }),
                    checked = choice.more and Extra.history != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.history, it) }
                switch(
                    id = "perf_monitor",
                    title = stringResource(Res.string.perf_monitor),
                    description = stringResource(Res.string.perf_monitor_info) + "\n" + stringResource(Res.string.perf_monitor_value, samples.hits.toString(), samples.misses.toString()),
                    checked = choice.more and Extra.monitor != 0,
                ) { settings.performanceChoice = settings.performanceChoice.withExtra(Extra.monitor, it) }
                switch(
                    id = "perf_integrity",
                    title = stringResource(Res.string.perf_integrity),
                    description = stringResource(Res.string.perf_integrity_info),
                    checked = mask and PerformancePolicy.integrity != 0L,
                ) { settings.performanceChoice = settings.performanceChoice.withMain(PerformancePolicy.integrity, it) }
            }
            group("perfRestore", stringResource(Res.string.perf_restore)) {
                action(id = "perfDefaults", title = stringResource(Res.string.perf_reset)) { confirm.value = true }
            }
        }
        if (confirm.value) {
            SettingsConfirmDialog(
                title = stringResource(Res.string.perf_question),
                message = stringResource(Res.string.perf_message),
                confirmLabel = stringResource(Res.string.perf_restore),
                onConfirm = {
                    settings.performanceChoice = PerformanceChoice.defaults
                    confirm.value = false
                },
                onDismiss = { confirm.value = false },
            )
        }
    }
    if (showPlayerButtonsSettings) {
        page(
            id = SettingsPageId.PLAYER_BUTTONS,
            title = stringResource(Res.string.player_bottom_buttons),
            subtitle = stringResource(Res.string.player_bottom_buttons_description),
            icon = MelogistIcons.Outlined.Tune,
            tone = SettingsTone.ROSE,
        ) {
            group("buttons", stringResource(Res.string.drag_to_reorder)) {
                custom(
                    id = "playerBottomButtonOrder",
                    title = stringResource(Res.string.player_bottom_buttons),
                ) { onSettingValueChanged ->
                    PlayerBottomButtonsSetting(host.platform, onSettingValueChanged)
                }
                // With the actions at the bottom, this page also shows the Cast and Video switches.
                val resetsVideo = settings.playerActionsAtBottom
                val resetsCast = resetsVideo && host.platform == SettingsPlatform.ANDROID
                action(
                    id = "resetPlayerBottomButtons",
                    title = stringResource(Res.string.settings_reset_to_default),
                    enabled =
                        settings.playerBottomButtons != PlayerBottomButtons.Default ||
                            (resetsVideo && !settings.showPlayerVideoButton) ||
                            (resetsCast && !settings.showPlayerCastButton),
                ) {
                    settings.playerBottomButtons = PlayerBottomButtons.Default
                    if (resetsVideo) settings.showPlayerVideoButton = true
                    if (resetsCast) settings.showPlayerCastButton = true
                }
            }
        }
    }
    if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
        val resolutionChoices =
            AnimatedCoverResolution.entries.map { resolution ->
                SettingsChoice(
                    resolution.name,
                    stringResource(
                        when (resolution) {
                            AnimatedCoverResolution.LOW_360 -> Res.string.animated_cover_resolution_low
                            AnimatedCoverResolution.MEDIUM_720 -> Res.string.animated_cover_resolution_medium
                            AnimatedCoverResolution.HIGH_1080 -> Res.string.animated_cover_resolution_high
                            AnimatedCoverResolution.ORIGINAL -> Res.string.animated_cover_resolution_original
                        },
                    ),
                )
            }
        page(
            id = SettingsPageId.PLAYER_ARTWORK,
            title = stringResource(Res.string.artwork),
            subtitle = stringResource(Res.string.settings_artwork_overview),
            icon = MelogistIcons.Outlined.Palette,
            tone = SettingsTone.ROSE,
        ) {
            val isAndroid = host.platform == SettingsPlatform.ANDROID
            val canvasEnabled = settings.isCanvasEnabled
            group("animatedCovers", stringResource(Res.string.settings_playback)) {
                if (isAndroid) {
                    switch(
                        id = "playerCanvasEnabled",
                        title = stringResource(Res.string.canvas),
                        description = stringResource(Res.string.player_canvas_desc),
                        checked = settings.playerCanvasEnabled,
                    ) { settings.playerCanvasEnabled = it }
                }
                switch(
                    id = "animatedCovers",
                    title = stringResource(Res.string.enable_animated_covers),
                    description = stringResource(Res.string.enable_animated_covers_desc),
                    checked = settings.enableAnimatedCovers,
                ) { settings.enableAnimatedCovers = it }
                if (host.platform != SettingsPlatform.DESKTOP) {
                    switch(
                        id = "disableAnimatedArtworkOnMobileData",
                        title = stringResource(Res.string.disable_animated_artwork_on_mobile_data),
                        description = stringResource(Res.string.disable_animated_artwork_on_mobile_data_desc),
                        checked = settings.disableAnimatedArtworkOnMobileData,
                    ) { settings.disableAnimatedArtworkOnMobileData = it }
                }
                choice(
                    id = "animatedCoverResolution",
                    title = stringResource(Res.string.animated_cover_resolution),
                    description = stringResource(Res.string.animated_cover_resolution_desc),
                    valueLabel = resolutionChoices.first { it.id == settings.animatedCoverResolution.name }.label,
                    choices = resolutionChoices,
                    selectedChoiceId = settings.animatedCoverResolution.name,
                    enabled = settings.enableAnimatedCovers,
                ) { settings.animatedCoverResolution = AnimatedCoverResolution.valueOf(it) }
            }
            group(
                "sources",
                stringResource(Res.string.artwork_sources),
                stringResource(Res.string.canvas_content_order_desc),
                enabled = canvasEnabled || settings.enableAnimatedCovers,
            ) {
                custom(
                    id = "canvasContentOrder",
                    title = stringResource(Res.string.canvas_content_order),
                ) {
                    CanvasContentOrderSetting(host.platform, canvasEnabled, settings.enableAnimatedCovers)
                }
            }
            if (host.platform != SettingsPlatform.IOS) {
                group("artistArtwork", stringResource(Res.string.settings_artist_sources)) {
                    switch(
                        id = "appleMusicArtistImages",
                        title = stringResource(Res.string.apple_music_artist_images_title),
                        description = stringResource(Res.string.apple_music_artist_images_description),
                        checked = settings.enableAppleMusicArtistImages,
                    ) { settings.enableAppleMusicArtistImages = it }
                    switch(
                        id = "appleMusicArtistVideos",
                        title = stringResource(Res.string.apple_music_artist_videos_title),
                        description = stringResource(Res.string.apple_music_artist_videos_description),
                        checked = settings.enableAppleMusicArtistVideos,
                    ) { settings.enableAppleMusicArtistVideos = it }
                    choice(
                        id = "appleMusicArtistVideoResolution",
                        title = stringResource(Res.string.apple_music_artist_video_quality_title),
                        description = stringResource(Res.string.apple_music_artist_video_quality_description),
                        valueLabel = resolutionChoices.first { it.id == settings.appleMusicArtistVideoResolution.name }.label,
                        choices = resolutionChoices,
                        selectedChoiceId = settings.appleMusicArtistVideoResolution.name,
                    ) { settings.appleMusicArtistVideoResolution = AnimatedCoverResolution.valueOf(it) }
                }
            }
            if (host.platform == SettingsPlatform.ANDROID) {
                group(
                    "youtubeCanvas",
                    stringResource(Res.string.youtube_video_canvas),
                    enabled = settings.isCanvasEnabled && settings.musicVideoPlaybackEnabled,
                ) {
                    val canvasQualityChoices =
                        MusicVideoQuality.entries.map { quality ->
                            SettingsChoice(
                                quality.name,
                                if (quality == MusicVideoQuality.AUTO) {
                                    stringResource(Res.string.music_video_quality_auto)
                                } else {
                                    stringResource(Res.string.music_video_quality_resolution, quality.name.drop(1))
                                },
                            )
                        }
                    choice(
                        id = "youtubeCanvasQuality",
                        title = stringResource(Res.string.youtube_canvas_quality),
                        description = stringResource(Res.string.youtube_canvas_quality_desc),
                        valueLabel = canvasQualityChoices.first { it.id == settings.youtubeCanvasQuality.name }.label,
                        choices = canvasQualityChoices,
                        selectedChoiceId = settings.youtubeCanvasQuality.name,
                    ) { settings.youtubeCanvasQuality = MusicVideoQuality.valueOf(it) }
                }
            }
        }
    }

    if (SettingsPageId.MINI_PLAYER_STYLE in host.availablePages) {
        val miniPlayerTypeChoices =
            listOf(
                SettingsChoice(MiniPlayerType.EXPRESSIVE.name, stringResource(Res.string.player_type_expressive)),
                SettingsChoice(MiniPlayerType.MODERN.name, stringResource(Res.string.player_type_modern)),
                SettingsChoice(MiniPlayerType.VINTAGE.name, stringResource(Res.string.player_type_vintage)),
            )
        val miniPlayerBackgroundChoices =
            listOf(
                SettingsChoice("DEFAULT", stringResource(Res.string.themed)),
                SettingsChoice("BLURRED_ARTWORK", stringResource(Res.string.blurred_artwork)),
                SettingsChoice("GRADIENT", stringResource(Res.string.gradient)),
                SettingsChoice("SOLID_BLACK", stringResource(Res.string.solid_black)),
            )
        val selectedMiniPlayerBackground =
            settings.miniPlayerBackgroundStyle.takeIf { selected -> miniPlayerBackgroundChoices.any { it.id == selected } } ?: "DEFAULT"
        page(
            id = SettingsPageId.MINI_PLAYER_STYLE,
            title = stringResource(Res.string.appearance_mini_player),
            subtitle = stringResource(Res.string.settings_mini_player_overview),
            icon = MelogistIcons.Outlined.PlayArrow,
            tone = SettingsTone.ROSE,
        ) {
            group("style", stringResource(Res.string.appearance_style)) {
                choice(
                    id = "miniPlayerType",
                    title = stringResource(Res.string.appearance_mini_player_type),
                    description = stringResource(Res.string.settings_player_layout_summary),
                    valueLabel = miniPlayerTypeChoices.first { it.id == settings.miniPlayerType.name }.label,
                    choices = miniPlayerTypeChoices,
                    selectedChoiceId = settings.miniPlayerType.name,
                ) { settings.miniPlayerType = MiniPlayerType.valueOf(it) }
                if (settings.miniPlayerType != MiniPlayerType.EXPRESSIVE) {
                    choice(
                        id = "miniPlayerBackground",
                        title = stringResource(Res.string.player_background_style),
                        valueLabel = miniPlayerBackgroundChoices.first { it.id == selectedMiniPlayerBackground }.label,
                        choices = miniPlayerBackgroundChoices,
                        selectedChoiceId = selectedMiniPlayerBackground,
                    ) { settings.miniPlayerBackgroundStyle = it }
                }
            }
            if (settings.miniPlayerType == MiniPlayerType.EXPRESSIVE) {
                group("expressiveControls", stringResource(Res.string.menu_controls)) {
                    switch(
                        id = "expressiveMiniPlayerCookieArtwork",
                        title = stringResource(Res.string.mini_player_cookie_artwork),
                        checked = settings.expressiveMiniPlayerCookieArtwork,
                    ) { settings.expressiveMiniPlayerCookieArtwork = it }
                    if (settings.expressiveMiniPlayerCookieArtwork) {
                        switch(
                            id = "expressiveMiniPlayerShapeMotion",
                            title = stringResource(Res.string.mini_player_shape_motion),
                            checked = settings.expressiveMiniPlayerShapeMotion,
                        ) { settings.expressiveMiniPlayerShapeMotion = it }
                    }
                    switch(
                        id = "showExpressiveMiniPlayerProgress",
                        title = stringResource(Res.string.mini_player_progress_overlay),
                        checked = settings.showExpressiveMiniPlayerProgress,
                        description = stringResource(Res.string.settings_mini_player_progress_summary),
                    ) { settings.showExpressiveMiniPlayerProgress = it }
                    switch(
                        id = "expressiveMiniPlayerArtworkPlayback",
                        title = stringResource(Res.string.mini_player_artwork_playback),
                        checked = settings.expressiveMiniPlayerArtworkPlayback,
                    ) { settings.expressiveMiniPlayerArtworkPlayback = it }
                    switch(
                        id = "showExpressiveMiniPlayerPreviousButton",
                        title = stringResource(Res.string.previous),
                        checked = settings.showExpressiveMiniPlayerPreviousButton,
                        description = stringResource(Res.string.settings_mini_player_control_summary),
                    ) { settings.showExpressiveMiniPlayerPreviousButton = it }
                    switch(
                        id = "showExpressiveMiniPlayerPlayPauseButton",
                        title = stringResource(Res.string.mini_player_play_pause_button),
                        checked = settings.showExpressiveMiniPlayerPlayPauseButton,
                        description = stringResource(Res.string.settings_mini_player_control_summary),
                    ) { settings.showExpressiveMiniPlayerPlayPauseButton = it }
                    switch(
                        id = "showExpressiveMiniPlayerNextButton",
                        title = stringResource(Res.string.next),
                        checked = settings.showExpressiveMiniPlayerNextButton,
                        description = stringResource(Res.string.settings_mini_player_control_summary),
                    ) { settings.showExpressiveMiniPlayerNextButton = it }
                    switch(
                        id = "showExpressiveMiniPlayerPlaylistButton",
                        title = stringResource(Res.string.add_to_playlist),
                        checked = settings.showExpressiveMiniPlayerPlaylistButton,
                        description = stringResource(Res.string.settings_mini_player_control_summary),
                    ) { settings.showExpressiveMiniPlayerPlaylistButton = it }
                    switch(
                        id = "showExpressiveMiniPlayerSubscribeButton",
                        title = stringResource(Res.string.subscribe),
                        checked = settings.showExpressiveMiniPlayerSubscribeButton,
                        description = stringResource(Res.string.settings_mini_player_control_summary),
                    ) { settings.showExpressiveMiniPlayerSubscribeButton = it }
                    switch(
                        id = "showExpressiveMiniPlayerLikeButton",
                        title = stringResource(Res.string.action_like),
                        checked = settings.showExpressiveMiniPlayerLikeButton,
                        description = stringResource(Res.string.settings_mini_player_control_summary),
                    ) { settings.showExpressiveMiniPlayerLikeButton = it }
                }
            }
            if (settings.miniPlayerType == MiniPlayerType.MODERN) {
                group("controls", stringResource(Res.string.menu_controls)) {
                    switch(
                        id = "showMiniPlayerPlaylistButton",
                        title = stringResource(Res.string.add_to_playlist),
                        checked = settings.showMiniPlayerPlaylistButton,
                        description = stringResource(Res.string.settings_mini_player_control_summary),
                    ) { settings.showMiniPlayerPlaylistButton = it }
                    switch(
                        id = "showMiniPlayerLikeButton",
                        title = stringResource(Res.string.action_like),
                        checked = settings.showMiniPlayerLikeButton,
                        description = stringResource(Res.string.settings_mini_player_control_summary),
                    ) { settings.showMiniPlayerLikeButton = it }
                    switch(
                        id = "showMiniPlayerSubscribeButton",
                        title = stringResource(Res.string.subscribe),
                        checked = settings.showMiniPlayerSubscribeButton,
                        description = stringResource(Res.string.settings_mini_player_control_summary),
                    ) { settings.showMiniPlayerSubscribeButton = it }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupRegistryBuilder.videoPlaybackSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val musicVideoQualityChoices =
        MusicVideoQuality.entries.map { quality ->
            SettingsChoice(
                quality.name,
                if (quality == MusicVideoQuality.AUTO) {
                    stringResource(Res.string.music_video_quality_auto)
                } else {
                    stringResource(Res.string.music_video_quality_resolution, quality.name.drop(1))
                },
            )
        }
    switch(
        id = "musicVideoPlaybackEnabled",
        title = stringResource(Res.string.play_music_videos),
        description = stringResource(Res.string.play_music_videos_description),
        checked = settings.musicVideoPlaybackEnabled,
    ) { enabled ->
        settings.musicVideoPlaybackEnabled = enabled
        host.onSettingChanged(SettingsChangeEffect.VIDEO_PLAYBACK, enabled)
    }
    choice(
        id = "musicVideoQuality",
        title = stringResource(Res.string.music_video_quality),
        description = stringResource(Res.string.music_video_quality_desc),
        valueLabel = musicVideoQualityChoices.firstOrNull { it.id == settings.musicVideoQuality.name }?.label,
        choices = musicVideoQualityChoices,
        selectedChoiceId = settings.musicVideoQuality.name,
        enabled = settings.musicVideoPlaybackEnabled,
    ) { choiceId ->
        runCatching { MusicVideoQuality.valueOf(choiceId) }.getOrNull()?.let {
            settings.musicVideoQuality = it
        }
    }
}
