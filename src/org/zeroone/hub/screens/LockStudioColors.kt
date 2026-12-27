/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.app.WallpaperColors
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.graphics.ColorUtils
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import org.zeroone.hub.ui.ZeroOneHubTheme

/** Less colorful than this is gray to the eye. */
private const val GRAY = 9.0

/** The color a photo is remembered by, or null when it is black and white. */
internal fun photoColor(photo: Bitmap): Int? = runCatching {
    val found = WallpaperColors.fromBitmap(photo)
    listOfNotNull(found.primaryColor, found.secondaryColor, found.tertiaryColor)
        .map { it.toArgb() }
        .firstOrNull { Hue(it).strength >= GRAY }
}.getOrNull()

/** White has a contrast of 4.5:1 on a ground of this luminance. */
private const val READABLE = 0.183

/** How opaque black over the top of [photo] has to be for white icons to stand out on it. */
internal fun topShade(photo: Bitmap): Float = runCatching {
    val soft = if (photo.config == Bitmap.Config.HARDWARE) photo.copy(Bitmap.Config.ARGB_8888, false) else photo
    // What lies below the status bar, in eight averages: a small light in it does not count
    val high = (soft.height / 16).coerceAtLeast(1)
    val brightest = (0 until 8).maxOf { part ->
        var sum = 0.0
        for (x in 0 until 12) for (y in 0 until 6) {
            sum += ColorUtils.calculateLuminance(soft.getPixel((part * 12 + x) * soft.width / 96, y * high / 6))
        }
        sum / 72
    }
    if (brightest <= READABLE) 0f else (1.0 - (READABLE / brightest).pow(1 / 2.2)).toFloat()
}.getOrDefault(0.5f)

/** One hue in any lightness, and only as colorful as the color it comes from. */
private class Hue(argb: Int) {
    private val lab = DoubleArray(3).also { ColorUtils.colorToLAB(argb, it) }
    val strength = hypot(lab[1], lab[2])

    fun at(lightness: Double, most: Double): Color {
        val k = if (strength == 0.0) 0.0 else min(strength, most) / strength
        return Color(ColorUtils.LABToColor(lightness, lab[1] * k, lab[2] * k))
    }
}

/** The dark theme in the color of a photo, with the lightness Material gives each part. */
private fun ColorScheme.like(argb: Int): ColorScheme {
    val hue = Hue(argb)
    return copy(
        primary = hue.at(82.0, 38.0),
        onPrimary = hue.at(18.0, 26.0),
        primaryContainer = hue.at(32.0, 30.0),
        onPrimaryContainer = hue.at(92.0, 18.0),
        inversePrimary = hue.at(40.0, 38.0),
        surface = hue.at(7.0, 5.0),
        background = hue.at(7.0, 5.0),
        onSurface = hue.at(94.0, 3.0),
        onBackground = hue.at(94.0, 3.0),
        surfaceVariant = hue.at(28.0, 10.0),
        onSurfaceVariant = hue.at(78.0, 6.0),
        surfaceContainerLowest = hue.at(6.0, 5.0),
        surfaceContainerLow = hue.at(11.0, 7.0),
        surfaceContainer = hue.at(15.0, 9.0),
        surfaceContainerHigh = hue.at(19.0, 10.0),
        surfaceContainerHighest = hue.at(25.0, 11.0),
        inverseSurface = hue.at(93.0, 3.0),
        inverseOnSurface = hue.at(16.0, 4.0),
        outline = hue.at(60.0, 7.0),
        outlineVariant = hue.at(30.0, 9.0),
    )
}

/**
 * Lock Studio is dark in both themes, like a photo with a clock on it, and takes its color from
 * that photo.
 *
 * @param color what [photoColor] says; without it the colors of the phone stay
 */
@Composable
internal fun StudioDark(color: Int?, content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    val night = remember(configuration) {
        Configuration(configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }
    }
    CompositionLocalProvider(LocalConfiguration provides night) {
        ZeroOneHubTheme {
            val phone = MaterialTheme.colorScheme
            MaterialTheme(
                colorScheme = remember(phone, color) { if (color == null) phone else phone.like(color) },
                content = content,
            )
        }
    }
}
