/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.zeroone.hub.R
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.hub.ui.ZeroOneHubTheme
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalAnimationsEnabled
import org.zeroone.support.expressive.LocalZeroOneToast
import org.zeroone.support.expressive.NAV_BAR_ROOM
import org.zeroone.support.expressive.NavPlace
import org.zeroone.support.expressive.ZeroOneNavBar
import org.zeroone.support.expressive.ZeroOneToastHost
import org.zeroone.support.expressive.ZeroOneToastState
import org.zeroone.support.expressive.expressiveSpring
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic

/** What the editor can change. Every setting is under exactly one of these. */
internal enum class StudioTool(@StringRes val label: Int, val icon: ImageVector) {
    CLOCK(R.string.ls_tool_clock, Icons.Rounded.Schedule),
    COLOR(R.string.ls_color, Icons.Rounded.Palette),
    DEPTH(R.string.ls_depth, Icons.Rounded.Layers),
    PHOTO(R.string.ls_tool_photo, Icons.Rounded.Image),
    DETAILS(R.string.ls_tool_details, Icons.AutoMirrored.Rounded.Notes),
}

/** What the lock screen is shown as while it is edited. */
internal enum class StudioView(@StringRes val label: Int) {
    LOCK(R.string.ls_view_lock),
    NOTIFICATION(R.string.ls_preview_notification),
    ALWAYS_ON(R.string.ls_view_always_on),
}

/** Buttons that lie on a photo of any color. */
private val OVER_PHOTO = Color(0xCC10131E)

/** Room above the bar with the tools, for what stands on it. */
private val TOOLS_ROOM = 92.dp

/** The editor is dark in both themes, like the photo and the clock it is about. */
@Composable
internal fun StudioDark(content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    val night = remember(configuration) {
        Configuration(configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }
    }
    CompositionLocalProvider(LocalConfiguration provides night) { ZeroOneHubTheme(content) }
}

/**
 * The lock screen over the whole display. The clock is dragged and pinched right on it; the tools
 * at the bottom open a panel over its lower half, so the clock stays in view.
 *
 * @param covered how much of the clock the subject hides, in percent, when that is too much
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LockStudioEditor(
    config: LockStudioConfig,
    wallpaper: ImageBitmap?,
    subject: ImageBitmap?,
    tilt: () -> Offset,
    drag: LockStudioClockDrag,
    tool: StudioTool?,
    onTool: (StudioTool?) -> Unit,
    view: StudioView,
    onView: (StudioView) -> Unit,
    covered: Int?,
    onFit: () -> Unit,
    busy: Boolean,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onCancel: () -> Unit,
    onMore: () -> Unit,
    onDone: () -> Unit,
    onPlaced: (x: Float, y: Float, scale: Float) -> Unit,
    onCentered: () -> Unit,
    onRecenter: () -> Unit,
    toast: ZeroOneToastState,
    panel: @Composable (StudioTool) -> Unit,
) = StudioDark {
    val haptic = rememberHaptic()
    val grounds = rememberGrounds()
    val density = LocalDensity.current.density
    val shown = remember(config) { config.effective() }
    val typing = WindowInsets.isImeVisible
    val clockHint = stringResource(R.string.ls_clock_hint)
    // The panel keeps what it showed while it slides away
    val last = remember { arrayOf(StudioTool.CLOCK) }
    val open = tool ?: last[0]
    last[0] = open

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        LockStudioPreviewCanvas(
            config = shown,
            wallpaper = wallpaper,
            subjectCutout = subject,
            aodPreview = view == StudioView.ALWAYS_ON,
            notifPreview = view == StudioView.NOTIFICATION,
            tilt = tilt,
            drag = drag,
            onClockPlaced = onPlaced,
            onClockCentered = onCentered,
            onDoubleTapReset = onRecenter,
            onTapAt = { x, y, w, h ->
                if (tool != null) {
                    onTool(null)
                } else if (lockStudioClockBox(shown, w, h, density).contains(x, y)) {
                    haptic(Haptic.CLICK)
                    onTool(StudioTool.CLOCK)
                }
            },
            modifier = Modifier.fillMaxSize().semantics {
                contentDescription = clockHint
                onClick {
                    onTool(StudioTool.CLOCK)
                    true
                }
            },
        )

        // Shows that the clock can be touched
        if (tool == null && view == StudioView.LOCK) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { drag.run { applyDrag() } }) {
                val box = lockStudioClockBox(shown, size.width, size.height, density)
                val pad = 10.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.55f),
                    topLeft = Offset(box.left - pad, box.top - pad),
                    size = Size(box.width() + pad * 2, box.height() + pad * 2),
                    cornerRadius = CornerRadius(24.dp.toPx()),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 6.dp.toPx())),
                    ),
                )
            }
        }

        Column(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PhotoButton(onCancel) { ButtonText(stringResource(R.string.ls_cancel)) }
                Spacer(Modifier.weight(1f))
                if (canUndo) {
                    PhotoButton(onUndo, Modifier.size(48.dp), side = 0.dp) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.ls_undo))
                    }
                }
                PhotoButton(onMore, Modifier.size(48.dp), side = 0.dp) {
                    Icon(Icons.Rounded.MoreVert, stringResource(R.string.ls_more))
                }
                PhotoButton(
                    onClick = onDone,
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary,
                ) { ButtonText(stringResource(R.string.ls_done)) }
            }
            if (busy) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = OVER_PHOTO,
                    contentColor = Color.White,
                    modifier = Modifier.padding(top = 10.dp),
                ) {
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
            } else if (covered != null && tool == null && view == StudioView.LOCK) {
                PhotoButton(
                    onClick = onFit,
                    modifier = Modifier.padding(top = 10.dp),
                    container = Color(0xFFFFD493),
                    content = Color(0xFF3A2400),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, contentDescription = null, Modifier.size(20.dp))
                        ButtonText(stringResource(R.string.ls_cover_bad_fix, covered))
                    }
                }
            }
        }

        val half = maxHeight * 0.52f
        AnimatedVisibility(
            visible = tool != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            key(open) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .imePadding()
                        // Above a keyboard there is room for the field that is typed in, and the clock
                        .height(if (typing) 200.dp else half)
                        .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                        .background(grounds.page),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .widthIn(max = 640.dp)
                            .padding(start = 12.dp, end = 12.dp, top = 10.dp)
                            .then(if (typing) Modifier else Modifier.navigationBarsPadding())
                            .padding(bottom = if (typing) 16.dp else NAV_BAR_ROOM),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // The button at the top takes changes back here, not a message after each one
                        CompositionLocalProvider(LocalZeroOneToast provides null) { panel(open) }
                    }
                }
            }
        }

        if (!typing) {
            ZeroOneNavBar(
                places = StudioTool.entries.map { NavPlace(it.name, stringResource(it.label), it.icon) },
                selected = tool?.name,
                onSelect = { name -> onTool(StudioTool.valueOf(name).takeIf { it != tool }) },
                fade = tool != null,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = TOOLS_ROOM),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ZeroOneToastHost(toast)
            if (tool == null) ViewChoice(view, onView)
        }
    }
}

@Composable
private fun ViewChoice(view: StudioView, onView: (StudioView) -> Unit) {
    Row(
        Modifier.widthIn(max = 520.dp).fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StudioView.entries.forEach { choice ->
            val on = choice == view
            PhotoButton(
                onClick = { onView(choice) },
                modifier = Modifier.weight(1f).semantics {
                    role = Role.RadioButton
                    selected = on
                },
                container = if (on) Color.White else OVER_PHOTO,
                content = if (on) Color(0xFF1A1B20) else Color.White,
                rest = if (on) 24.dp else 12.dp,
                side = 6.dp,
            ) { ButtonText(stringResource(choice.label)) }
        }
    }
}

@Composable
private fun ButtonText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        textAlign = TextAlign.Center,
        maxLines = 2,
    )
}

/** A button on the photo: a round one gets less round while it is pressed. */
@Composable
private fun PhotoButton(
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
