/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.Context
import android.os.Environment
import android.util.AtomicFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import java.io.File
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.zeroone.hub.R
import org.zeroone.hub.data.readSysInt
import org.zeroone.hub.data.readSysJson
import org.zeroone.hub.data.readSysString
import org.zeroone.hub.data.writeSysInt
import org.zeroone.hub.data.writeSysString
import org.zeroone.hub.ui.HubChoiceRow
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubNoteRow
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.HubToggleRow

private const val KEY_BATTERY_ALERTS = "zeroone_battery_alert_config"
private const val KEY_WAKELOCK_BLOCK = "zeroone_wakelock_block_enabled"
private const val KEY_WAKELOCK_TAGS = "zeroone_wakelock_block_tags"

/** The charge levels that make a sound: charged to, and down to; 0 is off. */
internal fun batteryAlertLevels(context: Context): Pair<Int, Int> =
    readSysJson(context, KEY_BATTERY_ALERTS).let { it.optInt("highPct", 0) to it.optInt("lowPct", 0) }

/** How many wakelocks are blocked; 0 when blocking is off. */
internal fun blockedWakelocks(context: Context): Int =
    if (readSysInt(context, KEY_WAKELOCK_BLOCK, 0) == 1) readWakelockTags(context).size else 0

private fun readWakelockTags(context: Context): Set<String> =
    readSysString(context, KEY_WAKELOCK_TAGS).split("|").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

/** A sound or a vibration when the battery reaches a level. */
@Composable
fun BatteryAlertsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val alert = remember { readSysJson(context, KEY_BATTERY_ALERTS) }
    var highPct by remember { mutableIntStateOf(alert.optInt("highPct", 0)) }
    var lowPct by remember { mutableIntStateOf(alert.optInt("lowPct", 0)) }
    var vibrateOnly by remember { mutableStateOf(alert.optBoolean("vibrateOnly", false)) }
    fun save() = writeSysString(
        context,
        KEY_BATTERY_ALERTS,
        alert.put("highPct", highPct).put("lowPct", lowPct).put("vibrateOnly", vibrateOnly).toString(),
    )
    val off = 0 to stringResource(R.string.state_off)

    HubPage(title = stringResource(R.string.care2_alerts), onBack = onBack) {
        item(key = "battery_alerts") {
            HubGroup(title = null) {
                HubChoiceRow(
                    title = stringResource(R.string.care2_high),
                    options = listOf(off) +
                        listOf(80, 85, 90, 95, 100).map { it to stringResource(R.string.rules_percent, it) },
                    selected = highPct,
                ) { highPct = it; save() }
                HubChoiceRow(
                    title = stringResource(R.string.care2_low),
                    options = listOf(off) +
                        listOf(15, 20, 25, 30).map { it to stringResource(R.string.rules_percent, it) },
                    selected = lowPct,
                ) { lowPct = it; save() }
                HubToggleRow(
                    stringResource(R.string.care2_vib), vibrateOnly, enabled = highPct != 0 || lowPct != 0,
                ) { vibrateOnly = it; save() }
            }
        }
    }
}

private data class WakelockItem(val tag: String, val pkg: String, val count: Int, val blocked: Int)

/** What kept the phone awake with the screen off, and which of it must not any more. */
@Composable
fun WakelocksScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(readSysInt(context, KEY_WAKELOCK_BLOCK, 0) == 1) }
    var blocked by remember { mutableStateOf(readWakelockTags(context)) }
    var wakelocks by remember { mutableStateOf<List<WakelockItem>>(emptyList()) }
    LaunchedEffect(Unit) { wakelocks = withContext(Dispatchers.IO) { loadWakelocks() } }

    HubPage(title = stringResource(R.string.menu_wakelocks), onBack = onBack) {
        item(key = "wakelocks_use") {
            HubGroup(title = null) {
                HubToggleRow(
                    stringResource(R.string.sec2_wl), enabled, summary = stringResource(R.string.sec2_wl_sub),
                ) {
                    enabled = it
                    writeSysInt(context, KEY_WAKELOCK_BLOCK, if (it) 1 else 0)
                }
            }
        }
        if (enabled) {
            item(key = "wakelocks_list") {
                HubGroup(stringResource(R.string.sec2_wl_title)) {
                    if (wakelocks.isEmpty()) HubNoteRow(stringResource(R.string.sec2_wl_empty))
                    wakelocks.take(15).forEach { wl ->
                        HubToggleRow(
                            title = wl.tag,
                            summary = stringResource(R.string.sec2_wl_line, wl.pkg, wl.count, wl.blocked),
                            checked = wl.tag in blocked,
                        ) { on ->
                            blocked = if (on) blocked + wl.tag else blocked - wl.tag
                            writeSysString(context, KEY_WAKELOCK_TAGS, blocked.joinToString("|"))
                        }
                    }
                }
            }
        }
    }
}

private fun loadWakelocks(): List<WakelockItem> {
    val f = File(Environment.getDataSystemDirectory(), "zeroone_wakelocks.json")
    if (!f.exists()) return emptyList()
    return runCatching {
        val root = JSONObject(String(AtomicFile(f).readFully(), StandardCharsets.UTF_8))
        val arr = root.optJSONArray("tags") ?: return emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val tag = o.optString("tag", "")
                if (tag.isNotEmpty()) {
                    add(WakelockItem(tag, o.optString("pkg", ""), o.optInt("count", 0), o.optInt("blocked", 0)))
                }
            }
        }
    }.getOrDefault(emptyList())
}
