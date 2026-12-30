/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.zeroone.hub.R
import org.zeroone.hub.data.AdBlock
import org.zeroone.hub.data.FeatureSpec
import org.zeroone.hub.data.KEY_FREEZE_PACKAGES
import org.zeroone.hub.data.readSysString
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.HubToggleRow
import org.zeroone.hub.ui.HubTopBarCircleButton
import org.zeroone.hub.ui.HubValueRow
import org.zeroone.hub.ui.switchText
import org.zeroone.support.expressive.FieldTitle
import org.zeroone.support.expressive.FieldTone
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalField
import org.zeroone.support.expressive.LocalZeroOneStyle
import org.zeroone.support.expressive.LocalZeroOneToast
import org.zeroone.support.expressive.NAV_BAR_ROOM
import org.zeroone.support.expressive.SectionNote
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.SlashFieldShape
import org.zeroone.support.expressive.ZeroOneChip
import org.zeroone.support.expressive.ZeroOneStyle
import org.zeroone.support.expressive.ZeroOneSwitchRow
import org.zeroone.support.expressive.rememberFieldColors
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic
import org.zeroone.support.expressive.rememberUndoable

private const val KEY_LOCK_MEDIA = "ax_dynamic_bar_lockscreen_media_enabled"
private const val KEY_PUSH_KEEPALIVE = "zeroone_push_keepalive"

/** One look for Quick Settings, notifications, the island, the volume panel and lock screen media. */
private class SystemLook(
    val name: Int,
    val panel: Int,
    val shade: Int,
    val island: Int,
    val volume: Int,
    val media: Int,
    /** Ink hides the theme of the island. */
    val islandLook: Int = LOOK_TONAL,
) {
    fun write(cr: ContentResolver): Boolean =
        listOf(
            KEY_QS_CC_STYLE to panel,
            KEY_NOTIF_SHADE_STYLE to shade,
            KEY_DYNAMIC_BAR_THEME to island,
            KEY_ISLAND_LOOK to islandLook,
            KEY_VOLUME_PANEL_STYLE to volume,
            KEY_LOCK_MEDIA to media,
        ).map { (key, value) ->
            runCatching { Settings.Secure.putInt(cr, key, value) }.getOrDefault(false)
        }.all { it }

    companion object {
        /** What is set now, so that it can be put back. */
        fun read(cr: ContentResolver): SystemLook {
            fun int(key: String) = runCatching { Settings.Secure.getInt(cr, key, 0) }.getOrDefault(0)
            return SystemLook(
                name = 0,
                panel = int(KEY_QS_CC_STYLE),
                shade = int(KEY_NOTIF_SHADE_STYLE),
                island = int(KEY_DYNAMIC_BAR_THEME),
                volume = int(KEY_VOLUME_PANEL_STYLE),
                media = int(KEY_LOCK_MEDIA),
                islandLook = int(KEY_ISLAND_LOOK),
            )
        }
    }
}

private val SYSTEM_LOOKS = listOf(
    SystemLook(R.string.hub_master_style_m3, panel = 7, shade = 0, island = 2, volume = 0, media = 0),
    SystemLook(R.string.hub_master_style_glass, panel = 10, shade = 1, island = 1, volume = 1, media = 1),
    SystemLook(R.string.hub_master_style_acrylic, panel = 11, shade = 4, island = 6, volume = 4, media = 1),
)

private fun frozenApps(context: Context): Int =
    readSysString(context, KEY_FREEZE_PACKAGES).split(",").count { it.isNotBlank() }

/** The look in use, or -1 when its parts were set one by one. */
private fun activeLook(now: SystemLook): Int = SYSTEM_LOOKS.indexOfFirst {
    val panel = now.panel == it.panel || (it.panel == 7 && now.panel == 0)
    panel && now.shade == it.shade && now.island == it.island && now.islandLook == it.islandLook
}

/**
 * The Hub's first page: the phone as it is set up now. Touch what should change, or pick it by name
 * under the phone; both lead to the same page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(onOpen: (String) -> Unit, onSearch: () -> Unit, onBack: (() -> Unit)?) {
    val context = LocalContext.current
    val cr = context.contentResolver
    val haptic = rememberHaptic()
    val toast = LocalZeroOneToast.current
    var scene by rememberSaveable { mutableStateOf(Scene.LOCK) }
    var look by remember { mutableStateOf(StageLook.read(context)) }
    var system by remember { mutableStateOf(SystemLook.read(cr)) }
    var freezing by remember { mutableStateOf(frozenApps(context)) }
    fun refresh() {
        look = StageLook.read(context)
        system = SystemLook.read(cr)
        freezing = frozenApps(context)
    }
    // Read again after a page has changed something, but not right after the first time
    val fresh = remember { booleanArrayOf(true) }
    LifecycleResumeEffect(Unit) {
        if (!fresh[0]) refresh()
        fresh[0] = false
        onPauseOrDispose { }
    }
    val failed = stringResource(R.string.hub_save_failed)
    val on = stringResource(R.string.state_on)
    val off = stringResource(R.string.state_off)

    HubPage(
        title = stringResource(R.string.hub_app_name),
        onBack = onBack,
        heroFlush = true,
        hero = {
            FieldTitle(stringResource(R.string.hub_stage_title))
            Spacer(Modifier.height(14.dp))
            val field = LocalField.current
            FlowRow(
                modifier = Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Scene.entries.forEach { place ->
                    ZeroOneChip(
                        label = stringResource(place.label),
                        selected = scene == place,
                        ground = field?.content?.copy(alpha = 0.10f) ?: rememberGrounds().well,
                        accent = field?.content ?: MaterialTheme.colorScheme.primary,
                        onAccent = field?.container ?: MaterialTheme.colorScheme.onPrimary,
                    ) { scene = place }
                }
            }
            PhoneStage(scene, look, onOpen, Modifier.padding(top = 16.dp))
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
    ) {
        item(key = "hub_parts") {
            HubGroup(stringResource(scene.heading)) {
                val island = if (look.islandOn) stringResource(dynamicIslandThemeTitleRes(look.islandTheme)) else off
                val battery = stringResource(batteryStyleTitle(look.batteryStyle))
                @Composable
                fun part(title: Int, value: String?, icon: ImageVector, route: String) =
                    HubValueRow(stringResource(title), value = value, icon = icon) { onOpen(route) }
                when (scene) {
                    Scene.LOCK -> {
                        part(R.string.lock_studio_title, if (look.lock.enabled) on else off, Icons.Rounded.AutoAwesome, Routes.LOCK_STUDIO)
                        part(R.string.lock_info_title, if (look.lockInfo) on else off, Icons.Rounded.Speed, Routes.LOCK_INFO)
                        part(R.string.di_nav_title, island, Icons.Rounded.RadioButtonChecked, Routes.DYNAMIC_ISLAND_STYLE)
                        part(R.string.bat2_title, battery, Icons.Rounded.BatteryFull, Routes.BATTERY_ICON_STYLE)
                        part(
                            R.string.f_charging_animation_title,
                            stringResource(chargingStyleTitle(look.charging)),
                            Icons.Rounded.Bolt,
                            Routes.CHARGING_ANIMATION,
                        )
                    }
                    Scene.PANELS -> {
                        part(
                            R.string.qs_style_title,
                            stringResource(zeroOneCcPresetTitleRes(look.panel.style)),
                            Icons.Rounded.Dashboard,
                            Routes.QS_STYLE,
                        )
                        part(R.string.home_notifications_title, null, Icons.Rounded.NotificationsActive, Routes.feature("notifications"))
                        part(
                            R.string.vol_style_title,
                            stringResource(volumeStyleTitle(look.volumeStyle)),
                            Icons.Rounded.VolumeUp,
                            Routes.VOLUME_PANEL_STYLE,
                        )
                        part(R.string.di_nav_title, island, Icons.Rounded.RadioButtonChecked, Routes.DYNAMIC_ISLAND_STYLE)
                        part(R.string.bat2_title, battery, Icons.Rounded.BatteryFull, Routes.BATTERY_ICON_STYLE)
                    }
                    Scene.HOME -> {
                        part(R.string.icon_packs_title, look.iconPack, Icons.Rounded.GridView, Routes.ICON_PACKS)
                        part(
                            R.string.back_arrow_title,
                            stringResource(backArrowStyleTitleRes(look.backArrow)),
                            Icons.Rounded.SwipeLeft,
                            Routes.BACK_ARROW_STYLE,
                        )
                        part(
                            R.string.recents_style_title,
                            stringResource(recentsCornerStyleTitleRes(look.recents)),
                            Icons.Rounded.ViewCarousel,
                            Routes.RECENTS_STYLE,
                        )
                        part(R.string.di_nav_title, island, Icons.Rounded.RadioButtonChecked, Routes.DYNAMIC_ISLAND_STYLE)
                        part(R.string.bat2_title, battery, Icons.Rounded.BatteryFull, Routes.BATTERY_ICON_STYLE)
                    }
                }
            }
        }

        item(key = "hub_look") {
            val title = stringResource(R.string.hub_master_style_title)
            val names = SYSTEM_LOOKS.map { stringResource(it.name) }
            val active = activeLook(system)
            Column {
                SectionTitle(title)
                PictureChoices {
                    SYSTEM_LOOKS.forEachIndexed { index, choice ->
                        PictureChoice(names[index], active == index, Modifier.weight(1f), onClick = {
                            if (active != index) {
                                val before = SystemLook.read(cr)
                                if (choice.write(cr)) {
                                    toast?.show("$title: ${names[index]}") {
                                        before.write(cr)
                                        refresh()
                                    }
                                } else {
                                    before.write(cr)
                                    toast?.show(failed)
                                }
                                refresh()
                            }
                        }) { MasterStyleWireframePreview(styleId = index, isDark = isSystemInDarkTheme()) }
                    }
                }
                SectionNote(stringResource(R.string.hub_master_style_subtitle))
            }
        }

        item(key = "hub_style") {
            val style = LocalZeroOneStyle.current
            val title = stringResource(R.string.hub_style_title)
            Column {
                SectionTitle(title)
                PictureChoices {
                    listOf(
                        ZeroOneStyle.ZEROONE to "ZeroOne",
                        ZeroOneStyle.EXPRESSIVE to stringResource(R.string.hub_master_style_m3),
                    ).forEach { (choice, name) ->
                        PictureChoice(name, style == choice, Modifier.weight(1f), onClick = {
                            if (style != choice) {
                                if (ZeroOneStyle.write(context, choice)) {
                                    toast?.show("$title: $name") { ZeroOneStyle.write(context, style) }
                                } else {
                                    toast?.show(failed)
                                }
                            }
                        }) { AppStylePicture(choice) }
                    }
                }
                SectionNote(stringResource(R.string.hub_style_note))
            }
        }

        item(key = "hub_background") {
            HubGroup(stringResource(R.string.hub_background)) {
                PushRow(context, cr)
                val block by remember { AdBlock.state(context) }.collectAsState()
                val blocking = block?.on == true
                val adTitle = stringResource(R.string.ab_title)
                ZeroOneSwitchRow(
                    title = adTitle,
                    summary = stringResource(R.string.ab_home_summary),
                    icon = Icons.Rounded.Shield,
                    checked = blocking,
                    onCheckedChange = rememberUndoable(blocking, { switchText(adTitle, it) }) { AdBlock.setOn(context, it) },
                    onOpen = { onOpen(Routes.AD_BLOCK) },
                )
                HubValueRow(
                    title = stringResource(R.string.freeze_title),
                    summary = stringResource(R.string.freeze_home_summary),
                    value = if (freezing == 0) off else stringResource(R.string.rules_apps_count, freezing),
                    icon = Icons.Rounded.AcUnit,
                ) { onOpen(Routes.ZERO_FREEZE) }
            }
        }
    }
}

/** On-time notifications on Wi-Fi; nothing on a system that does not have it. */
@Composable
private fun PushRow(context: Context, cr: ContentResolver) {
    val item = remember {
        FeatureSpec.page(context, "notifications")?.sections.orEmpty()
            .flatMap { it.items }
            .firstOrNull { it.key == KEY_PUSH_KEEPALIVE }
    } ?: return
    var on by remember { mutableStateOf(FeatureSpec.switchValue(cr, item)) }
    HubToggleRow(
        title = FeatureSpec.text(context, item.title).orEmpty(),
        summary = FeatureSpec.text(context, item.summary),
        icon = Icons.Rounded.NotificationsActive,
        checked = on,
    ) { if (FeatureSpec.setSwitch(cr, item, it)) on = it }
}

/** Choices next to each other, each with a small picture of what it looks like. */
@Composable
private fun PictureChoices(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
private fun PictureChoice(
    name: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (selected) 26.dp else 14.dp)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(if (selected) colors.primary else rememberGrounds().row)
            .selectable(selected = selected, role = Role.RadioButton) {
                haptic(Haptic.CLICK)
                onClick()
            }
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(Modifier.clip(RoundedCornerShape(if (selected) 18.dp else 10.dp))) { picture() }
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onPrimary else colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** A page in miniature: the field on top, then rows. */
@Composable
private fun AppStylePicture(style: ZeroOneStyle) {
    val colors = MaterialTheme.colorScheme
    val field = rememberFieldColors(FieldTone.PRIMARY).container
    val expressive = style == ZeroOneStyle.EXPRESSIVE
    val slash = remember { SlashFieldShape(12.dp) }
    Column(
        modifier = Modifier.fillMaxWidth().height(84.dp).background(rememberGrounds().page),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (expressive) {
            Box(
                Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp).fillMaxWidth().height(30.dp)
                    .background(field, RoundedCornerShape(12.dp)),
            )
        } else {
            Box(Modifier.fillMaxWidth().height(38.dp).clip(slash).background(field))
        }
        listOf(colors.primary, colors.tertiary).forEach { tone ->
            Row(
                modifier = Modifier.padding(horizontal = 6.dp).fillMaxWidth().height(16.dp)
                    .background(rememberGrounds().row, RoundedCornerShape(5.dp))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Dot(if (expressive) tone else field, 10.dp)
                Box(Modifier.width(34.dp).height(4.dp).background(colors.onSurfaceVariant, RoundedCornerShape(2.dp)))
            }
        }
    }
}

@Composable
private fun Dot(color: Color, size: Dp) {
    Box(Modifier.width(size).height(size).background(color, RoundedCornerShape(size / 2)))
}

/** Mini QS-style preview thumbnail visually differentiating M3 Expressive, Liquid Glass & Liquid Acrylic. */
@Composable
internal fun MasterStyleWireframePreview(styleId: Int, isDark: Boolean) {
    val colors = MaterialTheme.colorScheme
    val previewShape = RoundedCornerShape(12.dp)

    when (styleId) {
        0 -> { // M3 Expressive (Monet tonal)
            val frameBg = if (isDark) {
                colors.primaryContainer.copy(alpha = 0.48f)
            } else {
                colors.primaryContainer.copy(alpha = 0.72f)
            }
            val pillInactive = if (isDark) {
                colors.primaryContainer.copy(alpha = 0.90f)
            } else {
                colors.surfaceContainerLowest.copy(alpha = 0.86f)
            }
            val pillActive = colors.primary
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(previewShape)
                    .background(frameBg)
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(pillInactive),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(15.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(pillActive),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(15.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(pillInactive),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.64f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(pillInactive),
                )
            }
        }

        1 -> { // Liquid Glass (frosted translucent glass with specular rim)
            val glassBrush = Brush.linearGradient(
                colors = if (isDark) {
                    listOf(Color(0xFF3E445A), Color(0xFF564463))
                } else {
                    listOf(Color(0xFFDCE2F2), Color(0xFFEBDFF2))
                },
            )
            val rimColor = if (isDark) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.84f)
            val pillActive = if (isDark) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.90f)
            val pillIdle = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.50f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(previewShape)
                    .background(glassBrush)
                    .border(0.8.dp, rimColor, previewShape)
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(pillIdle)
                        .border(0.6.dp, rimColor, RoundedCornerShape(6.dp)),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(15.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(pillActive)
                            .border(0.6.dp, rimColor, RoundedCornerShape(8.dp)),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(15.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(pillIdle)
                            .border(0.6.dp, rimColor, RoundedCornerShape(8.dp)),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.64f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(pillIdle)
                        .border(0.6.dp, rimColor, RoundedCornerShape(4.dp)),
                )
            }
        }

        else -> { // Liquid Acrylic (smoky neutral acrylic)
            val frameBg = if (isDark) Color(0xFF2B2E36) else Color(0xFFE4E6EC)
            val pillActive = if (isDark) Color(0xFF6B707C) else Color(0xFF7B8190)
            val pillIdle = if (isDark) Color(0xFF3F434D) else Color(0xFFCFD3DC)
            val rim = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(previewShape)
                    .background(frameBg)
                    .border(0.8.dp, rim, previewShape)
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(pillIdle),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(15.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(pillActive),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(15.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(pillIdle),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.64f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(pillIdle),
                )
            }
        }
    }
}
