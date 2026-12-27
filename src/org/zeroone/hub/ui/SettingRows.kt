/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.zeroone.hub.R
import org.zeroone.support.expressive.ExpressiveSwitch
import org.zeroone.support.expressive.FieldStatement
import org.zeroone.support.expressive.LocalZeroOneToast
import org.zeroone.support.expressive.RowBadge
import org.zeroone.support.expressive.Section
import org.zeroone.support.expressive.ZeroOneChip
import org.zeroone.support.expressive.ZeroOneChips
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.ZeroOneSegments
import org.zeroone.support.expressive.ZeroOneSlider
import org.zeroone.support.expressive.ZeroOneSwitchRow
import org.zeroone.support.expressive.rememberUndoable
import org.zeroone.support.expressive.rowSummaryStyle

/*
 * The rows of the Hub's pages. They show what a setting is set to, and every change can be taken
 * back from the toast above the bottom edge.
 */

/** A group of rows under its name, each on its own ground. */
@Composable
fun HubGroup(
    title: String?,
    modifier: Modifier = Modifier,
    note: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Section(title = title, modifier = modifier, note = note, trailing = trailing, content = content)

/** What the toast says about a switch, such as "Ad blocking: On". */
@Composable
internal fun switchText(title: String, on: Boolean): String =
    title + ": " + stringResource(if (on) R.string.state_on else R.string.state_off)

/**
 * Opens a page or runs something; [value] is the current state, on the right. A row that opens more
 * rows under it passes whether they are shown as [expanded].
 */
@Composable
fun HubValueRow(
    title: String,
    value: String? = null,
    icon: ImageVector? = null,
    summary: String? = null,
    enabled: Boolean = true,
    chevron: Boolean = true,
    expanded: Boolean? = null,
    onClick: () -> Unit,
) {
    val arrow = when {
        !chevron -> null
        expanded == true -> Icons.Rounded.KeyboardArrowUp
        expanded == false -> Icons.Rounded.KeyboardArrowDown
        else -> Icons.AutoMirrored.Rounded.KeyboardArrowRight
    }
    ZeroOneRow(
        title = title,
        summary = summary,
        icon = icon,
        value = value,
        enabled = enabled,
        chevron = arrow,
        onClick = onClick,
    )
}

@Composable
fun HubToggleRow(
    title: String,
    checked: Boolean,
    icon: ImageVector? = null,
    summary: String? = null,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    ZeroOneSwitchRow(
        title = title,
        checked = checked,
        onCheckedChange = rememberUndoable(checked, { switchText(title, it) }, onChange),
        summary = summary,
        icon = icon,
        enabled = enabled,
    )
}

/** One of two to four choices, side by side. */
@Composable
fun <T> HubSegmented(
    options: List<Pair<T, String>>,
    selected: T,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
) = ZeroOneSegments(options, selected, modifier, enabled, onSelect = onSelect)

@Composable
fun HubChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) = ZeroOneChip(label, selected, enabled = enabled, icon = icon, onClick = onClick)

/** One of many choices, as chips that wrap. */
@Composable
fun <T> HubChips(
    options: List<Pair<T, String>>,
    selected: T,
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
) = ZeroOneChips(options, selected, enabled = enabled, onSelect = onSelect)

/** A titled choice: segments for up to four options, wrapping chips for more. */
@Composable
fun <T> HubChoiceRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    icon: ImageVector? = null,
    summary: String? = null,
    enabled: Boolean = true,
    chips: Boolean = options.size > 4,
    onSelect: (T) -> Unit,
) {
    val pick = rememberUndoable(
        value = selected,
        text = { value ->
            val name = options.firstOrNull { it.first == value }?.second
            if (name.isNullOrBlank()) title else "$title: $name"
        },
        set = onSelect,
    )
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.alpha(if (enabled) 1f else 0.45f),
        ) {
            if (icon != null) RowBadge(icon)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (!summary.isNullOrBlank()) {
                    Text(summary, style = rowSummaryStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (chips) {
            HubChips(options, selected, enabled, pick)
        } else {
            HubSegmented(options, selected, enabled = enabled, onSelect = pick)
        }
    }
}

/** A slider with its value in words on the right of the title. */
@Composable
fun HubSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    enabled: Boolean = true,
    summary: String? = null,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    onFinished: (() -> Unit)? = null,
    onChange: (Float) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val toast = LocalZeroOneToast.current
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onFinished)
    val said by rememberUpdatedState("$title: $valueText")
    // Where the thumb was before it was dragged; NaN while nobody drags it
    var before by remember { mutableFloatStateOf(Float.NaN) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (icon != null) RowBadge(icon)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (!summary.isNullOrBlank()) {
                    Text(summary, style = rowSummaryStyle(), color = colors.onSurfaceVariant)
                }
            }
            Text(valueText, style = MaterialTheme.typography.titleSmall, color = colors.primary)
            trailing?.invoke()
        }
        ZeroOneSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = {
                if (before.isNaN()) before = value
                onChange(it)
            },
            onValueChangeFinished = {
                val old = before
                before = Float.NaN
                onFinished?.invoke()
                if (!old.isNaN() && old != value) {
                    toast?.show(said) {
                        change(old)
                        finish?.invoke()
                    }
                }
            },
            valueRange = range,
            steps = steps,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

/** A row of chips that scrolls sideways, for filters. */
@Composable
fun <T> HubFilterChips(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) -> HubChip(label, value == selected) { onSelect(value) } }
    }
}

/** A plain sentence inside a group. */
@Composable
fun HubNoteRow(text: String) {
    Text(
        text = text,
        style = rowSummaryStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

/** The main switch of a page, on its field: what is on, what that means, and the switch itself. */
@Composable
fun HubFieldSwitch(title: String, text: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptic = rememberHaptic()
    FieldStatement(title = title, text = text) {
        ExpressiveSwitch(
            checked = checked,
            onCheckedChange = {
                haptic(if (it) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                onChange(it)
            },
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}
