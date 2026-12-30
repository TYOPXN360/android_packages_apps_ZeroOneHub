/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.zeroone.hub.R
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubPage
import org.zeroone.support.expressive.IconBadgeShape
import org.zeroone.support.expressive.KEY_ICON_BADGE_SHAPE
import org.zeroone.support.expressive.LocalIconBadgeShape
import org.zeroone.support.expressive.RowBadge
import org.zeroone.support.expressive.ZeroOneChips
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.ZeroOneSegments
import org.zeroone.support.expressive.rememberUndoable

// Read by the home page of Settings (org.zeroone.settings.ZeroOneHome). 0 and 1 were layouts of
// cards that it no longer has.
const val KEY_SETTINGS_HOME_LAYOUT = "zeroone_settings_home_layout"
const val SETTINGS_HOME_LIST = 2
const val SETTINGS_HOME_TILES = 3

// The icons page of Wallpaper & style, ThemePickerCustomizationOptionUtil.DESTINATION_ICONS there
private const val EXTRA_PICKER_DESTINATION = "destination"
private const val PICKER_DESTINATION_ICONS = "icons"

/** The home page of Settings and the ground of the icons in Settings and the ZeroOne apps. */
@Composable
fun SettingsStyleScreen(onOpenIconPacks: () -> Unit = {}, onBack: () -> Unit) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    var layout by remember {
        mutableIntStateOf(
            runCatching { Settings.System.getInt(resolver, KEY_SETTINGS_HOME_LAYOUT, SETTINGS_HOME_LIST) }
                .getOrDefault(SETTINGS_HOME_LIST)
                .let { if (it == SETTINGS_HOME_TILES) it else SETTINGS_HOME_LIST },
        )
    }
    val shape = LocalIconBadgeShape.current
    val layouts = listOf(
        SETTINGS_HOME_LIST to stringResource(R.string.settings_layout_list),
        SETTINGS_HOME_TILES to stringResource(R.string.settings_layout_tiles),
    )
    val shapes = listOf(
        IconBadgeShape.SCALLOP to stringResource(R.string.icon_shape_scallop),
        IconBadgeShape.CIRCLE to stringResource(R.string.icon_shape_circle),
        IconBadgeShape.SQUIRCLE to stringResource(R.string.icon_shape_squircle),
        IconBadgeShape.ROUNDED_SQUARE to stringResource(R.string.icon_shape_rounded),
        IconBadgeShape.NONE to stringResource(R.string.icon_shape_none),
    )
    val pickLayout = rememberUndoable(
        value = layout,
        text = { value -> layouts.first { it.first == value }.second },
        set = {
            layout = it
            runCatching { Settings.System.putInt(resolver, KEY_SETTINGS_HOME_LAYOUT, it) }
        },
    )
    val pickShape = rememberUndoable(
        value = shape,
        text = { value -> shapes.first { it.first == value }.second },
        set = { runCatching { Settings.System.putInt(resolver, KEY_ICON_BADGE_SHAPE, it.id) } },
    )
    val appIcons = remember(context) {
        Intent(Intent.ACTION_SET_WALLPAPER).setPackage("com.android.wallpaper")
            .putExtra(EXTRA_PICKER_DESTINATION, PICKER_DESTINATION_ICONS)
            .takeIf { it.resolveActivity(context.packageManager) != null }
    }
    HubPage(
        title = stringResource(R.string.settings_style_title),
        subtitle = stringResource(R.string.settings_style_subtitle),
        onBack = onBack,
        hero = {
            // The icons as they look now
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(Icons.Rounded.Wifi, Icons.Rounded.Palette, Icons.Rounded.Speed, Icons.Rounded.Tune)
                    .forEachIndexed { index, icon ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            RowBadge(icon, size = 56.dp, turn = index)
                        }
                    }
            }
        },
    ) {
        item(key = "home") {
            HubGroup(title = stringResource(R.string.settings_style_layout_section)) {
                ZeroOneSegments(layouts, layout, Modifier.padding(12.dp), onSelect = pickLayout)
            }
        }
        item(key = "icon_shape") {
            HubGroup(title = stringResource(R.string.settings_style_icon_section)) {
                ZeroOneChips(shapes, shape, Modifier.padding(12.dp), onSelect = pickShape)
            }
        }
        // These two reach beyond Settings and the Hub
        item(key = "other_icons") {
            HubGroup(title = null) {
                if (appIcons != null) {
                    ZeroOneRow(
                        title = stringResource(R.string.settings_style_app_icons_title),
                        summary = stringResource(R.string.settings_style_app_icons_summary),
                        icon = Icons.Rounded.Apps,
                        onClick = { runCatching { context.startActivity(appIcons) } },
                    )
                }
                ZeroOneRow(
                    title = stringResource(R.string.icon_packs_title),
                    summary = stringResource(R.string.icon_packs_home_summary),
                    icon = Icons.Rounded.GridView,
                    onClick = onOpenIconPacks,
                )
            }
        }
    }
}
