/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.zeroone.hub.R
import org.zeroone.hub.screens.Routes
import org.zeroone.support.expressive.FieldTone
import org.zeroone.support.expressive.LocalField
import org.zeroone.support.expressive.LocalFieldTone
import org.zeroone.support.expressive.NavPlace
import org.zeroone.support.expressive.SectionNote
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.SegmentedColumn
import org.zeroone.support.expressive.ZeroOneNavBar
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.rememberFieldColors
import org.zeroone.support.expressive.rememberGrounds

/** The colors the Hub's own drawings use: the grounds of a page and what lies on its field. */
@Immutable
data class HubSerenePalette(
    val isDark: Boolean,
    val canvas: Color,
    val card: Color,
    val well: Color,
    val wellElevated: Color,
    val heroOnContent: Color,
    val heroPillBg: Color,
    val heroCardBg: Color,
    val heroCardSelectedBg: Color,
    val tonalActive: Color,
    val okDot: Color,
)

@Composable
fun rememberHubSerenePalette(): HubSerenePalette {
    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val grounds = rememberGrounds()
    val field = rememberFieldColors(LocalFieldTone.current)
    val active = rememberFieldColors(FieldTone.PRIMARY).container
    return remember(scheme, dark, grounds, field, active) {
        HubSerenePalette(
            isDark = dark,
            canvas = grounds.page,
            card = grounds.row,
            well = grounds.well,
            wellElevated = scheme.surfaceContainerHighest,
            heroOnContent = field.content,
            heroPillBg = field.content.copy(alpha = 0.10f),
            heroCardBg = field.content.copy(alpha = 0.08f),
            heroCardSelectedBg = field.content.copy(alpha = 0.20f),
            tonalActive = if (dark) lerp(active, grounds.row, 0.35f) else active,
            okDot = if (dark) Color(0xFF6EE7A0) else Color(0xFF15803D),
        )
    }
}

/** What a page shows on its field; anywhere else it brings a field of its own. */
@Composable
fun HubSilkHeroCard(
    serene: HubSerenePalette,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalField.current != null) {
        Column(modifier = modifier.fillMaxWidth(), content = content)
        return
    }
    val field = rememberFieldColors(LocalFieldTone.current)
    CompositionLocalProvider(LocalContentColor provides serene.heroOnContent) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(field.container)
                .padding(20.dp),
            content = content,
        )
    }
}

/** A small label on the field. */
@Composable
fun HubGlassChip(
    serene: HubSerenePalette,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = serene.heroPillBg,
        contentColor = serene.heroOnContent,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}

/** Free content on one ground, for what is not a row: graphs, text, buttons. */
@Composable
fun HubPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(rememberGrounds().row)
                .padding(16.dp),
            content = content,
        )
    }
}

/**
 * A named part of a page. With [rows], every child is a row on its own ground; without, the
 * children share one [HubPanel]. [note] explains the part, under its name.
 */
@Composable
fun HubSereneSectionCard(
    title: String,
    @Suppress("UNUSED_PARAMETER") icon: ImageVector,
    @Suppress("UNUSED_PARAMETER") serene: HubSerenePalette,
    modifier: Modifier = Modifier,
    badge: String? = null,
    note: String? = null,
    rows: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle(
            text = title,
            trailing = {
                if (!badge.isNullOrBlank()) Pill(badge)
                trailing?.invoke()
            },
        )
        if (!note.isNullOrBlank()) SectionNote(note, Modifier.padding(bottom = 4.dp))
        if (rows) SegmentedColumn(content = content) else HubPanel(content = content)
    }
}

/** Opens a page, or only shows something when there is no [onClick]. */
@Composable
fun HubSereneWellRow(
    title: String,
    summary: String?,
    icon: ImageVector?,
    @Suppress("UNUSED_PARAMETER") serene: HubSerenePalette,
    onClick: (() -> Unit)? = null,
    countBadge: String? = null,
    trailingValue: String? = null,
    showChevron: Boolean = onClick != null,
    monoSummary: Boolean = false,
) {
    if (showChevron) {
        ZeroOneRow(
            title = title,
            summary = summary,
            icon = icon,
            value = trailingValue ?: countBadge,
            mono = monoSummary,
            onClick = onClick,
        )
    } else {
        ZeroOneRow(
            title = title,
            summary = summary,
            icon = icon,
            value = trailingValue ?: countBadge,
            mono = monoSummary,
            chevron = null,
            onClick = onClick,
        )
    }
}

/** The four places of the Hub. */
@Composable
fun HubFloatingCapsuleDock(
    currentRoute: String?,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ZeroOneNavBar(
        places = listOf(
            NavPlace(Routes.HOME, stringResource(R.string.hub_dock_home), Icons.Rounded.Home),
            NavPlace(Routes.CAT_INTERFACE, stringResource(R.string.hub_dock_look), Icons.Rounded.Palette),
            NavPlace(Routes.CAT_PRIVACY, stringResource(R.string.hub_dock_privacy), Icons.Rounded.Lock),
            NavPlace(Routes.CAT_SYSTEM, stringResource(R.string.hub_dock_system), Icons.Rounded.Tune),
        ),
        selected = currentRoute,
        onSelect = onSelectRoute,
        modifier = modifier,
    )
}
