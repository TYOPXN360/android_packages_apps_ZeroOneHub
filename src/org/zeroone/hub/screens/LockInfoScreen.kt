/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.ContentResolver
import android.database.ContentObserver
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.zeroone.hub.R
import org.zeroone.hub.data.LockStudioStore
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.SettingSwitch
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic
import org.zeroone.support.expressive.rememberUndoable
import org.zeroone.support.lockinfo.LockInfoArt
import org.zeroone.support.lockinfo.LockInfoColors
import org.zeroone.support.lockinfo.LockInfoItem
import org.zeroone.support.lockinfo.LockInfoLook
import org.zeroone.support.lockinfo.LockInfoStyle
import org.zeroone.support.lockinfo.LockInfoValue
import org.zeroone.support.lockinfo.usesFahrenheit

/** The room the small pictures of the styles are drawn for, in dp */
private const val PICTURE_ROOM = 344f

@StringRes
private fun title(style: LockInfoStyle): Int =
    when (style) {
        LockInfoStyle.RINGS -> R.string.lock_info_style_rings
        LockInfoStyle.BAR -> R.string.lock_info_style_bar
        LockInfoStyle.TILES -> R.string.lock_info_style_tiles
    }

@StringRes
private fun title(item: LockInfoItem): Int =
    when (item) {
        LockInfoItem.BATTERY -> R.string.lock_info_battery
        LockInfoItem.VOLUME -> R.string.lock_info_volume
        LockInfoItem.CPU -> R.string.lock_info_cpu
        LockInfoItem.GPU -> R.string.lock_info_gpu
        LockInfoItem.TEMPERATURE -> R.string.lock_info_temperature
    }

private fun icon(item: LockInfoItem): ImageVector =
    when (item) {
        LockInfoItem.BATTERY -> Icons.Rounded.BatteryFull
        LockInfoItem.VOLUME -> Icons.Rounded.VolumeUp
        LockInfoItem.CPU -> Icons.Rounded.Memory
        LockInfoItem.GPU -> Icons.Rounded.Speed
        LockInfoItem.TEMPERATURE -> Icons.Rounded.DeviceThermostat
    }

/** The look of the info on the lock screen, or that there is none. */
@Composable
internal fun lockInfoName(cr: ContentResolver): String =
    readLockInfo(cr).let { stringResource(if (it.enabled) title(it.style) else R.string.state_off) }

private fun readLockInfo(cr: ContentResolver): LockInfoLook =
    LockInfoLook.read { key -> runCatching { Settings.Secure.getString(cr, key) }.getOrNull() }

/** Battery, volume, speeds and temperature under the clock of the lock screen. */
@Composable
fun LockInfoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val cr = context.contentResolver
    var look by remember { mutableStateOf(readLockInfo(cr)) }
    DisposableEffect(cr) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                look = readLockInfo(cr)
            }
        }
        LockInfoLook.KEYS.forEach { cr.registerContentObserver(Settings.Secure.getUriFor(it), false, observer) }
        onDispose { cr.unregisterContentObserver(observer) }
    }

    /** Stores one value and shows it at once. */
    fun save(key: String, value: String) {
        runCatching { Settings.Secure.putString(cr, key, value) }
        look = readLockInfo(cr)
    }

    val configuration = LocalConfiguration.current
    val fahrenheit = remember(configuration) { usesFahrenheit(configuration.locales[0]) }
    val sample = remember(fahrenheit) { sampleValues(fahrenheit) }
    val art = remember { LockInfoArt() }
    // Only the graphics of Qualcomm chips tell their speed
    val offered = remember {
        LockInfoItem.entries.filter { it != LockInfoItem.GPU || File("/sys/class/kgsl/kgsl-3d0").exists() }
    }
    val pickStyle = rememberUndoable(
        value = look.style,
        text = { stringResource(title(it)) },
        set = { save(LockInfoLook.STYLE, it.id.toString()) },
    )

    HubPage(
        title = stringResource(R.string.lock_info_title),
        subtitle = stringResource(R.string.lock_info_summary),
        onBack = onBack,
        hero = { LockPicture(look, sample, art) },
    ) {
        item(key = "lock_info_on") {
            HubGroup(title = null) {
                SettingSwitch(
                    title = stringResource(R.string.lock_info_enable_title),
                    subtitle = stringResource(R.string.lock_info_enable_summary),
                    checked = look.enabled,
                    icon = Icons.Rounded.Lock,
                    onCheckedChange = { save(LockInfoLook.ENABLED, if (it) "1" else "0") },
                )
            }
        }
        item(key = "lock_info_style") {
            Row(
                modifier = Modifier.selectableGroup().alpha(if (look.enabled) 1f else 0.45f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LockInfoStyle.entries.forEach { style ->
                    StyleCard(
                        style = style,
                        selected = style == look.style,
                        enabled = look.enabled,
                        sample = sample,
                        art = art,
                        modifier = Modifier.weight(1f),
                        onClick = { pickStyle(style) },
                    )
                }
            }
        }
        item(key = "lock_info_items") {
            HubGroup(
                title = stringResource(R.string.lock_info_items),
                note = stringResource(R.string.lock_info_note),
            ) {
                offered.forEach { entry ->
                    SettingSwitch(
                        title = stringResource(title(entry)),
                        subtitle = null,
                        checked = entry in look.items,
                        icon = icon(entry),
                        enabled = look.enabled,
                        onCheckedChange = { on ->
                            save(LockInfoLook.ITEMS, LockInfoLook.write(if (on) look.items + entry else look.items - entry))
                        },
                    )
                }
            }
        }
        item(key = "lock_info_aod") {
            HubGroup(title = null) {
                SettingSwitch(
                    title = stringResource(R.string.lock_info_aod_title),
                    subtitle = stringResource(R.string.lock_info_aod_summary),
                    checked = look.alwaysOn,
                    icon = Icons.Rounded.NightlightRound,
                    enabled = look.enabled && look.items.any { it.isCalm },
                    onCheckedChange = { save(LockInfoLook.ALWAYS_ON, if (it) "1" else "0") },
                )
            }
        }
    }
}

private fun sampleValues(fahrenheit: Boolean): List<LockInfoValue> =
    listOf(
        LockInfoValue.battery(78, isCharging = false),
        LockInfoValue.volume(9, 20),
        LockInfoValue.cpu(1_900_000, 3_200_000),
        LockInfoValue.gpu(443, 1000),
        LockInfoValue.temperature(340, fahrenheit),
    )

private class LockWallpaper(val picture: Bitmap?, val isLight: Boolean)

/** The clock and the info on the wallpaper of the lock screen, drawn by the code SystemUI uses. */
@Composable
private fun LockPicture(look: LockInfoLook, sample: List<LockInfoValue>, art: LockInfoArt) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current.density
    val wallpaper by produceState<LockWallpaper?>(null) {
        value = withContext(Dispatchers.IO) {
            val hints = runCatching {
                WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_LOCK)?.colorHints
            }.getOrNull() ?: 0
            LockWallpaper(
                picture = runCatching { LockStudioStore.loadLockscreenWallpaper(context, 1080) }.getOrNull(),
                isLight = (hints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0,
            )
        }
    }
    // Without a picture, for a live wallpaper, the ground is dark
    val picture = wallpaper?.picture
    val darkInk = picture != null && wallpaper?.isLight == true
    val colors = remember(context, configuration, darkInk) { LockInfoColors.of(context, darkInk) }
    val time = remember { DateFormat.getTimeFormat(context).format(Date()) }
    val values = sample.filter { it.item in look.items }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF1A2038)),
        contentAlignment = Alignment.Center,
    ) {
        if (picture != null) {
            Image(
                bitmap = remember(picture) { picture.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 208.dp)
                .animateContentSize()
                .padding(horizontal = 12.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = time,
                color = Color(colors.ink),
                fontSize = 52.sp,
                lineHeight = 54.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (look.enabled && values.isNotEmpty()) {
                Canvas(Modifier.fillMaxWidth().height(LockInfoArt.height(look.style, compact = false).dp)) {
                    drawIntoCanvas {
                        art.draw(it.nativeCanvas, size.width, density, look.style, values, colors)
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleCard(
    style: LockInfoStyle,
    selected: Boolean,
    enabled: Boolean,
    sample: List<LockInfoValue>,
    art: LockInfoArt,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val haptic = rememberHaptic()
    val scheme = MaterialTheme.colorScheme
    val ground = if (selected) scheme.primary else rememberGrounds().row
    val ink = if (selected) scheme.onPrimary else scheme.onSurface
    // Tiles show the battery large beside four small ones, the others have room for four
    val values = remember(sample, style) {
        if (style == LockInfoStyle.TILES) sample else sample.filter { it.item != LockInfoItem.GPU }
    }
    val colors = remember(ground, ink) {
        LockInfoColors(
            ink = ink.toArgb(),
            glass = ink.copy(alpha = 0.10f).toArgb(),
            edge = ink.copy(alpha = 0.22f).toArgb(),
            track = ink.copy(alpha = 0.26f).toArgb(),
            accent = ink.toArgb(),
            battery = ink.toArgb(),
            tile = ink.toArgb(),
            onTile = ground.toArgb(),
            slash = ground.copy(alpha = 0.6f).toArgb(),
        )
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(if (selected) 22.dp else 14.dp))
            .background(ground)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton) {
                haptic(Haptic.CLICK)
                onClick()
            }
            .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(44.dp)) {
            val unit = size.width / PICTURE_ROOM
            val height = LockInfoArt.height(style, compact = false) * unit
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                val count = canvas.save()
                canvas.translate(0f, (size.height - height) / 2)
                art.draw(canvas, size.width, unit, style, values, colors)
                canvas.restoreToCount(count)
            }
        }
        Text(
            text = stringResource(title(style)),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
