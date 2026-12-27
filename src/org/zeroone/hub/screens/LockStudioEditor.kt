/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.zeroone.hub.R
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalAnimationsEnabled
import org.zeroone.support.expressive.LocalZeroOneToast
import org.zeroone.support.expressive.ZeroOneToastHost
import org.zeroone.support.expressive.ZeroOneToastState
import org.zeroone.support.expressive.expressiveSpring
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

/** As high as the highest of the usual controls, so that the panel does not jump between them. */
private val CONTROL_HEIGHT = 148.dp

/**
 * The lock screen over the whole display. The clock is dragged and pinched right on it; the panel
 * at the bottom shows one control at a time. A tap beside the clock takes everything else away.
 *
 * @param part the open one of [parts], the controls of [tool]
 * @param whole nothing but the lock screen, and the choice what it is shown as
 * @param covered how much of the clock the subject hides, in percent, when that is too much
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LockStudioEditor(
    config: LockStudioConfig,
    wallpaper: ImageBitmap?,
    subject: ImageBitmap?,
    shade: Float,
    tilt: () -> Offset,
    drag: LockStudioClockDrag,
    tool: StudioTool,
    onTool: (StudioTool) -> Unit,
    parts: List<StudioPart>,
    part: StudioPart,
    onPart: (StudioPart) -> Unit,
    view: StudioView,
    onView: (StudioView) -> Unit,
    whole: Boolean,
    onWhole: (Boolean) -> Unit,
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
) {
    val haptic = rememberHaptic()
    val density = LocalDensity.current.density
    val shown = remember(config) { config.effective() }
    val typing = WindowInsets.isImeVisible
    val clockHint = stringResource(R.string.ls_clock_hint)
    fun openClock() {
        onWhole(false)
        onTool(StudioTool.CLOCK)
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val most = maxHeight * 0.72f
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
                if (lockStudioClockBox(shown, w, h, density).contains(x, y)) {
                    haptic(Haptic.CLICK)
                    openClock()
                } else {
                    onWhole(!whole)
                }
            },
            corner = 0.dp,
            modifier = Modifier.fillMaxSize().semantics {
                contentDescription = clockHint
                onClick {
                    openClock()
                    true
                }
            },
        )

        // Shows that the clock can be touched
        if (!whole && tool == StudioTool.CLOCK && view == StudioView.LOCK) {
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

        TopShade(shade)

        AnimatedVisibility(
            rememberEntering(!whole),
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Column(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Five buttons only fit beside each other when their words are short
                val narrow = this@BoxWithConstraints.maxWidth < 380.dp || LocalDensity.current.fontScale > 1.15f
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (narrow) {
                        PhotoIconButton(Icons.Rounded.Close, stringResource(R.string.ls_cancel), onCancel)
                    } else {
                        PhotoButton(onCancel) { ButtonText(stringResource(R.string.ls_cancel)) }
                    }
                    Spacer(Modifier.weight(1f))
                    if (canUndo) PhotoIconButton(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.ls_undo), onUndo)
                    PhotoIconButton(Icons.Rounded.Visibility, stringResource(R.string.ls_see_all)) { onWhole(true) }
                    PhotoIconButton(Icons.Rounded.MoreVert, stringResource(R.string.ls_more), onMore)
                    PhotoButton(
                        onClick = onDone,
                        container = MaterialTheme.colorScheme.primary,
                        content = MaterialTheme.colorScheme.onPrimary,
                    ) { ButtonText(stringResource(R.string.ls_done)) }
                }
                if (busy) {
                    FindingSubject(Modifier.padding(top = 10.dp))
                } else if (covered != null && view == StudioView.LOCK) {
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
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ZeroOneToastHost(toast, Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            AnimatedVisibility(
                rememberEntering(!whole),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                StudioPanel(most) {
                    // The button at the top takes changes back here, not a message after each one
                    CompositionLocalProvider(LocalZeroOneToast provides null) {
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = if (typing) 0.dp else CONTROL_HEIGHT),
                            contentAlignment = Alignment.Center,
                        ) { key(tool, part.label) { part.content() } }
                    }
                    // Above a keyboard there is room for the field that is typed in, and the clock
                    if (!typing) {
                        Spacer(Modifier.height(4.dp))
                        StudioTabs(
                            options = parts.map { it.label to stringResource(it.label) },
                            selected = part.label,
                        ) { label -> parts.firstOrNull { it.label == label }?.let(onPart) }
                        Spacer(Modifier.height(4.dp))
                        Tools(tool, onTool)
                    }
                }
            }
            AnimatedVisibility(whole, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 12.dp)) {
                    ViewChoice(view, onView)
                }
            }
        }
    }
}

/** What there is to change, always with its name: an icon alone would have to be learned. */
@Composable
private fun Tools(tool: StudioTool, onTool: (StudioTool) -> Unit) {
    val haptic = rememberHaptic()
    val animate = LocalAnimationsEnabled.current
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        StudioTool.entries.forEach { choice ->
            val on = choice == tool
            val pill by animateColorAsState(
                if (on) colors.primary else colors.primary.copy(alpha = 0f), expressiveSpring(animate), label = "tool_pill",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .selectable(on, role = Role.Tab) {
                        haptic(Haptic.CLICK)
                        onTool(choice)
                    }
                    .defaultMinSize(minHeight = 64.dp)
                    .padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
            ) {
                Box(
                    Modifier.size(58.dp, 32.dp).background(pill, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        choice.icon,
                        contentDescription = null,
                        tint = if (on) colors.onPrimary else colors.onSurfaceVariant,
                        modifier = Modifier.size(23.dp),
                    )
                }
                // Long names and large text get smaller instead of losing their end
                Text(
                    stringResource(choice.label),
                    color = if (on) colors.onSurface else colors.onSurfaceVariant,
                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.sp, stepSize = 0.5.sp),
                    fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
