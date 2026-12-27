/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.zeroone.hub.R
import org.zeroone.hub.data.LOCK_STUDIO_PRESET_CATEGORIES
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.hub.data.LockStudioPreset
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalField
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.SegmentedColumn
import org.zeroone.support.expressive.ZeroOneBarButton
import org.zeroone.support.expressive.ZeroOneChips
import org.zeroone.support.expressive.ZeroOnePage
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.ZeroOneSwitchRow
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic

private val CARD_HEIGHT = 410.dp

/** Enough for a preview the size of a finger; dozens of them must not scale down the whole photo. */
private const val SMALL_WIDTH = 300
private const val COLUMNS = 4

/** A small copy of a picture, made off the main thread; the picture itself until it is there. */
@Composable
internal fun rememberSmall(image: ImageBitmap?): ImageBitmap? {
    val small by produceState(image, image) {
        value = image
        if (image != null && image.width > SMALL_WIDTH) {
            value = withContext(Dispatchers.Default) {
                val height = (image.height.toLong() * SMALL_WIDTH / image.width).toInt().coerceAtLeast(1)
                android.graphics.Bitmap.createScaledBitmap(image.asAndroidBitmap(), SMALL_WIDTH, height, true)
                    .asImageBitmap()
            }
        }
    }
    return small
}

/** Lets something reach the edges of the screen from inside a padded field. */
private fun Modifier.wide(side: Dp): Modifier = layout { measurable, constraints ->
    val more = side.roundToPx()
    val width = constraints.maxWidth + more * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(-more, 0) }
}

/**
 * All lock screens: a large one to look at, with the others beside it, and every style of the
 * chosen kind below. Page 0 is the lock screen in use; the styles are shown with its own depth.
 */
@Composable
internal fun LockStudioGallery(
    config: LockStudioConfig,
    wallpaper: ImageBitmap?,
    subject: ImageBitmap?,
    smallWallpaper: ImageBitmap?,
    smallSubject: ImageBitmap?,
    screenAspect: Float,
    presets: List<LockStudioPreset>,
    pager: PagerState,
    category: String,
    onCategory: (String) -> Unit,
    stale: Boolean,
    busy: Boolean,
    onFindSubject: () -> Unit,
    onDismissStale: () -> Unit,
    onEnabled: (Boolean) -> Unit,
    onBack: () -> Unit,
    onWallpaper: () -> Unit,
    onUse: (LockStudioConfig) -> Unit,
    onCustomize: (LockStudioConfig?) -> Unit,
    onShare: () -> Unit,
    onImport: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    val list = rememberLazyListState()
    val page = pager.currentPage.coerceIn(0, presets.size)
    val preset = presets.getOrNull(page - 1)
    fun shown(index: Int): LockStudioConfig =
        (presets.getOrNull(index - 1)?.let { config.withStyleOf(it.config) } ?: config).effective()

    ZeroOnePage(
        title = stringResource(R.string.ls_lock_screens),
        onBack = onBack,
        listState = list,
        actions = {
            ZeroOneBarButton(Icons.Rounded.Wallpaper, stringResource(R.string.ls_change_lockscreen_wallpaper)) {
                onWallpaper()
            }
        },
        hero = {
            val width = CARD_HEIGHT * screenAspect
            BoxWithConstraints(Modifier.wide(20.dp).fillMaxWidth()) {
                HorizontalPager(
                    state = pager,
                    pageSize = PageSize.Fixed(width),
                    pageSpacing = 12.dp,
                    contentPadding = PaddingValues(horizontal = ((maxWidth - width) / 2).coerceAtLeast(0.dp)),
                    modifier = Modifier.fillMaxWidth().height(CARD_HEIGHT),
                ) { index ->
                    val name = styleName(presets.getOrNull(index - 1)?.config ?: config)
                    LockStudioPreviewCanvas(
                        config = shown(index),
                        wallpaper = wallpaper,
                        subjectCutout = subject,
                        aodPreview = false,
                        notifPreview = false,
                        interactiveDrag = false,
                        modifier = Modifier
                            .height(CARD_HEIGHT)
                            .aspectRatio(screenAspect)
                            .clip(RoundedCornerShape(28.dp))
                            .clickable(role = Role.Button) {
                                haptic(Haptic.CLICK)
                                if (index == page) onCustomize(presets.getOrNull(index - 1)?.config)
                                else scope.launch { pager.animateScrollToPage(index) }
                            }
                            .semantics { contentDescription = name },
                    )
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(top = 16.dp).semantics(mergeDescendants = true) {
                    liveRegion = LiveRegionMode.Polite
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    styleName(preset?.config ?: config),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                )
                Text(
                    when {
                        preset != null -> stringResource(presetCategoryLabel(preset.category)) + " · " +
                            stringResource(R.string.ls_page_of, page, presets.size)
                        config.enabled -> stringResource(R.string.ls_in_use)
                        else -> stringResource(R.string.ls_studio_off)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalField.current?.muted ?: MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
            FieldButtons(
                quiet = stringResource(if (preset == null) R.string.ls_share_code else R.string.ls_use_this),
                onQuiet = {
                    haptic(Haptic.CLICK)
                    if (preset == null) {
                        onShare()
                    } else {
                        onUse(preset.config)
                        scope.launch { pager.animateScrollToPage(0) }
                    }
                },
                loud = stringResource(R.string.ls_customize),
                onLoud = {
                    haptic(Haptic.CLICK)
                    onCustomize(preset?.config)
                },
            )
        },
    ) {
        if (stale) {
            item(key = "stale") { StaleCard(busy, onFindSubject, onDismissStale) }
        }
        item(key = "switch") {
            SegmentedColumn {
                ZeroOneSwitchRow(
                    title = stringResource(R.string.ls_use_lock_studio),
                    summary = stringResource(
                        if (config.enabled) R.string.ls_use_lock_studio_summary else R.string.ls_use_lock_studio_off,
                    ),
                    checked = config.enabled,
                    onCheckedChange = onEnabled,
                )
            }
        }
        item(key = "kinds") {
            Column {
                SectionTitle(stringResource(R.string.ls_styles_title))
                ZeroOneChips(
                    options = LOCK_STUDIO_PRESET_CATEGORIES.map { it to stringResource(presetCategoryLabel(it)) },
                    selected = category,
                    ground = rememberGrounds().row,
                ) {
                    onCategory(it)
                    scope.launch { pager.scrollToPage(0) }
                }
            }
        }
        val rows = presets.chunked(COLUMNS)
        items(rows.size, key = { "$category$it" }) { line ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rows[line].forEachIndexed { i, item ->
                    val index = line * COLUMNS + i + 1
                    StyleTile(
                        name = item.config.presetName,
                        config = shown(index),
                        wallpaper = smallWallpaper,
                        subject = smallSubject,
                        aspect = screenAspect,
                        selected = index == page,
                        modifier = Modifier.weight(1f),
                    ) {
                        // The large one is what a style is judged by, so it comes into view
                        scope.launch { list.animateScrollToItem(0) }
                        scope.launch { pager.scrollToPage(index) }
                    }
                }
                repeat(COLUMNS - rows[line].size) { Spacer(Modifier.weight(1f)) }
            }
        }
        item(key = "import") {
            SegmentedColumn {
                ZeroOneRow(
                    title = stringResource(R.string.ls_import_code),
                    summary = stringResource(R.string.ls_import_note),
                    icon = Icons.Rounded.Download,
                    onClick = onImport,
                )
            }
        }
    }
}

/** The two buttons of a field: what is likely next stands out, the other one is an outline. */
@Composable
private fun FieldButtons(quiet: String, onQuiet: () -> Unit, loud: String, onLoud: () -> Unit) {
    val field = LocalField.current
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onQuiet,
            border = BorderStroke(2.dp, field?.muted ?: colors.outline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = field?.content ?: colors.onSurface),
            modifier = Modifier.weight(1f).heightIn(min = 54.dp),
        ) { Text(quiet, textAlign = TextAlign.Center) }
        Button(
            onClick = onLoud,
            colors = ButtonDefaults.buttonColors(
                containerColor = field?.content ?: colors.primary,
                contentColor = field?.container ?: colors.onPrimary,
            ),
            modifier = Modifier.weight(1f).heightIn(min = 54.dp),
        ) { Text(loud, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun StaleCard(busy: Boolean, onFind: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(rememberGrounds().row)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.primary)
        Column {
            Text(stringResource(R.string.ls_stale_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.ls_stale_text),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onFind, enabled = !busy) {
                    Text(stringResource(if (busy) R.string.ls_finding_subject else R.string.ls_stale_find))
                }
                FilledTonalButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.ls_dismiss)) }
            }
        }
    }
}

/** A style as small as an app icon: the upper part of the lock screen, where the clock is. */
@Composable
private fun StyleTile(
    name: String,
    config: LockStudioConfig,
    wallpaper: ImageBitmap?,
    subject: ImageBitmap?,
    aspect: Float,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) colors.primary else rememberGrounds().page)
            .selectable(selected, role = Role.RadioButton) {
                haptic(Haptic.CLICK)
                onClick()
            }
            .padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(17.dp))) {
            LockStudioPreviewCanvas(
                config = config,
                wallpaper = wallpaper,
                subjectCutout = subject,
                aodPreview = false,
                notifPreview = false,
                interactiveDrag = false,
                corner = 0.dp,
                modifier = Modifier.partOf(aspect, 0f).clearAndSetSemantics {},
            )
        }
        Text(
            name,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 15.sp, letterSpacing = 0.sp),
            color = if (selected) colors.onPrimary else colors.onSurface,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 1.dp, vertical = 5.dp),
        )
    }
}

/**
 * A whole lock screen as wide as its place, of which only the part around [center] is seen: 0 is
 * its upper edge, 1 the lower one.
 */
internal fun Modifier.partOf(aspect: Float, center: Float): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = (width / aspect).toInt()
    val placeable = measurable.measure(Constraints.fixed(width, height))
    val room = constraints.constrainHeight(height)
    val top = (height * center - room / 2f).toInt().coerceIn(0, (height - room).coerceAtLeast(0))
    layout(width, room) { placeable.place(0, -top) }
}
