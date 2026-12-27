/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.zeroone.support.expressive.FieldTone
import org.zeroone.support.expressive.LocalFieldTone
import org.zeroone.support.expressive.ZeroOneExpressiveTheme

/** The Hub wears the tertiary color, so it is never mistaken for Settings around it. */
@Composable
fun ZeroOneHubTheme(content: @Composable () -> Unit) {
    ZeroOneExpressiveTheme {
        CompositionLocalProvider(LocalFieldTone provides FieldTone.TERTIARY, content = content)
    }
}
