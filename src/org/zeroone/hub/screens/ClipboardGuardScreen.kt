/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.zeroone.hub.R
import org.zeroone.hub.data.readSysInt
import org.zeroone.hub.data.writeSysInt
import org.zeroone.hub.ui.HubChoiceRow
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.HubValueRow

internal const val KEY_CLIPBOARD_AUTO_CLEAR_SEC = "zeroone_clipboard_auto_clear_sec"

private val CLEAR_AFTER = listOf(
    0 to R.string.sec2_never,
    30 to R.string.clip_timeout_30s,
    60 to R.string.clip_timeout_60s,
    180 to R.string.clip_timeout_3m,
    300 to R.string.clip_timeout_5m,
)

/** When copied text is cleared, or null when it stays. */
@Composable
internal fun clipboardClearName(context: Context): String? = when (val sec = readSysInt(context, KEY_CLIPBOARD_AUTO_CLEAR_SEC, 0)) {
    0 -> null
    else -> CLEAR_AFTER.firstOrNull { it.first == sec }?.let { stringResource(it.second) } ?: stringResource(R.string.state_on)
}

/** When copied text is cleared. Which apps may read it is one of the app rules. */
@Composable
fun ClipboardGuardScreen(onOpenAppRules: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var clearSec by remember { mutableIntStateOf(readSysInt(context, KEY_CLIPBOARD_AUTO_CLEAR_SEC, 0)) }
    var cleared by remember { mutableStateOf(false) }

    HubPage(title = stringResource(R.string.menu_clip_clear), onBack = onBack) {
        item(key = "clip_clear") {
            HubGroup(title = null) {
                HubChoiceRow(
                    title = stringResource(R.string.clip2_after),
                    options = CLEAR_AFTER.map { (sec, name) -> sec to stringResource(name) },
                    selected = clearSec,
                ) {
                    clearSec = it
                    writeSysInt(context, KEY_CLIPBOARD_AUTO_CLEAR_SEC, it)
                }
                HubValueRow(
                    stringResource(if (cleared) R.string.clip_cleared_now else R.string.clip_clear_now),
                    chevron = false,
                ) {
                    runCatching { context.getSystemService(ClipboardManager::class.java)?.clearPrimaryClip() }
                    cleared = true
                }
            }
        }
        item(key = "clip_links") {
            HubGroup(title = null) {
                HubValueRow(
                    title = stringResource(R.string.sec2_rules),
                    summary = stringResource(R.string.clip2_apps_sub),
                    icon = Icons.Rounded.Rule,
                    onClick = onOpenAppRules,
                )
            }
        }
    }
}
