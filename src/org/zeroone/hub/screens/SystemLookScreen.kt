/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.zeroone.hub.R
import org.zeroone.hub.ui.HubPage
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalZeroOneToast
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic

private const val KEY_LOCK_MEDIA = "ax_dynamic_bar_lockscreen_media_enabled"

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

/** The look in use, or -1 when its parts were set one by one. */
private fun activeLook(now: SystemLook): Int = SYSTEM_LOOKS.indexOfFirst {
    val panel = now.panel == it.panel || (it.panel == 7 && now.panel == 0)
    panel && now.shade == it.shade && now.island == it.island && now.islandLook == it.islandLook
}

/** The name of the look in use; parts that were set one by one have none of their own. */
@Composable
internal fun systemLookName(cr: ContentResolver): String =
    stringResource(SYSTEM_LOOKS.getOrNull(activeLook(SystemLook.read(cr)))?.name ?: R.string.hub_master_style_custom)

/** Quick Settings, notifications, the island and the volume panel in one look. */
@Composable
fun SystemLookScreen(onBack: () -> Unit) {
    val cr = LocalContext.current.contentResolver
    val toast = LocalZeroOneToast.current
    var system by remember { mutableStateOf(SystemLook.read(cr)) }
    val failed = stringResource(R.string.hub_save_failed)
    val title = stringResource(R.string.hub_master_style_title)
    val names = SYSTEM_LOOKS.map { stringResource(it.name) }
    val active = activeLook(system)

    HubPage(title = title, subtitle = stringResource(R.string.menu_system_look_note), onBack = onBack) {
        item(key = "system_look") {
            PictureChoices {
                SYSTEM_LOOKS.forEachIndexed { index, choice ->
                    PictureChoice(names[index], active == index, Modifier.weight(1f), onClick = {
                        if (active != index) {
                            val before = SystemLook.read(cr)
                            if (choice.write(cr)) {
                                toast?.show("$title: ${names[index]}") {
                                    before.write(cr)
                                    system = SystemLook.read(cr)
                                }
                            } else {
                                before.write(cr)
                                toast?.show(failed)
                            }
                            system = SystemLook.read(cr)
                        }
                    }) { MasterStyleWireframePreview(styleId = index, isDark = isSystemInDarkTheme()) }
                }
            }
        }
    }
}

/** Choices next to each other, each with a small picture of what it looks like. */
@Composable
internal fun PictureChoices(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
internal fun PictureChoice(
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

/** Mini QS-style preview thumbnail visually differentiating M3 Expressive, Liquid Glass & Liquid Acrylic. */
@Composable
private fun MasterStyleWireframePreview(styleId: Int, isDark: Boolean) {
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
