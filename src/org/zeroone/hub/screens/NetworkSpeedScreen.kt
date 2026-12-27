/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import org.zeroone.hub.R
import org.zeroone.hub.ui.HubChoiceRow
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.HubSliderRow
import org.zeroone.hub.ui.NavRow
import org.zeroone.hub.ui.SettingSwitch
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalAnimationsEnabled
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic
import org.zeroone.support.expressive.rememberUndoable
import org.zeroone.support.speed.SpeedArrow
import org.zeroone.support.speed.SpeedArt
import org.zeroone.support.speed.SpeedColors
import org.zeroone.support.speed.SpeedCount
import org.zeroone.support.speed.SpeedLook
import org.zeroone.support.speed.SpeedSample
import org.zeroone.support.speed.SpeedSide
import org.zeroone.support.speed.SpeedStyle
import org.zeroone.support.speed.SpeedTraffic

private const val DEFAULT_THRESHOLD_KB = 1
private const val MAX_THRESHOLD_KB = 200
private const val COLUMNS = 4
private const val MOVE_MS = 450f

@StringRes
private fun title(style: SpeedStyle): Int =
    when (style) {
        SpeedStyle.STACK -> R.string.net_speed_style_stack
        SpeedStyle.LINE -> R.string.net_speed_style_line
        SpeedStyle.TWO_WAY -> R.string.net_speed_style_two_way
        SpeedStyle.CAPSULE -> R.string.net_speed_style_capsule
        SpeedStyle.BARS -> R.string.net_speed_style_bars
        SpeedStyle.WAVE -> R.string.net_speed_style_wave
        SpeedStyle.DOTS -> R.string.net_speed_style_dots
        SpeedStyle.ARROWS -> R.string.net_speed_style_arrows
    }

/** The network speed in the status bar: how it looks, what it counts and when it hides. */
@Composable
fun NetworkSpeedScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val cr = context.contentResolver
    val showKey = Settings.Secure.STATUS_BAR_SHOW_NETWORK_SPEED
    val thresholdKey = Settings.Secure.STATUS_BAR_NETWORK_SPEED_THRESHOLD
    fun read(key: String, default: Int) =
        runCatching { Settings.Secure.getInt(cr, key, default) }.getOrDefault(default)
    fun readLook() = SpeedLook.read(::read)

    var enabled by remember { mutableStateOf(read(showKey, 1) != 0) }
    var threshold by remember { mutableIntStateOf(read(thresholdKey, DEFAULT_THRESHOLD_KB).coerceAtLeast(0)) }
    var look by remember { mutableStateOf(readLook()) }
    DisposableEffect(cr) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = read(showKey, 1) != 0
                threshold = read(thresholdKey, DEFAULT_THRESHOLD_KB).coerceAtLeast(0)
                look = readLook()
            }
        }
        (listOf(showKey, thresholdKey) + SpeedLook.KEYS).forEach {
            cr.registerContentObserver(Settings.Secure.getUriFor(it), false, observer)
        }
        onDispose { cr.unregisterContentObserver(observer) }
    }

    /** Stores one value and shows it at once; the observer brings back what was really stored. */
    fun save(key: String, value: Int) {
        runCatching { Settings.Secure.putInt(cr, key, value) }
        look = readLook()
    }

    val animate = LocalAnimationsEnabled.current
    var second by remember { mutableIntStateOf(6) }
    var progress by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(look.interval, look.style, animate) {
        while (true) {
            if (animate && look.style.moves) {
                val began = withFrameMillis { it }
                do {
                    withFrameMillis { progress = ((it - began) / MOVE_MS).coerceIn(0f, 1f) }
                } while (progress < 1f)
            }
            delay(look.interval * 1000L)
            second += look.interval
        }
    }
    val traffic = remember(second, look.interval) { sampleTraffic(second, look.interval) }
    val art = remember { SpeedArt() }
    val shown = enabled && (threshold == 0 || look.shown(traffic.now) > threshold * 1024L)

    val pickStyle = rememberUndoable(
        value = look.style,
        text = { stringResource(title(it)) },
        set = { save(SpeedLook.STYLE, it.id) },
    )
    val statusBarIntent = remember {
        Intent("com.android.systemui.action.STATUS_BAR_TUNER").setPackage("com.android.systemui")
    }
    val hasTuner = remember(context) { context.packageManager.resolveActivity(statusBarIntent, 0) != null }

    HubPage(
        title = stringResource(R.string.net_speed_title),
        subtitle = stringResource(R.string.net_speed_subtitle),
        onBack = onBack,
        hero = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatusBar(true, shown, art, look, traffic) { progress }
                StatusBar(false, shown, art, look, traffic) { progress }
            }
        },
    ) {
        item(key = "net_speed_on") {
            HubGroup(title = null) {
                SettingSwitch(
                    title = stringResource(R.string.net_speed_enable_title),
                    subtitle = stringResource(R.string.net_speed_enable_summary),
                    checked = enabled,
                    icon = Icons.Rounded.NetworkCheck,
                    onCheckedChange = { on ->
                        if (runCatching { Settings.Secure.putInt(cr, showKey, if (on) 1 else 0) }.getOrDefault(false)) {
                            enabled = on
                        }
                    },
                )
            }
        }
        item(key = "net_speed_style") {
            Column(
                modifier = Modifier.selectableGroup().alpha(if (enabled) 1f else 0.45f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SpeedStyle.entries.chunked(COLUMNS).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { style ->
                            StyleCard(
                                look = look.copy(style = style, size = 100),
                                selected = style == look.style,
                                enabled = enabled,
                                art = art,
                                traffic = traffic,
                                modifier = Modifier.weight(1f),
                                onClick = { pickStyle(style) },
                            )
                        }
                    }
                }
            }
        }
        item(key = "net_speed_what") {
            HubGroup(title = null) {
                val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
                val left = stringResource(R.string.net_speed_side_left)
                val right = stringResource(R.string.net_speed_side_right)
                val sides = listOf(
                    SpeedSide.START to if (mirrored) right else left,
                    SpeedSide.END to if (mirrored) left else right,
                )
                HubChoiceRow(
                    title = stringResource(R.string.net_speed_side),
                    summary = stringResource(R.string.net_speed_side_summary),
                    options = if (mirrored) sides.reversed() else sides,
                    selected = look.side,
                    enabled = enabled,
                ) { save(SpeedLook.SIDE, it.ordinal) }
                HubChoiceRow(
                    title = stringResource(R.string.net_speed_count),
                    options = listOf(
                        SpeedCount.TOTAL to stringResource(R.string.net_speed_count_total),
                        SpeedCount.DOWNLOAD to stringResource(R.string.net_speed_count_download),
                        SpeedCount.UPLOAD to stringResource(R.string.net_speed_count_upload),
                    ),
                    selected = look.count,
                    enabled = enabled && look.style.countsOne,
                ) { save(SpeedLook.COUNT, it.ordinal) }
                HubChoiceRow(
                    title = stringResource(R.string.net_speed_arrow),
                    options = listOf(
                        SpeedArrow.ARROW to stringResource(R.string.net_speed_arrow_arrow),
                        SpeedArrow.CHEVRON to stringResource(R.string.net_speed_arrow_chevron),
                        SpeedArrow.DROP to stringResource(R.string.net_speed_arrow_drop),
                    ),
                    selected = look.arrow,
                    enabled = enabled && look.style.hasArrows,
                ) { save(SpeedLook.ARROW, it.ordinal) }
                HubChoiceRow(
                    title = stringResource(R.string.net_speed_color),
                    options = listOf(
                        false to stringResource(R.string.net_speed_color_icons),
                        true to stringResource(R.string.net_speed_color_theme),
                    ),
                    selected = look.themed,
                    enabled = enabled,
                ) { save(SpeedLook.THEMED, if (it) 1 else 0) }
                HubChoiceRow(
                    title = stringResource(R.string.net_speed_unit),
                    options = listOf(
                        false to stringResource(R.string.net_speed_unit_bytes),
                        true to stringResource(R.string.net_speed_unit_bits),
                    ),
                    selected = look.bits,
                    enabled = enabled && look.style.hasNumbers,
                ) { save(SpeedLook.BITS, if (it) 1 else 0) }
                HubChoiceRow(
                    title = stringResource(R.string.net_speed_weight),
                    options = listOf(
                        false to stringResource(R.string.net_speed_weight_medium),
                        true to stringResource(R.string.net_speed_weight_bold),
                    ),
                    selected = look.bold,
                    enabled = enabled && look.style.hasNumbers,
                ) { save(SpeedLook.BOLD, if (it) 1 else 0) }
                HubChoiceRow(
                    title = stringResource(R.string.net_speed_width),
                    summary = stringResource(R.string.net_speed_width_summary),
                    options = listOf(
                        true to stringResource(R.string.net_speed_width_fixed),
                        false to stringResource(R.string.net_speed_width_tight),
                    ),
                    selected = look.steady,
                    enabled = enabled && look.style.hasNumbers,
                ) { save(SpeedLook.STEADY, if (it) 1 else 0) }
                // Stored when the finger lifts; the pictures follow it before
                var size by remember(look.size) { mutableIntStateOf(look.size) }
                HubSliderRow(
                    title = stringResource(R.string.net_speed_size),
                    valueText = "$size%",
                    value = size.toFloat(),
                    range = SpeedLook.MIN_SIZE.toFloat()..SpeedLook.MAX_SIZE.toFloat(),
                    steps = (SpeedLook.MAX_SIZE - SpeedLook.MIN_SIZE) / 5 - 1,
                    enabled = enabled,
                    onFinished = { save(SpeedLook.SIZE, size) },
                ) { size = it.roundToInt() }
            }
        }
        item(key = "net_speed_when") {
            HubGroup(title = null) {
                HubChoiceRow(
                    title = stringResource(R.string.net_speed_interval),
                    options = (1..SpeedLook.MAX_INTERVAL).map { it to stringResource(R.string.net_speed_seconds, it) },
                    selected = look.interval,
                    enabled = enabled,
                ) { save(SpeedLook.INTERVAL, it) }
                fun saveThreshold(kb: Int) {
                    if (runCatching { Settings.Secure.putInt(cr, thresholdKey, kb) }.getOrDefault(false)) threshold = kb
                }
                HubChoiceRow(
                    title = stringResource(R.string.net_speed_hide),
                    options = listOf(0, 1, 10, 100).map {
                        it to if (it == 0) stringResource(R.string.net_speed_never) else stringResource(R.string.net_speed_badge_kb, it)
                    },
                    selected = threshold,
                    enabled = enabled,
                ) { saveThreshold(it) }
                var custom by remember(threshold) { mutableIntStateOf(threshold.coerceAtMost(MAX_THRESHOLD_KB)) }
                HubSliderRow(
                    title = stringResource(R.string.net_speed_custom_slider_title),
                    summary = stringResource(R.string.net_speed_custom_slider_summary),
                    valueText = if (custom == 0) stringResource(R.string.net_speed_never) else stringResource(R.string.net_speed_badge_kb, custom),
                    value = custom.toFloat(),
                    range = 0f..MAX_THRESHOLD_KB.toFloat(),
                    enabled = enabled,
                    onFinished = { saveThreshold(custom) },
                ) { custom = it.roundToInt() }
            }
        }
        if (hasTuner) {
            item(key = "net_speed_tuner") {
                HubGroup(title = null) {
                    NavRow(
                        icon = Icons.Rounded.SignalCellularAlt,
                        title = stringResource(R.string.net_speed_open_tuner_title),
                        summary = stringResource(R.string.net_speed_open_tuner_summary),
                        onClick = { runCatching { context.startActivity(statusBarIntent) } },
                    )
                }
            }
        }
    }
}

/** A status bar close up, over a dark or a light app, with made-up traffic. */
@Composable
private fun StatusBar(
    dark: Boolean,
    shown: Boolean,
    art: SpeedArt,
    look: SpeedLook,
    traffic: SpeedTraffic,
    progress: () -> Float,
) {
    val context = LocalContext.current
    val ink = if (dark) Color.White else Color(0xFF1B1B1F)
    val time = remember { DateFormat.getTimeFormat(context).format(Date()) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(if (dark) 24.dp else 12.dp, if (dark) 24.dp else 12.dp, if (dark) 12.dp else 24.dp, if (dark) 12.dp else 24.dp))
            .background(if (dark) Color(0xFF111318) else Color(0xFFFBF9F6))
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(time, color = ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (shown && look.side == SpeedSide.START) SpeedPicture(art, look, traffic, ink, 1.6f, progress)
        Spacer(Modifier.weight(1f))
        if (shown && look.side == SpeedSide.END) SpeedPicture(art, look, traffic, ink, 1.6f, progress)
        Icon(Icons.Rounded.SignalCellularAlt, null, tint = ink, modifier = Modifier.size(24.dp))
        Icon(Icons.Rounded.Wifi, null, tint = ink, modifier = Modifier.size(24.dp))
        Icon(Icons.Rounded.BatteryFull, null, tint = ink, modifier = Modifier.size(24.dp))
    }
}

/** The indicator as SystemUI draws it, [scale] times as large as in the status bar. */
@Composable
private fun SpeedPicture(
    art: SpeedArt,
    look: SpeedLook,
    traffic: SpeedTraffic,
    ink: Color,
    scale: Float,
    progress: () -> Float,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val unit = density.density * scale
    val colors = remember(ink, look.themed, configuration) { SpeedColors.of(context, ink.toArgb(), look.themed) }
    val width = art.width(unit, look, traffic)
    Canvas(Modifier.size(with(density) { width.toDp() }, (22 * scale * look.size / 100f).dp)) {
        drawIntoCanvas {
            art.draw(it.nativeCanvas, size.width, size.height / 2, unit, look, traffic, colors, progress())
        }
    }
}

@Composable
private fun StyleCard(
    look: SpeedLook,
    selected: Boolean,
    enabled: Boolean,
    art: SpeedArt,
    traffic: SpeedTraffic,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val ink = if (selected) colors.onPrimary else colors.onSurface
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(if (selected) 22.dp else 14.dp))
            .background(if (selected) colors.primary else rememberGrounds().row)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton) {
                haptic(Haptic.CLICK)
                onClick()
            }
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.height(34.dp), contentAlignment = Alignment.Center) {
            SpeedPicture(art, look, traffic, ink, 1.15f) { 1f }
        }
        Text(
            text = stringResource(title(look.style)),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

private class Act(val seconds: Int, val down: Float, val up: Float)

private const val KB = 1024f
private const val MB = 1024f * 1024f

/** A page loads, a video plays, a photo goes up, a large file comes down, and then it is quiet. */
private val PLOT = listOf(
    Act(3, 90 * KB, 14 * KB),
    Act(4, 2.6f * MB, 40 * KB),
    Act(3, 60 * KB, 3.4f * MB),
    Act(5, 38 * MB, 380 * KB),
    Act(2, 340 * KB, 22 * KB),
    Act(2, 300f, 200f),
)
private val PLOT_SECONDS = PLOT.sumOf { it.seconds }

private fun sampleAt(second: Int): SpeedSample {
    var left = second.mod(PLOT_SECONDS)
    val act = PLOT.first { act -> (left < act.seconds).also { if (!it) left -= act.seconds } }
    fun changing(salt: Int): Float {
        val v = sin(second * 91.7 + salt * 37.3) * 15731.7
        return (0.6 + 0.8 * (v - floor(v))).toFloat()
    }
    return SpeedSample((act.down * changing(1)).toLong(), (act.up * changing(2)).toLong())
}

private fun sampleTraffic(second: Int, interval: Int): SpeedTraffic =
    SpeedTraffic(
        (SpeedTraffic.HISTORY - 1 downTo 0).map { back ->
            val part = (0 until interval).map { sampleAt(second - back * interval - it) }
            SpeedSample(part.sumOf { it.down } / interval, part.sumOf { it.up } / interval)
        },
    )
