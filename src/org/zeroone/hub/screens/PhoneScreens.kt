/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.zeroone.hub.R
import org.zeroone.hub.data.readSysJson
import org.zeroone.hub.data.writeSysString
import org.zeroone.hub.ui.Haptic
import org.zeroone.hub.ui.HubChoiceRow
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.HubToggleRow
import org.zeroone.hub.ui.rememberHaptic

private data class LargeFileItem(val name: String, val folder: String, val sizeMb: Long)

private const val GB = 1024.0 * 1024.0 * 1024.0

private class Space(val ramFree: Double, val ramTotal: Double, val dataFree: Double, val dataTotal: Double)

private fun gigabytes(v: Double, digits: Int) = String.format(Locale.getDefault(), "%.${digits}f", v)

/** Free of all storage, such as "120.4 of 256 GB". */
@Composable
internal fun freeStorage(): String {
    val data = remember { StatFs(Environment.getDataDirectory().path) }
    return stringResource(
        R.string.care2_of, gigabytes(data.availableBytes / GB, 1), gigabytes(data.totalBytes / GB, 0),
    )
}

/** Free storage and memory, clearing app caches, and the largest files. */
@Composable
fun StorageScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()

    var space by remember { mutableStateOf<Space?>(null) }
    var largeFiles by remember { mutableStateOf<List<LargeFileItem>>(emptyList()) }
    var cleaning by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        space = withContext(Dispatchers.IO) { readSpace(context) }
        largeFiles = withContext(Dispatchers.IO) { findLargeFiles() }
    }
    val cleaned = stringResource(R.string.dcare_cache_done)

    HubPage(title = stringResource(R.string.care2_storage), onBack = onBack) {
        item(key = "storage_space") {
            HubGroup(title = null) {
                space?.let { s ->
                    SpaceRow(
                        stringResource(R.string.care2_free_storage),
                        stringResource(R.string.care2_of, gigabytes(s.dataFree, 1), gigabytes(s.dataTotal, 0)),
                    )
                    SpaceRow(
                        stringResource(R.string.care2_free_ram),
                        stringResource(R.string.care2_of, gigabytes(s.ramFree, 1), gigabytes(s.ramTotal, 0)),
                    )
                }
                Button(
                    onClick = {
                        haptic(Haptic.CLICK)
                        cleaning = true
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                runCatching { context.packageManager.freeStorageAndNotify(Long.MAX_VALUE / 2, null) }
                            }
                            space = withContext(Dispatchers.IO) { readSpace(context) }
                            cleaning = false
                            Toast.makeText(context, cleaned, Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = !cleaning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .defaultMinSize(minHeight = 48.dp),
                ) { Text(stringResource(if (cleaning) R.string.dcare_cleaning else R.string.care2_clean)) }
            }
        }
        if (largeFiles.isNotEmpty()) {
            item(key = "storage_large") {
                HubGroup(stringResource(R.string.care2_large)) {
                    largeFiles.take(10).forEach { f ->
                        SpaceRow(f.name, stringResource(R.string.care2_mb, f.sizeMb.toInt()), f.folder)
                    }
                }
            }
        }
    }
}

private const val KEY_RESTART = "zeroone_auto_reboot_config"

/** The time of the weekly restart as "Sunday 03:00", or that there is none. */
@Composable
internal fun weeklyRestartName(context: Context): String {
    val restart = readSysJson(context, KEY_RESTART)
    if (!restart.optBoolean("enabled", false)) return stringResource(R.string.state_off)
    val day = restart.optInt("dayOfWeek", Calendar.SUNDAY)
    val name = RESTART_DAYS.firstOrNull { it.first == day }?.second ?: return stringResource(R.string.state_on)
    return stringResource(name) + " " + restartTime(restart.optInt("hour", 3))
}

private val RESTART_DAYS = listOf(
    Calendar.SUNDAY to R.string.dcare_day_sun,
    Calendar.WEDNESDAY to R.string.dcare_day_wed,
    Calendar.SATURDAY to R.string.dcare_day_sat,
)

private fun restartTime(hour: Int) = String.format(Locale.US, "%02d:00", hour)

@Composable
fun WeeklyRestartScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val restart = remember { readSysJson(context, KEY_RESTART) }
    var on by remember { mutableStateOf(restart.optBoolean("enabled", false)) }
    var day by remember { mutableIntStateOf(restart.optInt("dayOfWeek", Calendar.SUNDAY)) }
    var hour by remember { mutableIntStateOf(restart.optInt("hour", 3)) }
    fun save() = writeSysString(
        context,
        KEY_RESTART,
        restart.put("enabled", on).put("dayOfWeek", day).put("hour", hour).put("minBattery", 30).toString(),
    )

    HubPage(title = stringResource(R.string.care2_restart), onBack = onBack) {
        item(key = "weekly_restart") {
            HubGroup(title = null) {
                HubToggleRow(
                    stringResource(R.string.care2_restart_on), on, summary = stringResource(R.string.care2_restart_sub),
                ) { on = it; save() }
                if (on) {
                    HubChoiceRow(
                        title = stringResource(R.string.care2_day),
                        options = RESTART_DAYS.map { (value, name) -> value to stringResource(name) },
                        selected = day,
                    ) { day = it; save() }
                    HubChoiceRow(
                        title = stringResource(R.string.care2_time),
                        options = listOf(2, 3, 4).map { it to restartTime(it) },
                        selected = hour,
                    ) { hour = it; save() }
                }
            }
        }
    }
}

/** A name and a figure; nothing to tap. */
@Composable
private fun SpaceRow(title: String, value: String, under: String? = null) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!under.isNullOrEmpty()) {
                Text(under, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

private fun readSpace(context: Context): Space {
    val mem = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(mem)
    val data = StatFs(Environment.getDataDirectory().path)
    return Space(mem.availMem / GB, mem.totalMem / GB, data.availableBytes / GB, data.totalBytes / GB)
}

private fun findLargeFiles(): List<LargeFileItem> {
    val root = Environment.getExternalStorageDirectory() ?: return emptyList()
    val out = ArrayList<LargeFileItem>()
    fun scan(dir: File, depth: Int) {
        if (depth > 3 || !dir.isDirectory) return
        for (f in dir.listFiles() ?: return) {
            if (f.isDirectory) {
                scan(f, depth + 1)
            } else if (f.length() >= 50L * 1024L * 1024L) {
                out.add(LargeFileItem(f.name, f.parentFile?.name.orEmpty(), f.length() / (1024L * 1024L)))
            }
        }
    }
    listOf("Download", "Movies", "DCIM", "Documents").forEach { scan(File(root, it), 0) }
    return out.sortedByDescending { it.sizeMb }
}
