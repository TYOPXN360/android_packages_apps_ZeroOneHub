/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.launch
import org.zeroone.hub.R
import org.zeroone.hub.data.LOCK_STUDIO_PRESET_CATALOG
import org.zeroone.hub.data.LOCK_STUDIO_PRESET_CATEGORIES
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.hub.data.LockStudioPreset
import org.zeroone.support.expressive.LocalAnimationsEnabled
import org.zeroone.support.expressive.ZeroOneToastHost
import org.zeroone.support.expressive.ZeroOneToastState

/** All styles, one kind after the other: the order in which the gallery goes through them. */
internal val STUDIO_STYLES: List<LockStudioPreset> =
    LOCK_STUDIO_PRESET_CATALOG.sortedBy { LOCK_STUDIO_PRESET_CATEGORIES.indexOf(it.category) }

private val STUDIO_KINDS: List<String> = STUDIO_STYLES.map { it.category }.distinct()

/**
 * All lock screens, one at a time over the whole display, as they will really look. Page 0 is the
 * lock screen in use, the others are [STUDIO_STYLES] with the depth of the one in use. A tap on the
 * photo takes everything else away.
 */
@Composable
internal fun LockStudioGallery(
    config: LockStudioConfig,
    wallpaper: ImageBitmap?,
    subject: ImageBitmap?,
    shade: Float,
    aspect: Float,
    pager: PagerState,
    stale: Boolean,
    busy: Boolean,
    toast: ZeroOneToastState,
    onFindSubject: () -> Unit,
    onDismissStale: () -> Unit,
    onBack: () -> Unit,
    onWallpaper: () -> Unit,
    onMore: () -> Unit,
    onTurnOn: () -> Unit,
    onUse: (LockStudioConfig) -> Unit,
    onCustomize: (LockStudioConfig?) -> Unit,
    onShare: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val animate = LocalAnimationsEnabled.current
    val seeAll = stringResource(R.string.ls_see_all)
    var whole by remember { mutableStateOf(false) }
    BackHandler(enabled = whole) { whole = false }

    val page = pager.currentPage.coerceIn(0, STUDIO_STYLES.size)
    val preset = STUDIO_STYLES.getOrNull(page - 1)
    fun style(index: Int): LockStudioConfig =
        STUDIO_STYLES.getOrNull(index - 1)?.let { config.withStyleOf(it.config) } ?: config
    fun open(index: Int) {
        scope.launch {
            // Only the next one is worth a slide: far ones would rush past
            if (animate && abs(index - pager.currentPage) == 1) pager.animateScrollToPage(index)
            else pager.scrollToPage(index)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val most = maxHeight * 0.72f
        HorizontalPager(state = pager, pageSpacing = 8.dp, modifier = Modifier.fillMaxSize()) { index ->
            val shown = remember(config, index) { style(index).effective() }
            val name = styleName(shown)
            LockStudioPreviewCanvas(
                config = shown,
                wallpaper = wallpaper,
                subjectCutout = subject,
                aodPreview = false,
                notifPreview = false,
                interactiveDrag = false,
                corner = 0.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = null, indication = null, onClickLabel = seeAll) { whole = !whole }
                    .semantics { contentDescription = name },
            )
        }

        TopShade(shade)

        AnimatedVisibility(
            rememberEntering(!whole),
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PhotoIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ls_back), onBack)
                Spacer(Modifier.weight(1f))
                PhotoIconButton(
                    Icons.Rounded.Wallpaper, stringResource(R.string.ls_change_lockscreen_wallpaper), onWallpaper,
                )
                PhotoIconButton(Icons.Rounded.MoreVert, stringResource(R.string.ls_more), onMore)
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            ZeroOneToastHost(
                toast,
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    .then(if (whole) Modifier.navigationBarsPadding() else Modifier),
            )
            AnimatedVisibility(
                rememberEntering(!whole),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (busy) {
                        FindingSubject(Modifier.padding(bottom = 4.dp))
                    } else if (stale) {
                        NewWallpaper(onFindSubject, onDismissStale)
                    }
                    StudioPanel(most) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp).semantics(mergeDescendants = true) {
                                liveRegion = LiveRegionMode.Polite
                            },
                        ) {
                            Text(
                                styleName(preset?.config ?: config),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.semantics { heading() },
                            )
                            Text(
                                place(preset, config.enabled),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        StudioTabs(
                            options = STUDIO_KINDS.map { it to stringResource(presetCategoryLabel(it)) },
                            selected = preset?.category,
                        ) { kind -> open(STUDIO_STYLES.indexOfFirst { it.category == kind } + 1) }
                        Spacer(Modifier.height(6.dp))
                        StudioStrip(
                            names = listOf(stringResource(R.string.ls_in_use)) + STUDIO_STYLES.map { it.config.presetName },
                            selected = page,
                            named = false,
                            onSelect = { open(it) },
                        ) { index ->
                            val picture = remember(config, index) { style(index).effective().forPicture() }
                            ClockPicture(picture, aspect, named = false)
                        }
                        Spacer(Modifier.height(12.dp))
                        PanelButtons {
                            when {
                                preset != null -> PanelButton(
                                    stringResource(R.string.ls_use_this), first = true, loud = true,
                                ) { onUse(preset.config) }
                                config.enabled -> PanelButton(
                                    stringResource(R.string.ls_share), first = true, loud = false, onClick = onShare,
                                )
                                else -> PanelButton(
                                    stringResource(R.string.ls_turn_on), first = true, loud = true, onClick = onTurnOn,
                                )
                            }
                            PanelButton(
                                stringResource(R.string.ls_customize),
                                first = false,
                                loud = preset == null && config.enabled,
                            ) { onCustomize(preset?.config) }
                        }
                    }
                }
            }
        }
    }
}

/** Where a style is among its kind, or what the lock screen in use does. */
@Composable
private fun place(preset: LockStudioPreset?, enabled: Boolean): String {
    if (preset == null) return stringResource(if (enabled) R.string.ls_in_use else R.string.ls_studio_off)
    val kind = STUDIO_STYLES.filter { it.category == preset.category }
    return stringResource(presetCategoryLabel(preset.category)) + " · " +
        stringResource(R.string.ls_page_of, kind.indexOf(preset) + 1, kind.size)
}

/** The cutout is still the one of the old wallpaper. */
@Composable
private fun NewWallpaper(onFind: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f, fill = false)) {
            PhotoButton(onFind) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    ButtonText(stringResource(R.string.ls_new_wallpaper))
                }
            }
        }
        PhotoIconButton(Icons.Rounded.Close, stringResource(R.string.ls_dismiss), onDismiss)
    }
}
