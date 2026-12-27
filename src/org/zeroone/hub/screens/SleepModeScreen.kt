/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import org.zeroone.hub.R
import org.zeroone.hub.data.readSysInt
import org.zeroone.hub.data.readSysString
import org.zeroone.hub.data.writeSysInt
import org.zeroone.hub.data.writeSysString
import org.zeroone.hub.ui.Haptic
import org.zeroone.hub.ui.HubChip
import org.zeroone.hub.ui.HubGlassChip
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.HubSerenePalette
import org.zeroone.hub.ui.HubSereneSectionCard
import org.zeroone.hub.ui.HubSilkHeroCard
import org.zeroone.hub.ui.HubToggleRow
import org.zeroone.hub.ui.rememberHaptic
import org.zeroone.hub.ui.rememberHubSerenePalette
import org.zeroone.support.expressive.ExpressiveSwitch
import org.zeroone.support.expressive.FieldText
import org.zeroone.support.expressive.FieldTitle

private const val KEY_SLEEP_ENABLED = "zeroone_sleep_mode_enabled"
private const val KEY_SLEEP_ACTIVE = "zeroone_sleep_mode_active"
private const val KEY_SLEEP_SCHEDULE = "zeroone_sleep_mode_schedule"
private const val KEY_SLEEP_CONFIG = "zeroone_sleep_mode_config"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepModeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptic = rememberHaptic()
    val serene = rememberHubSerenePalette()
    val colors = MaterialTheme.colorScheme

    var enabled by remember { mutableStateOf(readSysInt(context, KEY_SLEEP_ENABLED, 0) == 1) }
    val activeNow = remember(enabled) { readSysInt(context, KEY_SLEEP_ACTIVE, 0) == 1 }
    var schedule by remember { mutableStateOf(readSysString(context, KEY_SLEEP_SCHEDULE, "")) }

    val initialCfg = remember {
        runCatching { JSONObject(readSysString(context, KEY_SLEEP_CONFIG, "{}")) }
            .getOrElse { JSONObject() }
    }
    var wifi by remember { mutableStateOf(initialCfg.optBoolean("wifi", true)) }
    var data by remember { mutableStateOf(initialCfg.optBoolean("data", true)) }
    var bt by remember { mutableStateOf(initialCfg.optBoolean("bt", true)) }
    var aod by remember { mutableStateOf(initialCfg.optBoolean("aod", true)) }
    var sync by remember { mutableStateOf(initialCfg.optBoolean("sync", true)) }
    var saver by remember { mutableStateOf(initialCfg.optBoolean("saver", true)) }
    var pauseCharging by remember { mutableStateOf(initialCfg.optBoolean("pauseCharging", false)) }
    var delayMin by remember { mutableIntStateOf(initialCfg.optInt("delayMin", 5)) }

    fun persistConfig() {
        val j = JSONObject().apply {
            put("wifi", wifi)
            put("data", data)
            put("bt", bt)
            put("aod", aod)
            put("sync", sync)
            put("saver", saver)
            put("pauseCharging", pauseCharging)
            put("delayMin", delayMin)
        }
        writeSysString(context, KEY_SLEEP_CONFIG, j.toString())
    }

    HubPage(
        title = stringResource(R.string.sleep_title),
        onBack = onBack,
        hero = {
            HubSilkHeroCard(serene = serene) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HubGlassChip(serene = serene) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = if (activeNow || enabled) serene.okDot else colors.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = when {
                                activeNow -> stringResource(R.string.sleep_tile_active)
                                enabled -> stringResource(R.string.sleep_tile_armed)
                                schedule.contains("-") -> schedule
                                else -> stringResource(R.string.state_off)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = serene.heroOnContent,
                        )
                    }
                    ExpressiveSwitch(
                        checked = enabled,
                        onCheckedChange = { on ->
                            haptic(if (on) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                            enabled = on
                            writeSysInt(context, KEY_SLEEP_ENABLED, if (on) 1 else 0)
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
                FieldTitle(stringResource(R.string.sleep_hero_title))
                Spacer(Modifier.height(8.dp))
                FieldText(stringResource(R.string.sleep_hero_body))
            }
        },
    ) {
        // Schedule Presets
        item(key = "sleep_schedule") {
            HubSereneSectionCard(
                title = stringResource(R.string.sleep_sec_schedule),
                icon = Icons.Rounded.Schedule,
                serene = serene,
            ) {
                val presets = listOf(
                    "" to stringResource(R.string.sleep_sched_manual),
                    "22:30-06:00" to "22:30 – 06:00",
                    "23:30-06:30" to "23:30 – 06:30",
                    "00:00-07:00" to "00:00 – 07:00",
                    "01:00-07:30" to "01:00 – 07:30",
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.forEach { (value, label) ->
                        val selected = schedule == value
                        HubChip(
                            label = label,
                            selected = selected,
                            onClick = {
                                schedule = value
                                writeSysString(context, KEY_SLEEP_SCHEDULE, value)
                            },
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.sleep_delay_label, delayMin),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 3, 5, 10, 15).forEach { m ->
                        val sel = delayMin == m
                        HubChip(
                            label = if (m == 0) stringResource(R.string.sleep_delay_instant) else "${m}m",
                            selected = sel,
                            onClick = {
                                delayMin = m
                                persistConfig()
                            },
                        )
                    }
                }
            }
        }

        // Actions enforced during sleep
        item(key = "sleep_actions") {
            HubSereneSectionCard(
                title = stringResource(R.string.sleep_sec_actions),
                icon = Icons.Rounded.Tune,
                serene = serene,
                rows = true,
            ) {
                SleepToggleRow(Icons.Rounded.Wifi, stringResource(R.string.sleep_opt_wifi), wifi, serene) {
                    wifi = it; persistConfig()
                }
                SleepToggleRow(Icons.Rounded.SignalCellularAlt, stringResource(R.string.sleep_opt_data), data, serene) {
                    data = it; persistConfig()
                }
                SleepToggleRow(Icons.Rounded.Bluetooth, stringResource(R.string.sleep_opt_bt), bt, serene) {
                    bt = it; persistConfig()
                }
                SleepToggleRow(Icons.Rounded.BrightnessLow, stringResource(R.string.sleep_opt_aod), aod, serene) {
                    aod = it; persistConfig()
                }
                SleepToggleRow(Icons.Rounded.Sync, stringResource(R.string.sleep_opt_sync), sync, serene) {
                    sync = it; persistConfig()
                }
                SleepToggleRow(Icons.Rounded.BatterySaver, stringResource(R.string.sleep_opt_saver), saver, serene) {
                    saver = it; persistConfig()
                }
                SleepToggleRow(Icons.Rounded.Power, stringResource(R.string.sleep_opt_pause_charging), pauseCharging, serene) {
                    pauseCharging = it; persistConfig()
                }
            }
        }
    }
}

@Composable
internal fun SleepToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    @Suppress("UNUSED_PARAMETER") serene: HubSerenePalette,
    subtitle: String? = null,
    onChange: (Boolean) -> Unit,
) = HubToggleRow(title, checked, icon = icon, summary = subtitle, onChange = onChange)
