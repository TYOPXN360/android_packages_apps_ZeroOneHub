/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemProperties
import android.provider.Settings
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CopyAll
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockPerson
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NetworkCell
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.zeroone.hub.R
import org.zeroone.hub.data.AdBlock
import org.zeroone.hub.data.HubSettings
import org.zeroone.hub.data.Integrity
import org.zeroone.hub.data.KEY_FREEZE_PACKAGES
import org.zeroone.hub.data.RootSwitch
import org.zeroone.hub.data.readSysInt
import org.zeroone.hub.data.readSysString
import org.zeroone.hub.data.writeSysInt
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.HubSegmented
import org.zeroone.hub.ui.HubTopBarCircleButton
import org.zeroone.hub.ui.HubValueRow
import org.zeroone.hub.ui.switchText
import org.zeroone.support.expressive.FieldText
import org.zeroone.support.expressive.FieldTitle
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.NAV_BAR_ROOM
import org.zeroone.support.expressive.ZeroOneSwitchRow
import org.zeroone.support.expressive.rememberHaptic
import org.zeroone.support.expressive.rememberUndoable

/*
 * Every feature of the Hub, sorted by what it is about. The order never changes by itself: what one
 * has found once is found in the same place again.
 */

private const val KEY_HOME_LAYOUT_SYS = "zeroone_settings_home_layout"

@Composable
private fun CategoryPage(
    title: Int,
    text: Int,
    onSearch: () -> Unit,
    onBack: (() -> Unit)?,
    content: LazyListScope.() -> Unit,
) {
    val haptic = rememberHaptic()
    HubPage(
        title = stringResource(R.string.hub_app_name),
        onBack = onBack,
        hero = {
            FieldTitle(stringResource(title))
            Spacer(Modifier.height(8.dp))
            FieldText(stringResource(text))
        },
        bottomContentPadding = NAV_BAR_ROOM,
        actions = {
            HubTopBarCircleButton(
                icon = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.search_title),
                onClick = {
                    haptic(Haptic.CLICK)
                    onSearch()
                },
            )
        },
        content = content,
    )
}

/** A feature: its name, what it does in a few words, and what it is set to. */
@Composable
private fun Feature(title: Int, text: Int, icon: ImageVector, value: String? = null, onClick: () -> Unit) =
    HubValueRow(stringResource(title), value = value, icon = icon, summary = stringResource(text), onClick = onClick)

/** The values shown on a page of features, read again whenever the page comes back. */
@Composable
private fun <T> rememberFresh(read: () -> T): T {
    var value by remember { mutableStateOf(read()) }
    val first = remember { booleanArrayOf(true) }
    LifecycleResumeEffect(Unit) {
        if (!first[0]) value = read()
        first[0] = false
        onPauseOrDispose { }
    }
    return value
}

private class LookState(context: Context) {
    private val cr = context.contentResolver
    private fun secure(key: String, def: Int = 0) =
        runCatching { Settings.Secure.getInt(cr, key, def) }.getOrDefault(def)
    private fun system(key: String) =
        runCatching { Settings.System.getInt(cr, key, 0) }.getOrDefault(0)

    val stage = StageLook.read(context)
    val netSpeed = secure(Settings.Secure.STATUS_BAR_SHOW_NETWORK_SPEED, 1) != 0
    val layout = system(KEY_HOME_LAYOUT_SYS)
    val animation = animPreset(HubSettings.animationPreset(cr))
    val animationsOff = HubSettings.animationScale(cr) <= 0.01f
}

@Composable
fun InterfaceCategoryScreen(onOpen: (String) -> Unit, onSearch: () -> Unit, onBack: (() -> Unit)?) {
    val context = LocalContext.current
    val state = rememberFresh { LookState(context) }
    val stage = state.stage
    val off = stringResource(R.string.state_off)
    val statusBar = remember(context) {
        Intent("com.android.settings.action.STATUS_BAR_TUNER").setPackage("com.android.systemui")
            .takeIf { it.resolveActivity(context.packageManager) != null }
    }

    CategoryPage(R.string.hub_dock_look, R.string.hub_look_text, onSearch, onBack) {
        item(key = "look_screens") {
            HubGroup(stringResource(R.string.hub_interface_sec_screens)) {
                Feature(R.string.lock_studio_title, R.string.lock_studio_home_summary, Icons.Rounded.AutoAwesome) {
                    onOpen(Routes.LOCK_STUDIO)
                }
                Feature(R.string.home_lockscreen_title, R.string.home_lockscreen_summary, Icons.Rounded.Lock) {
                    onOpen(Routes.feature("lockscreen"))
                }
                Feature(
                    R.string.qs_style_title, R.string.hub_qs_text, Icons.Rounded.Dashboard,
                    stringResource(zeroOneCcPresetTitleRes(stage.panel.style)),
                ) { onOpen(Routes.QS_STYLE) }
                Feature(R.string.home_notifications_title, R.string.home_notifications_summary, Icons.Rounded.NotificationsActive) {
                    onOpen(Routes.feature("notifications"))
                }
                Feature(R.string.nfilter_title, R.string.nfilter_home_summary, Icons.Rounded.NotificationsOff) {
                    onOpen(Routes.NOTIFICATION_FILTER)
                }
                Feature(
                    R.string.vol_style_title, R.string.vol_style_summary, Icons.Rounded.VolumeUp,
                    stringResource(volumeStyleTitle(stage.volumeStyle)),
                ) { onOpen(Routes.VOLUME_PANEL_STYLE) }
                Feature(R.string.disp2_title, R.string.daod_home_summary, Icons.Rounded.NightlightRound) {
                    onOpen(Routes.DISPLAY_AOD_STUDIO)
                }
            }
        }
        item(key = "look_status_bar") {
            HubGroup(stringResource(R.string.hub_interface_sec_statusbar)) {
                Feature(
                    R.string.di_nav_title, R.string.hub_island_text, Icons.Rounded.RadioButtonChecked,
                    if (stage.islandOn) stringResource(dynamicIslandThemeTitleRes(stage.islandTheme)) else off,
                ) { onOpen(Routes.DYNAMIC_ISLAND_STYLE) }
                Feature(
                    R.string.bat2_title, R.string.bat_studio_home_summary, Icons.Rounded.BatteryFull,
                    stringResource(batteryStyleTitle(stage.batteryStyle)),
                ) { onOpen(Routes.BATTERY_ICON_STYLE) }
                var netSpeed by remember(state) { mutableStateOf(state.netSpeed) }
                val speedTitle = stringResource(R.string.net_speed_title)
                ZeroOneSwitchRow(
                    title = speedTitle,
                    summary = stringResource(R.string.net_speed_home_summary),
                    icon = Icons.Rounded.Speed,
                    checked = netSpeed,
                    onCheckedChange = rememberUndoable(netSpeed, { switchText(speedTitle, it) }) { on ->
                        val saved = runCatching {
                            Settings.Secure.putInt(
                                context.contentResolver,
                                Settings.Secure.STATUS_BAR_SHOW_NETWORK_SPEED,
                                if (on) 1 else 0,
                            )
                        }.getOrDefault(false)
                        if (saved) netSpeed = on
                    },
                    onOpen = { onOpen(Routes.NETWORK_SPEED) },
                )
                if (statusBar != null) {
                    Feature(R.string.home_status_bar_title, R.string.home_status_bar_summary, Icons.Rounded.SignalCellularAlt) {
                        runCatching { context.startActivity(statusBar) }
                    }
                }
            }
        }
        item(key = "look_style") {
            HubGroup(stringResource(R.string.hub_interface_sec_style)) {
                Feature(R.string.home_theme_colors_title, R.string.home_theme_colors_summary, Icons.Rounded.Palette) {
                    onOpen(Routes.MONET)
                }
                Feature(R.string.icon_packs_title, R.string.icon_packs_home_summary, Icons.Rounded.GridView, stage.iconPack) {
                    onOpen(Routes.ICON_PACKS)
                }
                Feature(R.string.fonts_title, R.string.fonts_summary, Icons.Rounded.FontDownload) { onOpen(Routes.FONTS) }
                Feature(
                    R.string.settings_style_title, R.string.settings_style_summary, Icons.Rounded.Style,
                    stringResource(
                        when (state.layout) {
                            1 -> R.string.settings_layout_compact
                            2 -> R.string.settings_layout_list
                            else -> R.string.settings_layout_bento
                        },
                    ),
                ) { onOpen(Routes.SETTINGS_STYLE) }
            }
        }
        item(key = "look_motion") {
            HubGroup(stringResource(R.string.hub_motion)) {
                Feature(
                    R.string.anim_title, R.string.hub_anim_text, Icons.Rounded.Animation,
                    if (state.animationsOff) off else stringResource(state.animation.title),
                ) { onOpen(Routes.ANIMATIONS) }
                Feature(
                    R.string.back_arrow_title, R.string.back_arrow_home_summary, Icons.Rounded.SwipeLeft,
                    stringResource(backArrowStyleTitleRes(stage.backArrow)),
                ) { onOpen(Routes.BACK_ARROW_STYLE) }
                Feature(
                    R.string.recents_style_title, R.string.recents_style_home_summary, Icons.Rounded.ViewCarousel,
                    stringResource(recentsCornerStyleTitleRes(stage.recents)),
                ) { onOpen(Routes.RECENTS_STYLE) }
            }
        }
    }
}

private class PrivacyState(context: Context) {
    val adBlock = AdBlock.current(context).on
    val spoofing = HubSettings.propSwitch(HubSettings.PROP_PI_SPOOF)
    val keybox = Integrity.storedKeybox(context.contentResolver) != null
    val freezing = readSysString(context, KEY_FREEZE_PACKAGES).split(",").count { it.isNotBlank() }
    val hasRevanced = HubSettings.revancedInstalled()
    val revanced = HubSettings.revancedEnabled()
}

@Composable
fun PrivacyCategoryScreen(onOpen: (String) -> Unit, onSearch: () -> Unit, onBack: (() -> Unit)?) {
    val context = LocalContext.current
    val state = rememberFresh { PrivacyState(context) }
    val on = stringResource(R.string.state_on)
    val off = stringResource(R.string.state_off)
    val sidebar = remember(context) {
        Intent().setComponent(
            ComponentName(
                "com.libremobileos.sidebar",
                "com.libremobileos.sidebar.ui.sidebar.SidebarSettingsActivity",
            ),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).takeIf { it.resolveActivity(context.packageManager) != null }
    }
    val cloax = remember(context) {
        runCatching {
            context.packageManager.getLaunchIntentForPackage("com.android.axion.sandbox")
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }.getOrNull()
    }

    CategoryPage(R.string.home_section_privacy_apps, R.string.hub_privacy_text, onSearch, onBack) {
        item(key = "privacy_security") {
            HubGroup(stringResource(R.string.hub_privacy_sec_privacy)) {
                Feature(
                    R.string.integrity_title, R.string.hub_integrity_text, Icons.Rounded.VerifiedUser,
                    when {
                        !state.spoofing -> off
                        state.keybox -> stringResource(R.string.hub_integrity_active)
                        else -> on
                    },
                ) { onOpen(Routes.INTEGRITY) }
                if (cloax != null) {
                    Feature(R.string.cloax_title, R.string.cloax_summary, Icons.Rounded.LockPerson) {
                        runCatching { context.startActivity(cloax) }
                    }
                }
                Feature(R.string.ab_title, R.string.ab_home_summary, Icons.Rounded.Shield, if (state.adBlock) on else off) {
                    onOpen(Routes.AD_BLOCK)
                }
                Feature(R.string.pradar_title, R.string.pradar_home_summary, Icons.Rounded.Radar) { onOpen(Routes.PRIVACY_RADAR) }
                Feature(R.string.sec2_title, R.string.sec_studio_home_summary, Icons.Rounded.Security) {
                    onOpen(Routes.SECURITY_GUARD)
                }
            }
        }
        item(key = "privacy_history") {
            HubGroup(stringResource(R.string.hub_clip_notif)) {
                Feature(R.string.clip2_title, R.string.clip_guard_home_summary, Icons.Rounded.ContentCopy) {
                    onOpen(Routes.CLIPBOARD_GUARD)
                }
                Feature(R.string.clip_hist_title, R.string.clip_hist_home_summary, Icons.Rounded.ContentPaste) {
                    onOpen(Routes.CLIPBOARD_HISTORY)
                }
                Feature(R.string.nvault_title, R.string.nvault_home_summary, Icons.Rounded.Inbox) { onOpen(Routes.NOTIF_VAULT) }
            }
        }
        item(key = "privacy_apps") {
            HubGroup(stringResource(R.string.hub_privacy_sec_apps)) {
                Feature(R.string.rules_title, R.string.priv2_rules_sub, Icons.Rounded.Rule) { onOpen(Routes.appRules()) }
                Feature(
                    R.string.freeze_title, R.string.freeze_home_summary, Icons.Rounded.AcUnit,
                    if (state.freezing == 0) off else stringResource(R.string.rules_apps_count, state.freezing),
                ) { onOpen(Routes.ZERO_FREEZE) }
                Feature(R.string.dual_apps_title, R.string.dual_apps_summary, Icons.Rounded.CopyAll) { onOpen(Routes.DUAL_APPS) }
                if (sidebar != null) {
                    Feature(R.string.sidebar_title, R.string.sidebar_summary, Icons.Rounded.ViewSidebar) {
                        runCatching { context.startActivity(sidebar) }
                    }
                }
                Feature(R.string.app_spoof_title, R.string.app_spoof_summary, Icons.Rounded.Memory) { onOpen(Routes.APP_SPOOF) }
                if (state.hasRevanced) {
                    Feature(
                        R.string.revanced_title, R.string.revanced_home_summary, Icons.Rounded.PlayCircle,
                        if (state.revanced) on else off,
                    ) { onOpen(Routes.REVANCED) }
                }
            }
        }
    }
}

private class SystemState(context: Context) {
    val profile = readSysInt(context, KEY_PERF_PROFILE, PERF_BALANCED)
    val sleep = readSysInt(context, "zeroone_sleep_mode_enabled", 0) == 1
    val smart5g = readSysInt(context, "zeroone_smart_5g_enabled", 0) == 1
    val autoBrightness = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) != 0
    }.getOrDefault(false)
    val rootAvailable = RootSwitch.available()
    val root = RootSwitch.now().started == RootSwitch.ON
    private val saturation = readSysInt(context, KEY_COLOR_SATURATION, 100)
    val natural = saturation == 100 &&
        readSysString(context, KEY_COLOR_RGB).let { it.isBlank() || it == "100,100,100" }
    val bootStyle = currentBootStyle()
}

@Composable
fun SystemCategoryScreen(onOpen: (String) -> Unit, onSearch: () -> Unit, onBack: (() -> Unit)?) {
    val context = LocalContext.current
    val state = rememberFresh { SystemState(context) }
    var profile by remember(state) { mutableIntStateOf(state.profile) }
    val version = remember { SystemProperties.get("ro.zeroone.version").ifBlank { Build.VERSION.RELEASE } }
    val on = stringResource(R.string.state_on)
    val off = stringResource(R.string.state_off)

    CategoryPage(R.string.hub_dock_system, R.string.hub_system_text, onSearch, onBack) {
        item(key = "system_profile") {
            val title = stringResource(R.string.sys2_profile)
            val names = listOf(PERF_ECO, PERF_BALANCED, PERF_TURBO).map { it to stringResource(perfProfileTitle(it)) }
            HubGroup(title, note = stringResource(R.string.sys2_profile_sub)) {
                HubSegmented(
                    options = names,
                    selected = profile,
                    modifier = Modifier.padding(12.dp),
                    onSelect = rememberUndoable(
                        value = profile,
                        text = { id -> title + ": " + names.firstOrNull { it.first == id }?.second.orEmpty() },
                    ) {
                        profile = it
                        writeSysInt(context, KEY_PERF_PROFILE, it)
                    },
                )
                HubValueRow(stringResource(R.string.sys2_profile_apps)) { onOpen(Routes.PERF_PROFILES) }
            }
        }
        item(key = "system_battery") {
            HubGroup(stringResource(R.string.sys2_battery)) {
                Feature(R.string.ch_title, R.string.ch_home_summary, Icons.Rounded.BatteryChargingFull) {
                    onOpen(Routes.CHARGING_HISTORY)
                }
                Feature(R.string.idle_title, R.string.idle_home_summary, Icons.Rounded.Bedtime) { onOpen(Routes.IDLE_DRAIN) }
                Feature(R.string.sleep_title, R.string.sleep_home_summary, Icons.Rounded.Hotel, if (state.sleep) on else off) {
                    onOpen(Routes.SLEEP_MODE)
                }
            }
        }
        item(key = "system_display") {
            HubGroup(stringResource(R.string.sys2_display)) {
                Feature(
                    R.string.dcolor_title, R.string.hub_dcolor_text, Icons.Rounded.InvertColors,
                    if (state.natural) stringResource(R.string.dcolor_preset_natural) else null,
                ) { onOpen(Routes.DISPLAY_COLOR) }
                Feature(
                    R.string.abc_title, R.string.abc_home_summary, Icons.Rounded.BrightnessAuto,
                    if (state.autoBrightness) on else off,
                ) { onOpen(Routes.AUTO_BRIGHTNESS_CURVE) }
            }
        }
        item(key = "system_sound") {
            HubGroup(stringResource(R.string.sys2_sound)) {
                Feature(R.string.snd2_title, R.string.hub_sound_text, Icons.Rounded.GraphicEq) { onOpen(Routes.SOUND_CALL_STUDIO) }
                Feature(R.string.gest2_title, R.string.hub_gesture_text, Icons.Rounded.Gesture) { onOpen(Routes.GESTURES_STUDIO) }
                Feature(R.string.haptics_studio_title, R.string.haptics_studio_home_summary, Icons.Rounded.Vibration) {
                    onOpen(Routes.HAPTICS_STUDIO)
                }
            }
        }
        item(key = "system_network") {
            HubGroup(stringResource(R.string.hub_network)) {
                Feature(R.string.s5g_title, R.string.s5g_home_summary, Icons.Rounded.NetworkCell, if (state.smart5g) on else off) {
                    onOpen(Routes.SMART_5G)
                }
                Feature(R.string.hs_title, R.string.hs_home_summary, Icons.Rounded.WifiTethering) { onOpen(Routes.HOTSPOT_GUARD) }
            }
        }
        item(key = "system_phone") {
            HubGroup(stringResource(R.string.sys2_phone)) {
                Feature(R.string.care2_title, R.string.hub_care_text, Icons.Rounded.HealthAndSafety) { onOpen(Routes.DEVICE_CARE) }
                Feature(
                    R.string.bootanim_title, R.string.hub_boot_text, Icons.Rounded.RestartAlt,
                    stringResource(state.bootStyle.title),
                ) { onOpen(Routes.BOOT_ANIMATION) }
                Feature(R.string.profile_backup_title, R.string.profile_backup_home_summary, Icons.Rounded.Backup) {
                    onOpen(Routes.PROFILE_BACKUP)
                }
                if (state.rootAvailable) {
                    Feature(R.string.root_title, R.string.hub_root_text, Icons.Rounded.Key, if (state.root) on else off) {
                        onOpen(Routes.ROOT)
                    }
                }
                Feature(R.string.home_misc_title, R.string.home_misc_summary, Icons.Rounded.MoreHoriz) {
                    onOpen(Routes.feature("misc"))
                }
                Feature(
                    R.string.home_about_changelog_title, R.string.home_about_changelog_summary, Icons.Rounded.Info, version,
                ) { onOpen(Routes.ABOUT) }
            }
        }
    }
}
