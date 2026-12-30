/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.zeroone.hub.R
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubPage
import org.zeroone.support.expressive.FieldTone
import org.zeroone.support.expressive.IconBadgeShape
import org.zeroone.support.expressive.KEY_ICON_BADGE_SHAPE
import org.zeroone.support.expressive.LocalIconBadgeShape
import org.zeroone.support.expressive.LocalZeroOneStyle
import org.zeroone.support.expressive.LocalZeroOneToast
import org.zeroone.support.expressive.RowBadge
import org.zeroone.support.expressive.SectionNote
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.SlashFieldShape
import org.zeroone.support.expressive.ZeroOneChips
import org.zeroone.support.expressive.ZeroOneSegments
import org.zeroone.support.expressive.ZeroOneStyle
import org.zeroone.support.expressive.rememberFieldColors
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberUndoable

// Read by the home page of Settings (org.zeroone.settings.ZeroOneHome). 0 and 1 were layouts of
// cards that it no longer has.
const val KEY_SETTINGS_HOME_LAYOUT = "zeroone_settings_home_layout"
const val SETTINGS_HOME_LIST = 2
const val SETTINGS_HOME_TILES = 3

// The icons page of Wallpaper & style, ThemePickerCustomizationOptionUtil.DESTINATION_ICONS there
private const val EXTRA_PICKER_DESTINATION = "destination"
private const val PICKER_DESTINATION_ICONS = "icons"

/** The icons of apps on the home screen, where Wallpaper & style shapes them; null without that app. */
internal fun appIconShapeIntent(context: Context): Intent? =
    Intent(Intent.ACTION_SET_WALLPAPER).setPackage("com.android.wallpaper")
        .putExtra(EXTRA_PICKER_DESTINATION, PICKER_DESTINATION_ICONS)
        .takeIf { it.resolveActivity(context.packageManager) != null }

/** The style, the home page and the icons of Settings and the ZeroOne apps. */
@Composable
fun SettingsStyleScreen(onBack: () -> Unit) {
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
    val style = LocalZeroOneStyle.current
    val toast = LocalZeroOneToast.current
    val failed = stringResource(R.string.hub_save_failed)
    val styleTitle = stringResource(R.string.hub_style_title)
    val styles = listOf(
        ZeroOneStyle.ZEROONE to "ZeroOne",
        ZeroOneStyle.EXPRESSIVE to stringResource(R.string.hub_master_style_m3),
    )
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
        item(key = "style") {
            Column {
                SectionTitle(styleTitle)
                PictureChoices {
                    styles.forEach { (choice, name) ->
                        PictureChoice(name, style == choice, Modifier.weight(1f), onClick = {
                            if (style != choice) {
                                if (ZeroOneStyle.write(context, choice)) {
                                    toast?.show("$styleTitle: $name") { ZeroOneStyle.write(context, style) }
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
