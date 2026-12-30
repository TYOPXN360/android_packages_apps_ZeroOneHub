/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.data

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Settings.System: how the first page of the Hub shows its subjects. */
const val KEY_HUB_MENU = "zeroone_hub_menu"

/** The first page of the Hub. Both have the same subjects with the same pages behind them. */
enum class HubMenu(val id: Int) {
    /** All subjects in one list. */
    LIST(0),

    /** One group of subjects at a time, with a bar at the bottom to change it. */
    TABS(1),
    ;

    companion object {
        fun read(context: Context): HubMenu {
            val id = runCatching {
                Settings.System.getInt(context.contentResolver, KEY_HUB_MENU, LIST.id)
            }.getOrDefault(LIST.id)
            return entries.firstOrNull { it.id == id } ?: LIST
        }

        fun write(context: Context, menu: HubMenu) {
            runCatching { Settings.System.putInt(context.contentResolver, KEY_HUB_MENU, menu.id) }
        }
    }
}

/** The saved first page; changes as soon as another one is saved, also by a restored backup. */
@Composable
fun rememberHubMenu(): HubMenu {
    val context = LocalContext.current
    var menu by remember(context) { mutableStateOf(HubMenu.read(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                menu = HubMenu.read(context)
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(KEY_HUB_MENU),
                false,
                observer,
            )
        }
        // It may have changed between the first read and the registration
        menu = HubMenu.read(context)
        onDispose { runCatching { context.contentResolver.unregisterContentObserver(observer) } }
    }
    return menu
}
