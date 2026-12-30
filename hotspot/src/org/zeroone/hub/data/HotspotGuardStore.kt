/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.data

import android.content.Context
import android.os.Environment
import android.provider.Settings
import android.util.AtomicFile
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONObject

/** Used by the page of the Hub and by the hotspot page of Settings. */
object HotspotGuardStore {
    private const val FILE_NAME = "zeroone_hotspot_state.json"
    private const val KEY_CONFIG = "zeroone_hotspot_guard_config"
    private const val DATA_LIMIT = "dataLimitMb"
    private const val IDLE_OFF = "idleOffMin"

    /** The limits offered at once, 0 is no limit. Any other up to the maximum can be typed. */
    val DATA_LIMITS_MB = listOf(0, 200, 500, 1024, 2048, 5120)
    val IDLE_OFF_MIN = listOf(0, 3, 5, 10, 15, 30)

    // As in ZeroOnePowerOpsService
    const val MAX_DATA_LIMIT_MB = 1024 * 1024
    const val MAX_IDLE_OFF_MIN = 24 * 60

    fun dataLimitMb(context: Context): Int = config(context).optInt(DATA_LIMIT, 0)

    fun setDataLimitMb(context: Context, mb: Int) = put(context, DATA_LIMIT, mb)

    /** 0 is off, also when it was never set, as in ZeroOnePowerOpsService. */
    fun idleOffMin(context: Context): Int = config(context).optInt(IDLE_OFF, 0)

    fun setIdleOffMin(context: Context, minutes: Int) = put(context, IDLE_OFF, minutes)

    private fun config(context: Context): JSONObject = runCatching {
        JSONObject(Settings.System.getString(context.contentResolver, KEY_CONFIG) ?: "{}")
    }.getOrElse { JSONObject() }

    /** Changes this value and keeps the others. */
    private fun put(context: Context, name: String, value: Int) {
        runCatching {
            val changed = config(context).put(name, value)
            Settings.System.putString(context.contentResolver, KEY_CONFIG, changed.toString())
        }
    }

    /** [text] times [unit] as a whole number, or null if it is not one from 1 to [max]. */
    fun parseCustom(text: String, unit: Int, max: Int): Int? {
        val number = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
        val value = number * unit
        return if (value >= 1.0 && value <= max) value.roundToInt() else null
    }

    fun formatLimit(mb: Int): String =
        if (mb < 1024) "$mb MB"
        else String.format(Locale.US, "%.2f", mb / 1024.0).trimEnd('0').trimEnd('.') + " GB"

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024L * 1024L ->
            String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "0 MB"
    }

    data class LiveHotspotState(
        val active: Boolean,
        val startedAt: Long,
        val sessionBytes: Long,
        val clientCount: Int,
        val clients: List<String>,
    )

    fun loadLive(): LiveHotspotState {
        val f = File(Environment.getDataSystemDirectory(), FILE_NAME)
        if (!f.exists()) return LiveHotspotState(false, 0L, 0L, 0, emptyList())
        return runCatching {
            val j = JSONObject(String(AtomicFile(f).readFully(), StandardCharsets.UTF_8))
            val arr = j.optJSONArray("clients")
            val clients = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
            LiveHotspotState(
                active = j.optBoolean("active", false),
                startedAt = j.optLong("startedAt", 0L),
                sessionBytes = j.optLong("sessionBytes", 0L),
                clientCount = j.optInt("clientCount", clients.size),
                clients = clients,
            )
        }.getOrElse { LiveHotspotState(false, 0L, 0L, 0, emptyList()) }
    }
}
