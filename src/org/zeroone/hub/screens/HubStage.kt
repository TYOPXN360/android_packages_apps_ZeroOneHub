/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.Context
import android.graphics.Bitmap
import android.os.BatteryManager
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lineageos.providers.LineageSettings
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.hub.data.LockStudioStore
import org.zeroone.hub.data.QsLook

/** The parts of the phone that a page of the Hub shows a picture of. */
internal enum class Scene { LOCK, BAR, PANEL, HOME }

/** What the drawn phone looks like: the same settings the real one follows. */
@Immutable
internal class StageLook(
    val lock: LockStudioConfig,
    val panel: QsLook,
    val batteryStyle: Int,
    val batteryPercentInside: Boolean,
    val batteryLevel: Int,
    val islandOn: Boolean,
    val islandTheme: Int,
) {
    companion object {
        fun read(context: Context): StageLook {
            val cr = context.contentResolver
            fun lineage(key: String) =
                runCatching { LineageSettings.System.getInt(cr, key, 0) }.getOrDefault(0)
            val level = context.getSystemService(BatteryManager::class.java)
                ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0
            return StageLook(
                lock = LockStudioStore.loadConfig(context),
                panel = QsLook.read(cr),
                batteryStyle = lineage(LineageSettings.System.STATUS_BAR_BATTERY_STYLE),
                batteryPercentInside = lineage(LineageSettings.System.STATUS_BAR_SHOW_BATTERY_PERCENT) == 1,
                batteryLevel = if (level in 1..100) level else 72,
                islandOn = islandOn(cr),
                islandTheme = readIslandPalette(cr),
            )
        }
    }
}

private val PHONE_WIDTH = 270.dp

/** How much of the phone is shown: its upper part, and for the status bar little more than that. */
private val STAGE_HEIGHT = 204.dp
private val BAR_HEIGHT = 78.dp

/** The status bar alone is drawn larger, because its icons are small. */
private const val BAR_ZOOM = 1.25f
private val FRAME = 7.dp
private val Frame = Color(0xFF08090C)
private val FrameShape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)
private val ScreenShape = RoundedCornerShape(topStart = 33.dp, topEnd = 33.dp)

/** How tall a phone's screen is for its width. */
private const val SCREEN_ASPECT = 2.17f

/** Room for the whole panel; what does not fit on the stage is cut off. */
private val PANEL_HEIGHT = 250.dp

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

/** The upper part of the phone as it is set up now. The rows below it say the same in words. */
@Composable
internal fun PhoneStage(scene: Scene, look: StageLook, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val zoom = if (scene == Scene.BAR) BAR_ZOOM else 1f
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * zoom, density.fontScale),
            LocalContentColor provides Color.White,
        ) {
            Box(
                modifier = Modifier
                    .width(PHONE_WIDTH)
                    .height(if (scene == Scene.BAR) BAR_HEIGHT else STAGE_HEIGHT)
                    .clearAndSetSemantics { }
                    .background(Frame, FrameShape)
                    .padding(start = FRAME, top = FRAME, end = FRAME)
                    .clip(ScreenShape),
            ) {
                when (scene) {
                    Scene.LOCK -> LockScene(look)
                    Scene.BAR -> {
                        Wallpaper(rememberHomeWallpaper())
                        StatusBar(look)
                    }
                    Scene.PANEL -> PanelScene(look)
                    Scene.HOME -> HomeScene(look)
                }
            }
        }
    }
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
private fun BoxScope.StatusBar(look: StageLook, withTime: Boolean = true) {
    if (withTime) {
        Text(
            text = stageTime(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 20.dp, top = 12.dp),
        )
    }
    Box(
        modifier = Modifier.align(Alignment.TopCenter).height(44.dp),
        contentAlignment = Alignment.Center,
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
    Row(
        modifier = Modifier.align(Alignment.TopEnd).padding(end = 14.dp).height(44.dp),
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

@Composable
private fun stageTime(): String {
    val context = LocalContext.current
    return remember { DateFormat.getTimeFormat(context).format(Date()) }
}

@Composable
private fun BoxScope.LockScene(look: StageLook) {
    val wallpaper = rememberLockWallpaper()
    val width = PHONE_WIDTH - FRAME * 2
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
                .size(width, width * SCREEN_ASPECT),
        )
    } else {
        Wallpaper(wallpaper, dim = 0.12f)
        Text(
            text = stageTime(),
            fontSize = 54.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 72.dp),
        )
    }
    StatusBar(look, withTime = false)
}

@Composable
private fun BoxScope.PanelScene(look: StageLook) {
    val wallpaper = rememberHomeWallpaper()
    Wallpaper(wallpaper, dim = 0.42f)
    QsLookPreview(
        look.panel,
        wallpaper,
        Modifier
            .padding(start = 8.dp, end = 8.dp, top = 40.dp)
            .wrapContentHeight(Alignment.Top, unbounded = true)
            .fillMaxWidth()
            .height(PANEL_HEIGHT)
            .clip(RoundedCornerShape(22.dp)),
    )
    StatusBar(look)
}

private val APP_ICONS: List<ImageVector> = listOf(
    Icons.Rounded.CalendarMonth, Icons.Rounded.Folder, Icons.Rounded.Photo, Icons.Rounded.Settings,
    Icons.Rounded.Call, Icons.Rounded.ChatBubble, Icons.Rounded.Language, Icons.Rounded.PhotoCamera,
)

/** Apps in the colors of the theme. */
@Composable
private fun BoxScope.HomeScene(look: StageLook) {
    val colors = MaterialTheme.colorScheme
    val grounds = listOf(
        colors.primaryContainer to colors.onPrimaryContainer,
        colors.tertiaryContainer to colors.onTertiaryContainer,
        colors.secondaryContainer to colors.onSecondaryContainer,
    )
    Wallpaper(rememberHomeWallpaper())
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 58.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        APP_ICONS.chunked(4).forEachIndexed { line, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEachIndexed { place, icon ->
                    val (ground, ink) = grounds[(line + place) % grounds.size]
                    Box(
                        modifier = Modifier.size(42.dp).background(ground, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(icon, null, tint = ink, modifier = Modifier.size(21.dp)) }
                }
            }
        }
    }
    StatusBar(look)
}
