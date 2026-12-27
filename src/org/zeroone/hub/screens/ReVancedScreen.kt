/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.zeroone.hub.R
import org.zeroone.hub.data.HubSettings
import org.zeroone.hub.ui.HubGlassChip
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.InfoBannerCard
import org.zeroone.hub.ui.SettingSwitch
import org.zeroone.hub.ui.SettingsCard
import org.zeroone.hub.ui.rememberHubSerenePalette
import org.zeroone.support.expressive.FieldStatement
import org.zeroone.support.expressive.ZeroOneRow

@Composable
fun ReVancedScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(HubSettings.revancedEnabled()) }
    var blockUpdates by remember { mutableStateOf(HubSettings.revancedBlockUpdates()) }
    val initialEnabled = remember { HubSettings.revancedEnabled() }
    val hasYouTube = remember { HubSettings.revancedYouTubeInstalled() }
    val hasMusic = remember { HubSettings.revancedMusicInstalled() }
    val rebootNeeded = enabled != initialEnabled

    HubPage(
        title = stringResource(R.string.revanced_title),
        onBack = onBack,
        hero = {
            FieldStatement(
                title = stringResource(R.string.revanced_hero_title),
                text = stringResource(if (enabled) R.string.revanced_hero_active else R.string.revanced_hero_disabled),
            )
            if (rebootNeeded) {
                Spacer(Modifier.height(14.dp))
                HubGlassChip(rememberHubSerenePalette()) {
                    Text(stringResource(R.string.revanced_reboot_badge), style = MaterialTheme.typography.labelLarge)
                }
            }
        },
    ) {
        item(key = "revanced_toggle") {
            SettingsCard(title = stringResource(R.string.revanced_section_control)) {
                SettingSwitch(
                    title = stringResource(R.string.revanced_enable_title),
                    subtitle = stringResource(R.string.revanced_enable_summary),
                    checked = enabled,
                    icon = Icons.Rounded.PlayCircle,
                    onCheckedChange = { want ->
                        if (HubSettings.setRevancedEnabled(want)) {
                            enabled = want
                            Toast.makeText(
                                context,
                                R.string.revanced_reboot_toast,
                                Toast.LENGTH_SHORT,
                            ).show()
                        } else {
                            Toast.makeText(
                                context,
                                R.string.revanced_toggle_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
                // Read by the package manager on each install: applies at once, no reboot
                SettingSwitch(
                    title = stringResource(R.string.revanced_playstore_guard_title),
                    subtitle = stringResource(R.string.revanced_playstore_guard_summary),
                    checked = blockUpdates,
                    icon = Icons.Rounded.Shield,
                    enabled = enabled,
                    onCheckedChange = { want ->
                        if (HubSettings.setRevancedBlockUpdates(want)) {
                            blockUpdates = want
                        } else {
                            Toast.makeText(
                                context,
                                R.string.revanced_toggle_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
            }
        }

        item(key = "revanced_modules") {
            SettingsCard(title = stringResource(R.string.revanced_section_apps)) {
                ReVancedModuleRow(
                    icon = Icons.Rounded.SmartDisplay,
                    title = stringResource(R.string.revanced_app_youtube),
                    summary = stringResource(
                        if (hasYouTube) R.string.revanced_module_ready else R.string.revanced_module_missing,
                    ),
                    active = hasYouTube && enabled,
                )
                ReVancedModuleRow(
                    icon = Icons.Rounded.MusicNote,
                    title = stringResource(R.string.revanced_app_ytmusic),
                    summary = stringResource(
                        if (hasMusic) R.string.revanced_module_ready else R.string.revanced_module_missing,
                    ),
                    active = hasMusic && enabled,
                )
            }
        }

        item(key = "revanced_hint") {
            InfoBannerCard(stringResource(R.string.revanced_hint))
        }
    }
}

@Composable
private fun ReVancedModuleRow(icon: ImageVector, title: String, summary: String, active: Boolean) = ZeroOneRow(
    title = title,
    summary = summary,
    icon = icon,
    value = stringResource(if (active) R.string.state_on else R.string.state_off),
)
