/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.zeroone.hub.R
import org.zeroone.support.expressive.LocalAnimationsEnabled
import org.zeroone.support.expressive.LocalSegments
import org.zeroone.support.expressive.Section
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.ZeroOneBarButton
import org.zeroone.support.expressive.ZeroOnePage
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.expressiveSpring
import org.zeroone.support.expressive.expressiveSquish
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberUndoable
import org.zeroone.support.expressive.rowSummaryStyle

// --- Re-exported feedback primitives from ZeroOneExpressiveUI --------------------------------

object Haptic {
    const val CLICK = org.zeroone.support.expressive.Haptic.CLICK
    const val TOGGLE_ON = org.zeroone.support.expressive.Haptic.TOGGLE_ON
    const val TOGGLE_OFF = org.zeroone.support.expressive.Haptic.TOGGLE_OFF
}

@Composable
fun rememberHaptic(): (Int) -> Unit = org.zeroone.support.expressive.rememberHaptic()

fun Modifier.squishable(enabled: Boolean = true, scaleDown: Float = 0.96f): Modifier =
    expressiveSquish(enabled = enabled, scaleDown = scaleDown)

// --- Page chrome -----------------------------------------------------------------------------

/** A round button of the bar above a page. */
@Composable
fun HubTopBarCircleButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = ZeroOneBarButton(icon, contentDescription, modifier, onClick = onClick)

/**
 * A page of the Hub: the bar with the way back, the field with what matters most on this page, then
 * groups of rows. [hero] is what the field shows; without it, [subtitle].
 */
@Composable
fun HubPage(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    hero: (@Composable ColumnScope.() -> Unit)? = null,
    heroFlush: Boolean = false,
    bottomContentPadding: Dp = 28.dp,
    listState: LazyListState = rememberLazyListState(),
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) = ZeroOnePage(
    title = title,
    onBack = onBack,
    backLabel = stringResource(R.string.navigate_up),
    subtitle = subtitle,
    hero = hero,
    heroFlush = heroFlush,
    bottomPadding = bottomContentPadding,
    listState = listState,
    actions = actions,
    content = content,
)

// --- Groups and rows (shared by feature sub-pages) --------------------------------------------

/** A group of rows, each child on its own ground. [panel] puts all children on one instead. */
@Composable
fun SettingsCard(
    title: String?,
    @Suppress("UNUSED_PARAMETER") icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    panel: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!panel) {
        Section(title = title, modifier = modifier, trailing = trailing, content = content)
        return
    }
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank() || trailing != null) SectionTitle(title.orEmpty(), trailing = trailing)
        HubPanel(content = content)
    }
}

@Composable
fun NavRow(
    icon: ImageVector?,
    title: String,
    summary: String?,
    badge: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = ZeroOneRow(
    title = title,
    summary = summary,
    icon = icon,
    value = badge,
    enabled = enabled,
    onClick = onClick,
)

@Composable
fun Pill(
    text: String,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Surface(shape = CircleShape, color = container) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun SettingSwitch(
    title: String,
    subtitle: String?,
    checked: Boolean,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) = HubToggleRow(
    title = title,
    checked = checked,
    icon = icon,
    summary = subtitle,
    enabled = enabled,
    onChange = onCheckedChange,
)

data class ChoiceItem<T>(
    val value: T,
    val title: String,
    val summary: String? = null,
    val icon: ImageVector? = null,
)

/** The chosen item says so with its color, its shape and a check mark, never with color alone. */
@Composable
fun <T> ChoiceList(
    choices: List<ChoiceItem<T>>,
    selected: T,
    enabled: (T) -> Boolean = { true },
    onSelect: (T) -> Unit,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val animationsEnabled = LocalAnimationsEnabled.current
    val pick = rememberUndoable(
        value = selected,
        text = { value -> choices.firstOrNull { it.value == value }?.title.orEmpty() },
        set = onSelect,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(if (LocalSegments.current != null) 6.dp else 0.dp)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        choices.forEach { choice ->
            val isSelected = choice.value == selected
            val can = enabled(choice.value)
            val container by animateColorAsState(
                targetValue = if (isSelected) colors.primary else colors.primary.copy(alpha = 0f),
                animationSpec = expressiveSpring(animationsEnabled),
                label = "choice_bg",
            )
            val ink = if (isSelected) colors.onPrimary else colors.onSurface
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (can) 1f else 0.45f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(container)
                    .selectable(selected = isSelected, enabled = can, role = Role.RadioButton) {
                        if (!isSelected) {
                            haptic(Haptic.CLICK)
                            pick(choice.value)
                        }
                    }
                    .defaultMinSize(minHeight = 54.dp)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (choice.icon != null) {
                    Icon(
                        choice.icon,
                        contentDescription = null,
                        tint = if (isSelected) ink else colors.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(choice.title, style = MaterialTheme.typography.titleMedium, color = ink)
                    if (!choice.summary.isNullOrEmpty()) {
                        Text(
                            choice.summary,
                            style = rowSummaryStyle(),
                            color = if (isSelected) ink.copy(alpha = 0.86f) else colors.onSurfaceVariant,
                        )
                    }
                }
                if (isSelected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
fun <T> ChoiceGrid(choices: List<ChoiceItem<T>>, selected: T, onSelect: (T) -> Unit) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val well = rememberGrounds().well
    val animationsEnabled = LocalAnimationsEnabled.current
    val pick = rememberUndoable(
        value = selected,
        text = { value -> choices.firstOrNull { it.value == value }?.title.orEmpty() },
        set = onSelect,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(if (LocalSegments.current != null) 12.dp else 0.dp)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        choices.chunked(2).forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEach { choice ->
                    val isSelected = choice.value == selected
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) colors.primary else well,
                        animationSpec = expressiveSpring(animationsEnabled),
                        label = "grid_bg",
                    )
                    val corner by animateDpAsState(
                        targetValue = if (isSelected) 28.dp else 12.dp,
                        animationSpec = expressiveSpring(animationsEnabled),
                        label = "grid_corner",
                    )
                    val ink = if (isSelected) colors.onPrimary else colors.onSurface
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
                            .background(bg)
                            .selectable(selected = isSelected, role = Role.RadioButton) {
                                if (!isSelected) {
                                    haptic(Haptic.CLICK)
                                    pick(choice.value)
                                }
                            }
                            .defaultMinSize(minHeight = 84.dp)
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    ) {
                        if (choice.icon != null) {
                            Icon(choice.icon, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
                        }
                        Text(
                            choice.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = ink,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** A fact: what it is called and what it is. */
@Composable
fun InfoRow(label: String, value: String, mono: Boolean = false) {
    val inRows = LocalSegments.current != null
    Column(Modifier.fillMaxWidth().padding(horizontal = if (inRows) 16.dp else 4.dp, vertical = if (inRows) 11.dp else 6.dp)) {
        Text(label, style = rowSummaryStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = if (mono) {
                MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            } else {
                MaterialTheme.typography.titleMedium
            },
        )
    }
}

/** Something to know before going on. */
@Composable
fun InfoBannerCard(summary: String, title: String? = null, icon: ImageVector = Icons.Rounded.Info) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(colors.secondaryContainer)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSecondaryContainer)
            }
            Text(summary, style = rowSummaryStyle(), color = colors.onSecondaryContainer)
        }
    }
}

@Composable
fun GroupTitle(text: String) = SectionTitle(text)
