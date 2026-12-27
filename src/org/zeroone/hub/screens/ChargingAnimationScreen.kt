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
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.zeroone.hub.R
import org.zeroone.hub.data.LockStudioStore
import org.zeroone.hub.ui.HubPage
import org.zeroone.support.charging.ChargingArt
import org.zeroone.support.charging.ChargingColors
import org.zeroone.support.charging.ChargingFrame
import org.zeroone.support.charging.ChargingStyle
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalAnimationsEnabled
import org.zeroone.support.expressive.SectionNote
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic
import org.zeroone.support.expressive.rememberUndoable

/** A moment at which every animation shows what it is, for the small pictures. */
private const val STILL = 1.9f

/** By then the calm animation is the only one left. */
private const val CALM = ChargingArt.DURATION + 0.6f

private const val COLUMNS = 4
private const val SCREEN_ASPECT = 360f / 780f

/** What the phone does behind an animation that covers it, as SystemUI does it. */
private val Shade = Color(0xFF0A080A)

@StringRes
internal fun chargingStyleTitle(style: ChargingStyle): Int =
    when (style) {
        ChargingStyle.NONE -> R.string.chg_none
        ChargingStyle.RIPPLE -> R.string.chg_ripple
        ChargingStyle.BOLT -> R.string.chg_bolt
        ChargingStyle.EDGE_GLOW -> R.string.chg_edge
        ChargingStyle.LIQUID -> R.string.chg_liquid
        ChargingStyle.ORBIT -> R.string.chg_orbit
        ChargingStyle.BLOOM -> R.string.chg_bloom
        ChargingStyle.PARTICLES -> R.string.chg_particles
        ChargingStyle.AURORA -> R.string.chg_aurora
        ChargingStyle.CURRENT -> R.string.chg_current
        ChargingStyle.BIG_NUMBER -> R.string.chg_number
        ChargingStyle.DOT_GRID -> R.string.chg_dots
    }

@StringRes
private fun chargingStyleText(style: ChargingStyle): Int =
    when (style) {
        ChargingStyle.NONE -> R.string.chg_none_sub
        ChargingStyle.RIPPLE -> R.string.chg_ripple_sub
        ChargingStyle.BOLT -> R.string.chg_bolt_sub
        ChargingStyle.EDGE_GLOW -> R.string.chg_edge_sub
        ChargingStyle.LIQUID -> R.string.chg_liquid_sub
        ChargingStyle.ORBIT -> R.string.chg_orbit_sub
        ChargingStyle.BLOOM -> R.string.chg_bloom_sub
        ChargingStyle.PARTICLES -> R.string.chg_particles_sub
        ChargingStyle.AURORA -> R.string.chg_aurora_sub
        ChargingStyle.CURRENT -> R.string.chg_current_sub
        ChargingStyle.BIG_NUMBER -> R.string.chg_number_sub
        ChargingStyle.DOT_GRID -> R.string.chg_dots_sub
    }

internal fun readChargingStyle(context: Context): ChargingStyle =
    ChargingStyle.of(
        runCatching {
            Settings.System.getInt(context.contentResolver, ChargingStyle.SETTING, ChargingStyle.DEFAULT.id)
        }.getOrDefault(ChargingStyle.DEFAULT.id),
    )

/** The charging animations: the chosen one plays on a phone, all of them are below. */
@Composable
fun ChargingAnimationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var style by remember { mutableStateOf(readChargingStyle(context)) }
    val level = remember {
        val now = context.getSystemService(BatteryManager::class.java)
            ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0
        if (now in 1..99) now else 72
    }
    val configuration = LocalConfiguration.current
    val palette = remember(context, configuration) { ChargingColors.of(context) }

    // Every run starts the clock again, at the beginning or where the calm animation is
    var run by remember { mutableIntStateOf(0) }
    var from by remember { mutableFloatStateOf(0f) }
    fun play(at: Float) {
        from = at
        run++
    }
    val pick = rememberUndoable(
        value = style,
        text = { stringResource(chargingStyleTitle(it)) },
        set = { next ->
            val saved = runCatching {
                Settings.System.putInt(context.contentResolver, ChargingStyle.SETTING, next.id)
            }.getOrDefault(false)
            if (saved) {
                style = next
                play(0f)
            }
        },
    )

    HubPage(
        title = stringResource(R.string.f_charging_animation_title),
        subtitle = stringResource(chargingStyleText(style)),
        onBack = onBack,
        hero = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            ) {
                ChargingPhone(style, level, palette, run, from, Modifier.width(172.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(onClick = { play(0f) }, enabled = style != ChargingStyle.NONE) {
                        Text(stringResource(R.string.chg_replay))
                    }
                    FilledTonalButton(onClick = { play(CALM) }, enabled = style != ChargingStyle.NONE) {
                        Text(stringResource(R.string.chg_calm))
                    }
                }
            }
        },
    ) {
        item(key = "chg_gallery") {
            val art = remember { ChargingArt() }
            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                (ChargingStyle.entries - ChargingStyle.NONE + ChargingStyle.NONE).chunked(COLUMNS).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { choice ->
                            StyleChoice(choice, choice == style, level, palette, art, Modifier.weight(1f)) {
                                if (choice == style) play(0f) else pick(choice)
                            }
                        }
                        repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        item(key = "chg_note") { SectionNote(stringResource(R.string.chg_note)) }
    }
}

@Composable
private fun StyleChoice(
    style: ChargingStyle,
    selected: Boolean,
    level: Int,
    palette: ChargingColors,
    art: ChargingArt,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val frame = remember(style, level, palette) {
        ChargingFrame(style, palette).apply {
            this.level = level
            time = STILL
            speed = 2
            compact = true
        }
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(if (selected) 22.dp else 14.dp))
            .background(if (selected) colors.primary else rememberGrounds().row)
            .selectable(selected = selected, role = Role.RadioButton) {
                haptic(Haptic.CLICK)
                onClick()
            }
            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(SCREEN_ASPECT)
                .clip(RoundedCornerShape(if (selected) 16.dp else 10.dp))
                .background(Shade),
            contentAlignment = Alignment.Center,
        ) {
            if (style == ChargingStyle.NONE) {
                Icon(Icons.Rounded.Block, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(28.dp))
            } else {
                Canvas(Modifier.fillMaxSize()) {
                    frame.cornerRadius = 12.dp.toPx()
                    drawIntoCanvas { art.drawPlug(it.nativeCanvas, size.width, size.height, frame) }
                }
            }
        }
        Text(
            text = stringResource(chargingStyleTitle(style)),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) colors.onPrimary else colors.onSurface,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
        )
    }
}

/** The lock screen with the animation in front of it, and later the calm one behind the clock. */
@Composable
private fun ChargingPhone(
    style: ChargingStyle,
    level: Int,
    palette: ChargingColors,
    run: Int,
    from: Float,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val animate = LocalAnimationsEnabled.current
    val art = remember { ChargingArt() }
    val charging = stringResource(R.string.chg_sample_charging)
    val fast = stringResource(R.string.chg_sample_fast)
    val left = stringResource(R.string.chg_sample_left)
    val frame = remember(style, level, palette, charging, fast, left) {
        ChargingFrame(style, palette).apply {
            this.level = level
            speed = 2
            status = charging
            speedText = fast
            detail = left
            knownAt = 1.15f
        }
    }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(run, animate) {
        if (!animate) {
            // One picture of what was asked for
            time = if (from > 0f) from else STILL
            return@LaunchedEffect
        }
        val began = withFrameMillis { it } - (from * 1000).toLong()
        while (true) {
            withFrameMillis { time = (it - began) / 1000f }
            if (time > CALM) delay(25)
        }
    }
    val wallpaper by produceState<Bitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching { LockStudioStore.loadLockscreenWallpaper(context, 720) }.getOrNull()
        }
    }
    val none = style == ChargingStyle.NONE
    // As in SystemUI: in within 0.28 s, and out in the last half second
    fun remaining(): Float = ((ChargingArt.DURATION - time) / ChargingArt.FADE).coerceIn(0f, 1f)
    fun plug(): Float = if (none) 0f else min((time / 0.28f).coerceIn(0f, 1f), remaining())
    fun calm(): Float = if (none) 0f else ((time - ChargingArt.DURATION + 0.2f) / 0.7f).coerceIn(0f, 1f)

    val name = stringResource(chargingStyleTitle(style))
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .aspectRatio(SCREEN_ASPECT)
            .border(5.dp, Color(0xFF08090C), RoundedCornerShape(30.dp))
            .padding(4.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Color.Black)
            .semantics { contentDescription = name },
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val radius = 14.dp.toPx() * plug()
                renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
            },
        ) {
            val picture = wallpaper
            if (picture != null) {
                Image(
                    bitmap = remember(picture) { picture.asImageBitmap() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // A live wallpaper has no picture
                Box(
                    Modifier.fillMaxSize()
                        .background(Brush.linearGradient(listOf(colors.primary, colors.tertiary))),
                )
            }
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = calm() }) {
                if (calm() <= 0f) return@Canvas
                frame.time = time
                frame.cornerRadius = 24.dp.toPx()
                drawIntoCanvas {
                    art.drawCalm(it.nativeCanvas, size.width, size.height, frame, size.height * 0.885f, 1f)
                }
            }
            Text(
                text = remember { DateFormat.getTimeFormat(context).format(Date()) },
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
            )
            Text(
                text = "$level% · $charging",
                color = Color.White,
                fontSize = 9.sp,
                maxLines = 1,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val there = plug()
            if (there <= 0f) return@Canvas
            drawRect(Shade.copy(alpha = 0.68f * there), Offset.Zero, Size(size.width, size.height))
            frame.time = time
            frame.cornerRadius = 24.dp.toPx()
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                val fading = remaining()
                val count = if (fading < 1f) canvas.saveLayerAlpha(null, (fading * 255).toInt()) else canvas.save()
                art.drawPlug(canvas, size.width, size.height, frame)
                canvas.restoreToCount(count)
            }
        }
    }
}
