/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.ContentResolver
import android.content.Context
import android.os.SystemProperties
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import org.zeroone.hub.R
import org.zeroone.hub.data.changeSysJson
import org.zeroone.hub.data.readSysJson
import org.zeroone.hub.data.writeSysString
import org.zeroone.hub.ui.Haptic
import org.zeroone.hub.ui.HubChoiceRow
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubNoteRow
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.HubSliderRow
import org.zeroone.hub.ui.HubToggleRow
import org.zeroone.hub.ui.rememberHaptic

private const val KEY_CALL_VIBRATION = "zeroone_call_vibrate_config"
private const val KEY_CALL_AUTOMATION = "zeroone_call_automation_config"
private const val KEY_HEADSET = "zeroone_headset_auto_config"

private const val PROP_STEPS_MEDIA = "persist.sys.zeroone.vol_steps_media"
private const val STEPS_MEDIA = 25

/** How many steps the media volume has. */
internal fun mediaVolumeSteps(): Int = SystemProperties.getInt(PROP_STEPS_MEDIA, STEPS_MEDIA)

@Composable
private fun VolumeStepsRow(title: Int, prop: String, default: Int, range: IntRange, by: Int = 1) {
    var steps by remember {
        mutableIntStateOf(SystemProperties.getInt(prop, default).coerceIn(range.first, range.last))
    }
    HubSliderRow(
        title = stringResource(title),
        valueText = stringResource(R.string.snd2_steps_value, steps),
        value = steps.toFloat(),
        range = range.first.toFloat()..range.last.toFloat(),
        onFinished = { runCatching { SystemProperties.set(prop, steps.toString()) } },
    ) { steps = ((it / by).roundToInt() * by).coerceIn(range.first, range.last) }
}

/** How finely the volume keys work. */
@Composable
fun VolumeStepsScreen(onBack: () -> Unit) {
    HubPage(title = stringResource(R.string.snd2_steps), onBack = onBack) {
        item(key = "volume_steps") {
            HubGroup(title = null, note = stringResource(R.string.snd2_steps_note)) {
                VolumeStepsRow(R.string.snd2_steps_media, PROP_STEPS_MEDIA, STEPS_MEDIA, 15..60, by = 5)
                VolumeStepsRow(R.string.snd2_steps_call, "persist.sys.zeroone.vol_steps_call", 7, 5..25)
                VolumeStepsRow(R.string.snd2_steps_ring, "persist.sys.zeroone.vol_steps_ring", 15, 7..30)
                VolumeStepsRow(R.string.snd2_steps_alarm, "persist.sys.zeroone.vol_steps_alarm", 15, 7..30)
            }
        }
    }
}

/** Whether anything happens by itself when headphones connect. */
internal fun headphonesDoSomething(context: Context): Boolean =
    readSysJson(context, KEY_HEADSET).let { it.optInt("safeVolumePct", 0) != 0 || it.optString("autoLaunchPkg", "") != "" }

@Composable
fun HeadphonesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val headset = remember { readSysJson(context, KEY_HEADSET) }
    var safePct by remember { mutableIntStateOf(headset.optInt("safeVolumePct", 0)) }
    var openPkg by remember { mutableStateOf(headset.optString("autoLaunchPkg", "")) }
    fun save() = writeSysString(
        context,
        KEY_HEADSET,
        headset.put("safeVolumePct", safePct).put("autoLaunchPkg", openPkg).toString(),
    )
    // Only music apps that are here; the chosen one stays listed so it can be turned off
    val off = stringResource(R.string.snd2_off)
    val players = remember(off) {
        listOf("" to off) + listOf(
            "com.spotify.music" to "Spotify",
            "com.google.android.apps.youtube.music" to "YouTube Music",
            "com.apple.android.music" to "Apple Music",
        ).filter { (pkg, _) ->
            pkg == openPkg || context.packageManager.getLaunchIntentForPackage(pkg) != null
        }
    }

    HubPage(title = stringResource(R.string.snd2_headset), onBack = onBack) {
        item(key = "headphones") {
            HubGroup(title = null) {
                HubChoiceRow(
                    title = stringResource(R.string.snd2_safe),
                    options = listOf(0 to off) +
                        listOf(40, 50, 60, 70, 80).map { it to stringResource(R.string.rules_percent, it) },
                    selected = safePct,
                ) {
                    safePct = it
                    save()
                }
                if (players.size > 1) {
                    HubChoiceRow(stringResource(R.string.snd2_open), players, openPkg, chips = true) {
                        openPkg = it
                        save()
                    }
                }
            }
        }
    }
}

private fun readMono(cr: ContentResolver): Boolean =
    runCatching { Settings.System.getInt(cr, Settings.System.MASTER_MONO, 0) == 1 }.getOrDefault(false)

private fun readBalance(cr: ContentResolver): Float =
    runCatching { Settings.System.getFloat(cr, Settings.System.MASTER_BALANCE, 0f) }.getOrDefault(0f).coerceIn(-1f, 1f)

@Composable
private fun balanceName(balance: Float): String {
    val pct = (abs(balance) * 100f).roundToInt()
    return when {
        pct == 0 -> stringResource(R.string.snd2_balance_center)
        balance < 0f -> stringResource(R.string.snd2_balance_left, pct)
        else -> stringResource(R.string.snd2_balance_right, pct)
    }
}

/** Mono, or where the sound is when it is not in the middle; null when it is as usual. */
@Composable
internal fun monoOrBalance(cr: ContentResolver): String? {
    val balance = readBalance(cr)
    return when {
        readMono(cr) -> stringResource(R.string.snd2_mono)
        balance != 0f -> balanceName(balance)
        else -> null
    }
}

@Composable
fun MonoBalanceScreen(onBack: () -> Unit) {
    val cr = LocalContext.current.contentResolver
    var mono by remember { mutableStateOf(readMono(cr)) }
    var balance by remember { mutableFloatStateOf(readBalance(cr)) }

    HubPage(title = stringResource(R.string.menu_mono), onBack = onBack) {
        item(key = "mono_balance") {
            HubGroup(title = null) {
                HubToggleRow(
                    stringResource(R.string.snd2_mono), mono, summary = stringResource(R.string.snd2_mono_sub),
                ) {
                    mono = it
                    runCatching { Settings.System.putInt(cr, Settings.System.MASTER_MONO, if (it) 1 else 0) }
                }
                HubSliderRow(
                    title = stringResource(R.string.snd2_balance),
                    valueText = balanceName(balance),
                    value = balance,
                    range = -1f..1f,
                ) { v ->
                    balance = if (abs(v) < 0.08f) 0f else v.coerceIn(-1f, 1f)
                    runCatching { Settings.System.putFloat(cr, Settings.System.MASTER_BALANCE, balance) }
                }
            }
        }
    }
}

/** Vibration, silencing and answering of calls. */
@Composable
fun CallsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val call = remember { readSysJson(context, KEY_CALL_VIBRATION) }
    var connect by remember { mutableStateOf(call.optBoolean("connect", false)) }
    var end by remember { mutableStateOf(call.optBoolean("disconnect", false)) }
    var flip by remember { mutableStateOf(call.optBoolean("flipSilence", false)) }
    fun save() = writeSysString(
        context,
        KEY_CALL_VIBRATION,
        call.put("connect", connect).put("disconnect", end).put("flipSilence", flip).toString(),
    )
    var answerSec by remember { mutableIntStateOf(readSysJson(context, KEY_CALL_AUTOMATION).optInt("autoAnswerSec", 0)) }

    HubPage(title = stringResource(R.string.snd2_calls), onBack = onBack) {
        item(key = "calls") {
            HubGroup(title = null) {
                HubToggleRow(stringResource(R.string.snd2_vib_connect), connect) { connect = it; save() }
                HubToggleRow(stringResource(R.string.snd2_vib_end), end) { end = it; save() }
                HubToggleRow(stringResource(R.string.snd2_flip), flip) { flip = it; save() }
                HubChoiceRow(
                    title = stringResource(R.string.snd2_answer),
                    options = listOf(0 to stringResource(R.string.snd2_off)) +
                        listOf(3, 5, 8).map { it to stringResource(R.string.snd2_seconds, it) },
                    selected = answerSec,
                ) { seconds ->
                    answerSec = seconds
                    changeSysJson(context, KEY_CALL_AUTOMATION) { put("autoAnswerSec", seconds) }
                }
            }
        }
    }
}

internal fun blockedPrefixes(context: Context): List<String> =
    readSysJson(context, KEY_CALL_AUTOMATION).optString("spamPrefixes", "")
        .split(",").map { it.trim() }.filter { it.length >= 3 }

/** Calls from numbers that start like one of these are rejected. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockedNumbersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptic = rememberHaptic()
    var prefixes by remember { mutableStateOf(blockedPrefixes(context)) }
    var draft by remember { mutableStateOf("") }
    fun save() = changeSysJson(context, KEY_CALL_AUTOMATION) { put("spamPrefixes", prefixes.joinToString(",")) }
    fun addPrefix() {
        val clean = draft.trim()
        if (clean.length < 3 || clean in prefixes) return
        haptic(Haptic.CLICK)
        prefixes = prefixes + clean
        draft = ""
        save()
    }

    HubPage(title = stringResource(R.string.snd2_block), onBack = onBack) {
        item(key = "blocked_numbers") {
            HubGroup(title = null) {
                HubNoteRow(stringResource(R.string.snd2_block_sub))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.filter { ch -> ch.isDigit() || ch == '+' }.take(12) },
                    placeholder = { Text(stringResource(R.string.snd2_block_hint)) },
                    trailingIcon = {
                        IconButton(onClick = { addPrefix() }, enabled = draft.length >= 3) {
                            Icon(Icons.Rounded.Add, stringResource(R.string.snd2_block_add))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addPrefix() }),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
                if (prefixes.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        prefixes.forEach { p ->
                            InputChip(
                                selected = false,
                                onClick = {
                                    haptic(Haptic.CLICK)
                                    prefixes = prefixes - p
                                    save()
                                },
                                label = { Text(p) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        stringResource(R.string.snd2_block_remove, p),
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
