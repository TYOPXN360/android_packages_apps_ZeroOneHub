/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.BatteryManager
import android.provider.Settings
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lineageos.providers.LineageSettings
import org.zeroone.hub.R
import org.zeroone.hub.data.IconPackController
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.hub.data.LockStudioStore
import org.zeroone.hub.data.QsLook
import org.zeroone.support.charging.ChargingStyle
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalAnimationsEnabled
import org.zeroone.support.expressive.rememberHaptic

/** The three places on the phone that the Hub's first page shows. */
internal enum class Scene(@StringRes val label: Int, @StringRes val heading: Int) {
    LOCK(R.string.home_lockscreen_title, R.string.hub_on_lock),
    PANELS(R.string.hub_scene_panels, R.string.hub_on_panels),
    HOME(R.string.hub_scene_home, R.string.hub_on_home),
}

/** What the drawn phone looks like: the same settings the real one follows. */
@Immutable
internal class StageLook(
    val lock: LockStudioConfig,
    val panel: QsLook,
    val batteryStyle: Int,
    val batteryPercentInside: Boolean,
    val batteryLevel: Int,
    val volumeStyle: Int,
    val volumeOnLeft: Boolean,
    val islandOn: Boolean,
    val islandTheme: Int,
    val notificationStyle: Int,
    val backArrow: Int,
    val recents: Int,
    val recentsCorner: Int,
    val iconPack: String?,
    val charging: ChargingStyle,
    val lockInfo: Boolean,
) {
    companion object {
        fun read(context: Context): StageLook {
            val cr = context.contentResolver
            fun secure(key: String, def: Int) =
                runCatching { Settings.Secure.getInt(cr, key, def) }.getOrDefault(def)
            fun system(key: String, def: Int) =
                runCatching { Settings.System.getInt(cr, key, def) }.getOrDefault(def)
            fun lineage(key: String) =
                runCatching { LineageSettings.System.getInt(cr, key, 0) }.getOrDefault(0)
            val level = context.getSystemService(BatteryManager::class.java)
                ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0
            val recents = system(KEY_RECENTS_CORNER_STYLE, RECENTS_STYLE_SYSTEM)
            return StageLook(
                lock = LockStudioStore.loadConfig(context),
                lockInfo = lockInfoEnabled(cr),
                panel = QsLook.read(cr),
                batteryStyle = lineage(LineageSettings.System.STATUS_BAR_BATTERY_STYLE),
                batteryPercentInside = lineage(LineageSettings.System.STATUS_BAR_SHOW_BATTERY_PERCENT) == 1,
                batteryLevel = if (level in 1..100) level else 72,
                volumeStyle = secure(KEY_VOLUME_PANEL_STYLE, 0).coerceIn(0, 5),
                volumeOnLeft = runCatching {
                    LineageSettings.Secure.getInt(cr, LineageSettings.Secure.VOLUME_PANEL_ON_LEFT, 0) != 0
                }.getOrDefault(false),
                islandOn = system(KEY_DYNAMIC_ISLAND_ENABLED, 0) == 1 || secure(KEY_DYNAMIC_BAR_ENABLED, 0) == 1,
                islandTheme = secure(KEY_DYNAMIC_BAR_THEME, 0).coerceIn(0, 6),
                notificationStyle = secure(KEY_NOTIF_SHADE_STYLE, 0),
                backArrow = secure(KEY_BACK_ARROW_STYLE, 0),
                recents = recents,
                recentsCorner = recentsCornerDp(recents, system(KEY_RECENTS_CORNER_RADIUS, 24)),
                iconPack = runCatching { IconPackController(context).activePackLabel() }.getOrNull(),
                charging = readChargingStyle(context),
            )
        }
    }
}

private val PHONE_WIDTH = 256.dp
private val PHONE_HEIGHT = 372.dp
private val FRAME = 7.dp
private val Frame = Color(0xFF08090C)
private val FrameShape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)
private val ScreenShape = RoundedCornerShape(topStart = 33.dp, topEnd = 33.dp)

/** How tall a phone's screen is for its width; the stage shows its upper part. */
private const val SCREEN_ASPECT = 2.17f

@Composable
private fun rememberLockWallpaper(): Bitmap? {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching { LockStudioStore.loadLockscreenWallpaper(context, 1280) }.getOrNull()
        }
    }
    return bitmap
}

/**
 * The upper part of the phone as it is set up now. Touching something on it opens the page that
 * changes it. A frame around each part shows for a moment where one can touch; the same parts are
 * listed by name under the phone.
 */
@Composable
internal fun PhoneStage(scene: Scene, look: StageLook, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val animate = LocalAnimationsEnabled.current
    val hint = remember { Animatable(0f) }
    LaunchedEffect(scene, animate) {
        if (!animate) {
            hint.snapTo(0.5f)
            return@LaunchedEffect
        }
        hint.snapTo(0f)
        hint.animateTo(0.85f, tween(450, delayMillis = 250))
        hint.animateTo(0f, tween(900, delayMillis = 700))
    }
    val lockWallpaper = rememberLockWallpaper()
    val homeWallpaper = rememberHomeWallpaper()
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(
            modifier = Modifier
                .width(PHONE_WIDTH)
                .height(PHONE_HEIGHT)
                .background(Frame, FrameShape)
                .padding(start = FRAME, top = FRAME, end = FRAME)
                .clip(ScreenShape),
        ) {
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                val alpha = { hint.value }
                when (scene) {
                    Scene.LOCK -> LockScene(look, lockWallpaper, alpha, onOpen)
                    Scene.PANELS -> PanelScene(look, homeWallpaper, alpha, onOpen)
                    Scene.HOME -> HomeScene(look, homeWallpaper, alpha, onOpen)
                }
            }
        }
    }
}

/** A part of the drawn phone that opens a page; [label] is what a screen reader calls it. */
@Composable
private fun Hotspot(
    label: String,
    hint: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    corner: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val haptic = rememberHaptic()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .clickable(role = Role.Button) {
                haptic(Haptic.CLICK)
                onClick()
            }
            .semantics { contentDescription = label }
            .drawBehind {
                val a = hint()
                if (a > 0f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = a),
                        cornerRadius = CornerRadius(corner.toPx()),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun Wallpaper(bitmap: Bitmap?, dim: Float = 0f) {
    val colors = MaterialTheme.colorScheme
    if (bitmap != null) {
        Image(
            bitmap = remember(bitmap) { bitmap.asImageBitmap() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        // A live wallpaper has no picture
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(colors.primary, colors.tertiary))))
    }
    if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
}

/** The status bar: the time, the island in the middle, and the battery on the right. */
@Composable
private fun BoxScope.StatusBar(look: StageLook, hint: () -> Float, onOpen: (String) -> Unit, withTime: Boolean = true) {
    if (withTime) {
        Text(
            text = stageTime(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 20.dp, top = 12.dp),
        )
    }
    Hotspot(
        label = stringResource(R.string.di_nav_title),
        hint = hint,
        onClick = { onOpen(Routes.DYNAMIC_ISLAND_STYLE) },
        modifier = Modifier.align(Alignment.TopCenter).size(width = 104.dp, height = 44.dp),
        corner = 18.dp,
    ) {
        if (look.islandOn) {
            val palette = previewPaletteFor(look.islandTheme, MaterialTheme.colorScheme.primary)
            Row(
                modifier = Modifier
                    .size(width = 88.dp, height = 24.dp)
                    .clip(CircleShape)
                    .background(palette.chipFill)
                    .then(
                        palette.chipBorder?.let { Modifier.border(1.dp, it, CircleShape) } ?: Modifier,
                    )
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Icon(Icons.Rounded.MusicNote, null, tint = palette.chipContent, modifier = Modifier.size(13.dp))
                Text("2:14", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.chipContent)
            }
        } else {
            Box(Modifier.size(14.dp).background(Color.Black, CircleShape))
        }
    }
    Hotspot(
        label = stringResource(R.string.bat2_title),
        hint = hint,
        onClick = { onOpen(Routes.BATTERY_ICON_STYLE) },
        modifier = Modifier.align(Alignment.TopEnd).padding(end = 4.dp).size(width = 66.dp, height = 44.dp),
        corner = 18.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(Icons.Rounded.Wifi, null, modifier = Modifier.size(12.dp))
            Icon(Icons.Rounded.SignalCellularAlt, null, modifier = Modifier.size(12.dp))
            BatteryPreviewIcon(
                styleId = look.batteryStyle,
                level = look.batteryLevel,
                showInside = look.batteryPercentInside,
                charging = false,
                powerSave = false,
                ink = Color.White,
                heightDp = 13f,
            )
        }
    }
}

@Composable
private fun stageTime(): String {
    val context = LocalContext.current
    return remember { DateFormat.getTimeFormat(context).format(Date()) }
}

@Composable
private fun BoxScope.LockScene(look: StageLook, wallpaper: Bitmap?, hint: () -> Float, onOpen: (String) -> Unit) {
    val density = LocalDensity.current.density
    val width = PHONE_WIDTH - FRAME * 2
    val height = width * SCREEN_ASPECT
    if (look.lock.enabled) {
        // Drawn as tall as a real screen, so the clock is where it really is; the rest is cut off
        LockStudioPreviewCanvas(
            config = look.lock,
            wallpaper = remember(wallpaper) { wallpaper?.asImageBitmap() },
            subjectCutout = null,
            aodPreview = false,
            notifPreview = false,
            interactiveDrag = false,
            modifier = Modifier
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .size(width, height),
        )
    } else {
        Wallpaper(wallpaper, dim = 0.12f)
        Text(
            text = stageTime(),
            fontSize = 54.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 86.dp),
        )
    }
    val clock = remember(look.lock, density) {
        val box = if (look.lock.enabled) {
            runCatching { lockStudioClockBox(look.lock, width.value * density, height.value * density, density) }
                .getOrNull()
        } else {
            null
        }
        clockSpot(box, density, width, PHONE_HEIGHT - FRAME)
    }
    Hotspot(
        label = stringResource(R.string.lock_studio_title),
        hint = hint,
        onClick = { onOpen(Routes.LOCK_STUDIO) },
        modifier = Modifier.offset(x = clock.x, y = clock.y).size(clock.width, clock.height),
        corner = 20.dp,
    )
    StatusBar(look, hint, onOpen, withTime = false)
}

private class Spot(val x: Dp, val y: Dp, val width: Dp, val height: Dp)

/** Where the clock can be touched: around the clock, but never under the status bar or cut off. */
private fun clockSpot(box: RectF?, density: Float, width: Dp, height: Dp): Spot {
    val fallback = Spot(18.dp, 76.dp, width - 36.dp, 96.dp)
    if (box == null || box.isEmpty) return fallback
    val left = (box.left / density - 8f).coerceIn(8f, width.value / 2)
    val right = (box.right / density + 8f).coerceIn(width.value / 2, width.value - 8f)
    val top = (box.top / density - 8f).coerceIn(48f, height.value - 72f)
    val bottom = (box.bottom / density + 8f).coerceIn(top + 56f, height.value - 8f)
    return Spot(left.dp, top.dp, (right - left).dp, (bottom - top).dp)
}

@Composable
private fun BoxScope.PanelScene(look: StageLook, wallpaper: Bitmap?, hint: () -> Float, onOpen: (String) -> Unit) {
    Wallpaper(wallpaper, dim = 0.42f)
    Column(
        modifier = Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 40.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Hotspot(
            label = stringResource(R.string.qs_style_title),
            hint = hint,
            onClick = { onOpen(Routes.QS_STYLE) },
            modifier = Modifier.fillMaxWidth().weight(1f),
            corner = 22.dp,
        ) {
            QsLookPreview(look.panel, wallpaper, Modifier.fillMaxSize())
        }
        val notification: @Composable (Modifier) -> Unit = { m ->
            Hotspot(
                label = stringResource(R.string.home_notifications_title),
                hint = hint,
                onClick = { onOpen(Routes.feature("notifications")) },
                modifier = m.height(116.dp),
                corner = 22.dp,
            ) { NotificationSketch(look.notificationStyle) }
        }
        val volume: @Composable () -> Unit = {
            Hotspot(
                label = stringResource(R.string.vol_style_title),
                hint = hint,
                onClick = { onOpen(Routes.VOLUME_PANEL_STYLE) },
                modifier = Modifier.size(width = 104.dp, height = 116.dp),
                corner = 22.dp,
            ) { VolumeStyleGlyph(styleId = look.volumeStyle, scale = 0.6f) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (look.volumeOnLeft) volume()
            notification(Modifier.weight(1f))
            if (!look.volumeOnLeft) volume()
        }
    }
    StatusBar(look, hint, onOpen)
}

/** Two notifications in the chosen look. */
@Composable
private fun NotificationSketch(style: Int) {
    val colors = MaterialTheme.colorScheme
    val glass = style == 1 || style == 4
    val outline = style == 3
    val ground = when {
        outline -> Color.Black.copy(alpha = 0.35f)
        glass -> Color.White.copy(alpha = if (style == 4) 0.18f else 0.30f)
        else -> colors.surfaceContainerHigh
    }
    val ink = if (glass || outline) Color.White else colors.onSurface
    val edge = if (glass || outline) Color.White.copy(alpha = 0.55f) else Color.Transparent
    Column(
        modifier = Modifier.fillMaxSize().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
    ) {
        repeat(2) { index ->
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(shape)
                    .background(ground)
                    .border(1.dp, edge, shape)
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(20.dp).background(if (index == 0) colors.primary else colors.tertiary, CircleShape))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.width(46.dp).height(5.dp).background(ink, CircleShape))
                    Box(Modifier.width(34.dp).height(4.dp).background(ink.copy(alpha = 0.5f), CircleShape))
                }
            }
        }
    }
}

private val APP_ICONS: List<ImageVector> = listOf(
    Icons.Rounded.CalendarMonth, Icons.Rounded.Folder, Icons.Rounded.Photo, Icons.Rounded.Settings,
    Icons.Rounded.Call, Icons.Rounded.ChatBubble, Icons.Rounded.Language, Icons.Rounded.PhotoCamera,
)

@Composable
private fun BoxScope.HomeScene(look: StageLook, wallpaper: Bitmap?, hint: () -> Float, onOpen: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Wallpaper(wallpaper)
    Column(
        modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 54.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Hotspot(
            label = stringResource(R.string.recents_style_title),
            hint = hint,
            onClick = { onOpen(Routes.RECENTS_STYLE) },
            modifier = Modifier.fillMaxWidth().weight(1f),
            corner = 24.dp,
        ) {
            // The corners of the cards are the real ones, made as much smaller as the phone is
            val shape = RoundedCornerShape((look.recentsCorner * 0.7f).dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(colors.primaryContainer, colors.surface, colors.tertiaryContainer).forEachIndexed { i, c ->
                    Box(Modifier.size(width = if (i == 1) 84.dp else 40.dp, height = 132.dp).clip(shape).background(c))
                }
            }
        }
        Hotspot(
            label = stringResource(R.string.icon_packs_title),
            hint = hint,
            onClick = { onOpen(Routes.ICON_PACKS) },
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            corner = 24.dp,
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                APP_ICONS.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { icon ->
                            Box(
                                modifier = Modifier.size(40.dp).background(colors.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    Hotspot(
        label = stringResource(R.string.back_arrow_title),
        hint = hint,
        onClick = { onOpen(Routes.BACK_ARROW_STYLE) },
        modifier = Modifier.align(Alignment.CenterStart).padding(bottom = 72.dp).size(48.dp),
        corner = 24.dp,
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(width = 28.dp, height = 44.dp)
                .clip(RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp))
                .background(colors.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.ChevronLeft, null, tint = colors.onPrimary, modifier = Modifier.size(22.dp))
        }
    }
    StatusBar(look, hint, onOpen)
}
