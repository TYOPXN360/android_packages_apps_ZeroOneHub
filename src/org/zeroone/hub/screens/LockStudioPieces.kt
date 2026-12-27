/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.zeroone.hub.R
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalAnimationsEnabled
import org.zeroone.support.expressive.expressiveSpring
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic

/*
 * What the gallery and the editor of Lock Studio are made of: a lock screen over the whole display,
 * buttons on the photo, and one panel at the bottom.
 */

/** Buttons that lie on a photo of any color. */
internal val OVER_PHOTO = Color(0xCC10131E)

private val EDGE_RISE = 28.dp
private val STRIP_HEIGHT = 104.dp

/** Enough for a preview the size of a finger; a row of them must not scale down the whole photo. */
private const val SMALL_WIDTH = 300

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

/** An upper edge that rises to the right, like the slash in the ZeroOne mark. */
private object RisingEdge : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cut = with(density) { EDGE_RISE.toPx() }.coerceAtMost(size.height / 3f)
        return Outline.Generic(
            Path().apply {
                moveTo(0f, cut)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            },
        )
    }
}

/** The panel at the bottom. It scrolls once large text makes it higher than [most]. */
@Composable
internal fun StudioPanel(most: Dp, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RisingEdge)
            .background(rememberGrounds().page)
            // A touch beside the controls is not one on the photo behind
            .pointerInput(Unit) {},
        contentAlignment = Alignment.TopCenter,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(
                modifier = Modifier
                    .heightIn(max = most)
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(top = EDGE_RISE + 12.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                content = content,
            )
        }
    }
}

/** For something that also comes in when the page opens, and not only later. */
@Composable
internal fun rememberEntering(visible: Boolean): MutableTransitionState<Boolean> {
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    return state
}

/** Brings an item to the middle of its row, as far as the ends of the row allow. */
private suspend fun LazyListState.showInMiddle(index: Int, animate: Boolean) {
    // Before the first layout nothing is known about sizes
    snapshotFlow { layoutInfo.viewportSize.width }.first { it > 0 }
    val info = layoutInfo
    val items = info.visibleItemsInfo
    val size = (items.firstOrNull { it.index == index } ?: items.firstOrNull())?.size ?: 0
    val room = info.viewportSize.width - info.beforeContentPadding - info.afterContentPadding
    val offset = -((room - size) / 2).coerceAtLeast(0)
    if (animate) animateScrollToItem(index, offset) else scrollToItem(index, offset)
}

/** A row that keeps the chosen one of its [count] items in view. */
@Composable
private fun rememberRowAround(chosen: Int, count: Int): LazyListState {
    val list = rememberLazyListState()
    val animate = LocalAnimationsEnabled.current
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(chosen, count) {
        if (chosen in 0 until count) list.showInMiddle(chosen, animate && !first[0])
        first[0] = false
    }
    return list
}

/** Names next to each other, of which one is open. The row scrolls sideways. */
@Composable
internal fun <T> StudioTabs(
    options: List<Pair<T, String>>,
    selected: T?,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit,
) {
    val haptic = rememberHaptic()
    val animate = LocalAnimationsEnabled.current
    val colors = MaterialTheme.colorScheme
    val grounds = rememberGrounds()
    LazyRow(
        state = rememberRowAround(options.indexOfFirst { it.first == selected }, options.size),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.fillMaxWidth().selectableGroup(),
    ) {
        itemsIndexed(options) { _, (value, name) ->
            val on = value == selected
            val corner by animateDpAsState(
                if (on) 23.dp else 14.dp, expressiveSpring(animate, Spring.DampingRatioMediumBouncy), label = "tab_corner",
            )
            val ground by animateColorAsState(
                if (on) grounds.row else grounds.row.copy(alpha = 0f), expressiveSpring(animate), label = "tab_ground",
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
                    .background(ground)
                    .selectable(on, role = Role.Tab) {
                        haptic(Haptic.CLICK)
                        onSelect(value)
                    }
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 15.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = if (on) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Pictures next to each other, of which one is chosen: it is larger and rounder than the others.
 *
 * @param named whether the names stand on the pictures; without it only a screen reader says them
 */
@Composable
internal fun StudioStrip(
    names: List<String>,
    selected: Int,
    named: Boolean,
    onSelect: (Int) -> Unit,
    picture: @Composable (Int) -> Unit,
) {
    LazyRow(
        state = rememberRowAround(selected, names.size),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(STRIP_HEIGHT).selectableGroup(),
    ) {
        itemsIndexed(names) { index, name ->
            StudioTile(name, index == selected, named, onClick = { onSelect(index) }) { picture(index) }
        }
    }
}

@Composable
private fun StudioTile(
    name: String,
    selected: Boolean,
    named: Boolean,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    val haptic = rememberHaptic()
    val animate = LocalAnimationsEnabled.current
    val grounds = rememberGrounds()
    val spring = expressiveSpring<Dp>(animate, Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)
    val width by animateDpAsState(if (selected) 92.dp else 74.dp, spring, label = "tile_width")
    val height by animateDpAsState(if (selected) 100.dp else 88.dp, spring, label = "tile_height")
    val corner by animateDpAsState(if (selected) 34.dp else 20.dp, spring, label = "tile_corner")
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    Box(
        modifier = Modifier
            .size(width.coerceAtLeast(0.dp), height.coerceAtLeast(0.dp))
            .clip(shape)
            .background(if (selected) grounds.well else grounds.row)
            .selectable(selected, role = Role.RadioButton) {
                haptic(Haptic.CLICK)
                onClick()
            }
            .semantics { contentDescription = name },
    ) {
        Box(Modifier.fillMaxSize().clearAndSetSemantics {}) { picture() }
        if (named) {
            Text(
                name,
                color = Color.White,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
                fontWeight = FontWeight.SemiBold,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                    .padding(start = 5.dp, end = 5.dp, top = 14.dp, bottom = 9.dp)
                    .clearAndSetSemantics {},
            )
        }
        if (selected) Box(Modifier.matchParentSize().border(3.dp, MaterialTheme.colorScheme.primary, shape))
    }
}

/** Only the clock of a style, in the middle of a [StudioStrip]'s tile. */
@Composable
internal fun ClockPicture(config: LockStudioConfig, aspect: Float, named: Boolean) {
    val context = LocalContext.current
    // A clock for a bright photo is dark, and would not be seen on a dark tile
    val dark = remember(context, config) { Color(resolvePreviewColors(context, config).first).luminance() < 0.16f }
    LockStudioPreviewCanvas(
        config = config,
        wallpaper = null,
        subjectCutout = null,
        aodPreview = false,
        notifPreview = false,
        interactiveDrag = false,
        corner = 0.dp,
        clockOnly = true,
        modifier = Modifier
            .fillMaxSize()
            .background(if (dark) Color(0xFFDFE1E8) else Color.Transparent)
            // Room for the name under the clock
            .partOf(aspect, if (named) 0.55f else 0.5f),
    )
}

/** What [ClockPicture] shows of a style: the clock itself, wherever the style puts it. */
internal fun LockStudioConfig.forPicture(): LockStudioConfig = copy(
    showDate = false,
    showSeconds = false,
    tagline = "",
    offsetX = 0f,
    offsetY = 0f,
    alignment = 0,
    scale = scale.coerceIn(0.75f, 1.15f),
)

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

/** Two buttons that belong together. Give one of them [PanelButton]'s loud colors. */
@Composable
internal fun PanelButtons(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

/** @param first whether it is the left one of the two: the outer corners are the round ones */
@Composable
internal fun RowScope.PanelButton(text: String, first: Boolean, loud: Boolean, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    val animate = LocalAnimationsEnabled.current
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val spring = expressiveSpring<Dp>(animate, Spring.DampingRatioMediumBouncy)
    val outer by animateDpAsState(if (pressed) 14.dp else 30.dp, spring, label = "button_outer")
    val inner by animateDpAsState(if (pressed) 18.dp else 12.dp, spring, label = "button_inner")
    val start = (if (first) outer else inner).coerceAtLeast(0.dp)
    val end = (if (first) inner else outer).coerceAtLeast(0.dp)
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end))
            .background(if (loud) colors.primary else rememberGrounds().row)
            .clickable(source, ripple(), role = Role.Button) {
                haptic(Haptic.CLICK)
                onClick()
            }
            .defaultMinSize(minHeight = 60.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = if (loud) colors.onPrimary else colors.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun ButtonText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        textAlign = TextAlign.Center,
        maxLines = 2,
    )
}

/** A button on the photo: a round one gets less round while it is pressed. */
@Composable
internal fun PhotoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = OVER_PHOTO,
    content: Color = Color.White,
    rest: Dp = 24.dp,
    side: Dp = 18.dp,
    body: @Composable () -> Unit,
) {
    val haptic = rememberHaptic()
    val animate = LocalAnimationsEnabled.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 12.dp else rest,
        animationSpec = expressiveSpring(animate, Spring.DampingRatioMediumBouncy),
        label = "photo_button",
    )
    Surface(
        onClick = {
            haptic(Haptic.CLICK)
            onClick()
        },
        interactionSource = source,
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        contentColor = content,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
    ) {
        Box(
            Modifier.padding(horizontal = side, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) { body() }
    }
}

/** Shade below the status bar, as much as [topShade] says: its icons are white on every photo. */
@Composable
internal fun TopShade(amount: Float, modifier: Modifier = Modifier) {
    if (amount <= 0f) return
    val bar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val black = Color.Black.copy(alpha = amount)
    Box(
        modifier
            .fillMaxWidth()
            .height(bar * 2)
            .background(Brush.verticalGradient(0f to black, 0.5f to black, 1f to Color.Transparent)),
    )
}

/** A round button on the photo with only an icon; [name] is what a screen reader says. */
@Composable
internal fun PhotoIconButton(icon: ImageVector, name: String, onClick: () -> Unit) {
    PhotoButton(onClick, Modifier.size(48.dp), side = 0.dp) { Icon(icon, contentDescription = name) }
}

/** Says on the photo that the subject is being looked for. */
@Composable
internal fun FindingSubject(modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(24.dp), color = OVER_PHOTO, contentColor = Color.White, modifier = modifier) {
        Row(
            Modifier.defaultMinSize(minHeight = 48.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
            Text(
                stringResource(R.string.ls_finding_subject),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
