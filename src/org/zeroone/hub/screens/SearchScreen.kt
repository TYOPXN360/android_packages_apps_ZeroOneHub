/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Crop169
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCell
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.zeroone.hub.R
import org.zeroone.hub.data.HubSearch
import org.zeroone.support.expressive.ConnectedGroup
import org.zeroone.support.expressive.ConnectedNavRow
import org.zeroone.support.expressive.ExpressiveTone
import org.zeroone.support.expressive.LocalFieldTone
import org.zeroone.support.expressive.LocalZeroOneStyle
import org.zeroone.support.expressive.StatusBarIcons
import org.zeroone.support.expressive.ZeroOneBarButton
import org.zeroone.support.expressive.ZeroOneStyle
import org.zeroone.support.expressive.rememberFieldColors
import org.zeroone.support.expressive.rememberGrounds

/**
 * Search across the Hub: opened from the search button on the home screen. Results are grouped
 * by where they are; tapping one opens its page (and scrolls to the setting on feature pages).
 */
@Composable
fun SearchScreen(onOpen: (route: String, focus: String?) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    var query by rememberSaveable { mutableStateOf("") }
    val index by produceState<List<HubSearch.Entry>?>(null, context) {
        value = withContext(Dispatchers.Default) { HubSearch.build(context) }
    }
    val results = remember(index, query) { index?.let { HubSearch.search(it, query) }.orEmpty() }
    val background = rememberGrounds().page
    val bar = if (LocalZeroOneStyle.current == ZeroOneStyle.EXPRESSIVE) {
        background
    } else {
        rememberFieldColors(LocalFieldTone.current).container
    }

    StatusBarIcons(bar)

    // Keyboard up on open, but not again when coming back to earlier results
    LaunchedEffect(Unit) { if (query.isEmpty()) runCatching { focus.requestFocus() } }

    Scaffold(
        containerColor = background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bar)
                    .statusBarsPadding()
                    .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ZeroOneBarButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.navigate_up),
                    onClick = onBack,
                )
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    onSearch = { keyboard?.hide() },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                )
            }
        },
    ) { padding ->
        when {
            query.isBlank() -> SearchMessage(Icons.Rounded.Search, stringResource(R.string.search_empty_hint), padding)
            index != null && results.isEmpty() ->
                SearchMessage(Icons.Rounded.SearchOff, stringResource(R.string.search_no_results, query.trim()), padding)
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().imePadding(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 2.dp,
                    bottom = padding.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Pages first, then settings grouped by where they are (in order of best match)
                val pages = results.filter { it.path.isEmpty() }
                val groups = results.filter { it.path.isNotEmpty() }.groupBy { it.path }
                if (pages.isNotEmpty()) {
                    item(key = "pages") {
                        ResultGroup(stringResource(R.string.search_pages), pages, onOpen = { e ->
                            keyboard?.hide()
                            onOpen(e.route, e.focus)
                        })
                    }
                }
                groups.forEach { (path, entries) ->
                    item(key = "group-$path") {
                        ResultGroup(path, entries, onOpen = { e ->
                            keyboard?.hide()
                            onOpen(e.route, e.focus)
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = RoundedCornerShape(28.dp),
        color = rememberGrounds().row,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.search_clear))
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }
        }
    }
}

@Composable
private fun ResultGroup(label: String, entries: List<HubSearch.Entry>, onOpen: (HubSearch.Entry) -> Unit) {
    ConnectedGroup(label = label) {
        entries.forEachIndexed { i, e ->
            ConnectedNavRow(
                title = e.title,
                summary = e.summary,
                icon = searchIcon(e.icon),
                tone = TONES[(e.route.hashCode() and Int.MAX_VALUE) % TONES.size],
                index = i,
                count = entries.size,
                onClick = { onOpen(e) },
            )
        }
    }
}

@Composable
private fun SearchMessage(icon: ImageVector, text: String, padding: PaddingValues) {
    Box(
        modifier = Modifier.fillMaxSize().padding(padding).imePadding().padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private val TONES = listOf(
    ExpressiveTone.PRIMARY, ExpressiveTone.CORAL, ExpressiveTone.MINT,
    ExpressiveTone.TERTIARY, ExpressiveTone.AMBER, ExpressiveTone.TEAL,
)

/** The icons HubSearch and feature_pages.json name. */
private fun searchIcon(name: String): ImageVector = when (name) {
    "AcUnit" -> Icons.Rounded.AcUnit
    "Album" -> Icons.Rounded.Album
    "Animation" -> Icons.Rounded.Animation
    "Apps" -> Icons.Rounded.Apps
    "AutoAwesome" -> Icons.Rounded.AutoAwesome
    "Backup" -> Icons.Rounded.Backup
    "BatteryChargingFull" -> Icons.Rounded.BatteryChargingFull
    "Bedtime" -> Icons.Rounded.Bedtime
    "Bolt" -> Icons.Rounded.Bolt
    "Brightness" -> Icons.Rounded.Brightness6
    "BrightnessAuto" -> Icons.Rounded.BrightnessAuto
    "Call" -> Icons.Rounded.Call
    "ContentCopy" -> Icons.Rounded.ContentCopy
    "ContentPaste" -> Icons.Rounded.ContentPaste
    "Crop169" -> Icons.Rounded.Crop169
    "Dashboard" -> Icons.Rounded.Dashboard
    "FontDownload" -> Icons.Rounded.FontDownload
    "Gesture" -> Icons.Rounded.Gesture
    "Gradient" -> Icons.Rounded.Gradient
    "GraphicEq" -> Icons.Rounded.GraphicEq
    "GridView" -> Icons.Rounded.GridView
    "Headphones" -> Icons.Rounded.Headphones
    "Info" -> Icons.Rounded.Info
    "Key" -> Icons.Rounded.Key
    "Lock" -> Icons.Rounded.Lock
    "Memory" -> Icons.Rounded.Memory
    "NetworkCell" -> Icons.Rounded.NetworkCell
    "NightlightRound" -> Icons.Rounded.NightlightRound
    "Notifications" -> Icons.Rounded.Notifications
    "NotificationsActive" -> Icons.Rounded.NotificationsActive
    "NotificationsOff" -> Icons.Rounded.NotificationsOff
    "Palette" -> Icons.Rounded.Palette
    "PlayCircle" -> Icons.Rounded.PlayCircle
    "Radar" -> Icons.Rounded.Radar
    "RadioButtonChecked" -> Icons.Rounded.RadioButtonChecked
    "RestartAlt" -> Icons.Rounded.RestartAlt
    "Rule" -> Icons.Rounded.Rule
    "Screenshot" -> Icons.Rounded.Screenshot
    "Shield" -> Icons.Rounded.Shield
    "Smartphone" -> Icons.Rounded.Smartphone
    "Speed" -> Icons.Rounded.Speed
    "Storage" -> Icons.Rounded.Storage
    "Style" -> Icons.Rounded.Style
    "VerifiedUser" -> Icons.Rounded.VerifiedUser
    "Vibration" -> Icons.Rounded.Vibration
    "ViewCarousel" -> Icons.Rounded.ViewCarousel
    "VolumeUp" -> Icons.Rounded.VolumeUp
    "Wifi" -> Icons.Rounded.Wifi
    "WifiTethering" -> Icons.Rounded.WifiTethering
    else -> Icons.Rounded.Tune
}
