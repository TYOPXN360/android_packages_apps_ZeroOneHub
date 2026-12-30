/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.zeroone.hub.R
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.HubValueRow
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalFieldTone
import org.zeroone.support.expressive.NAV_BAR_ROOM
import org.zeroone.support.expressive.NavPlace
import org.zeroone.support.expressive.ZeroOneNavBar
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic

/** The tab of the first page that is open at first. */
internal val FIRST_TAB: String = SUBJECT_TABS.first().id

/**
 * The Hub's first page: a search over everything, then what the Hub is about in one list.
 *
 * @param tab the only group to show, when [HomeBar] is below the page; null shows all of them
 */
@Composable
fun HomeScreen(
    onOpen: (String) -> Unit,
    onSearch: () -> Unit,
    onBack: (() -> Unit)?,
    tab: String? = null,
    onTab: (String) -> Unit = {},
) {
    BackHandler(enabled = tab != null && tab != FIRST_TAB) { onTab(FIRST_TAB) }
    // Each tab starts at its top
    key(tab) { SubjectList(tab, onOpen, onSearch, onBack) }
}

/** The bar with the groups of subjects. */
@Composable
fun HomeBar(tab: String, onTab: (String) -> Unit) {
    ZeroOneNavBar(
        places = SUBJECT_TABS.map { NavPlace(it.id, stringResource(it.tab), it.icon) },
        selected = tab,
        onSelect = onTab,
    )
}

@Composable
private fun SubjectList(tab: String?, onOpen: (String) -> Unit, onSearch: () -> Unit, onBack: (() -> Unit)?) {
    HubPage(
        title = stringResource(R.string.hub_app_name),
        onBack = onBack,
        hero = { SearchRow(onSearch) },
        bottomContentPadding = if (tab == null) 28.dp else NAV_BAR_ROOM,
    ) {
        SUBJECT_GROUPS.filter { tab == null || it.id == tab }.forEach { group ->
            item(key = group.title) {
                HubGroup(stringResource(group.title)) {
                    group.subjects.forEach { subject ->
                        CompositionLocalProvider(LocalFieldTone provides subject.tone) {
                            HubValueRow(
                                title = stringResource(subject.title),
                                summary = stringResource(subject.text),
                                icon = subject.icon,
                                chevron = false,
                            ) { onOpen(Routes.subject(subject)) }
                        }
                    }
                }
            }
        }
    }
}

/** Looks like the field of the search page that it opens. */
@Composable
private fun SearchRow(onClick: () -> Unit) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(rememberGrounds().row)
            .clickable(role = Role.Button) {
                haptic(Haptic.CLICK)
                onClick()
            }
            .heightIn(min = 58.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = stringResource(R.string.search_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
        )
    }
}
