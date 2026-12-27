/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.data

import android.content.ContentResolver
import android.provider.Settings
import lineageos.providers.LineageSettings

/** When a slider of quick settings is shown. The ids are the values of the settings. */
enum class SliderShown(val id: Int) {
    HIDDEN(0),
    OPEN(1),

    /** In the small panel above the notifications too. */
    ALWAYS(2),
}

/** The brightness and the volume slider of quick settings: when they are shown and how thick. */
data class QsSliders(
    val brightness: SliderShown = SliderShown.OPEN,
    val volume: SliderShown = SliderShown.OPEN,
    /** 0 normal, 1 thin, 2 thick. */
    val thickness: Int = 0,
) {
    /** How thick [style] draws them. The ones that line up with the tiles are always the same. */
    fun scale(style: Int): Float =
        when {
            style in LINED_UP -> 1f
            thickness == 1 -> if (style == 0) 0.7f else 0.8f
            thickness == 2 -> if (style == 0) 1.3f else 1.2f
            else -> 1f
        }

    fun write(cr: ContentResolver, before: QsSliders) {
        runCatching {
            if (brightness != before.brightness) {
                LineageSettings.Secure.putInt(cr, LineageSettings.Secure.QS_SHOW_BRIGHTNESS_SLIDER, brightness.id)
            }
            if (volume != before.volume) {
                LineageSettings.Secure.putInt(cr, LineageSettings.Secure.QS_SHOW_VOLUME_SLIDER, volume.id)
            }
            if (thickness != before.thickness) {
                Settings.System.putInt(cr, Settings.System.QS_SLIDER_THICKNESS, thickness)
            }
        }
    }

    companion object {
        /** OxygenOS, HyperOS, OriginOS, Liquid Acrylic, Blocks, Nothing Stack and HyperOS Stack. */
        val LINED_UP = setOf(1, 3, 5, 11, 12, 14, 15)

        fun read(cr: ContentResolver): QsSliders {
            fun shown(key: String): SliderShown {
                val id = runCatching { LineageSettings.Secure.getInt(cr, key, SliderShown.OPEN.id) }
                    .getOrDefault(SliderShown.OPEN.id)
                return SliderShown.entries.firstOrNull { it.id == id } ?: SliderShown.OPEN
            }
            return QsSliders(
                brightness = shown(LineageSettings.Secure.QS_SHOW_BRIGHTNESS_SLIDER),
                volume = shown(LineageSettings.Secure.QS_SHOW_VOLUME_SLIDER),
                thickness = runCatching { Settings.System.getInt(cr, Settings.System.QS_SLIDER_THICKNESS, 0) }
                    .getOrDefault(0),
            )
        }
    }
}
