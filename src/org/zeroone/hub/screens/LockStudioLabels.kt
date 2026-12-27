/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.zeroone.hub.R
import org.zeroone.hub.data.LOCK_STUDIO_PRESET_CATALOG
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.hub.data.LockStudioConst

/*
 * What the choices of Lock Studio are called. Each list is in the order of the values in
 * LockStudioConst: the place of a name is the value that is saved.
 */

internal val STUDIO_LAYOUTS = listOf(
    R.string.ls_stacked, R.string.ls_horizontal, R.string.ls_giant_bleed, R.string.ls_diagonal,
    R.string.ls_editorial, R.string.ls_asymmetric, R.string.ls_vertical, R.string.ls_glass_pill,
    R.string.ls_split_bar, R.string.ls_analog, R.string.ls_dot_matrix, R.string.ls_word,
    R.string.ls_magazine, R.string.ls_orbit,
)

internal val STUDIO_FONTS = listOf(
    R.string.ls_sans, R.string.ls_serif, R.string.ls_condensed, R.string.ls_mono,
    R.string.ls_geometric, R.string.ls_slab, R.string.ls_script,
)

internal val STUDIO_MATERIALS = listOf(
    R.string.ls_solid, R.string.ls_liquid_glass, R.string.ls_gyro_metal, R.string.ls_prism_foil,
    R.string.ls_hollow, R.string.ls_neon_glow, R.string.ls_duotone, R.string.ls_gradient,
    R.string.ls_mercury, R.string.ls_aurora, R.string.ls_frosted,
)

internal val STUDIO_BACKDROPS = listOf(
    R.string.ls_original, R.string.ls_color_pop_b_w, R.string.ls_cinema, R.string.ls_poster, R.string.ls_matte_frame,
)

internal val STUDIO_AMBIENTS = listOf(
    R.string.ls_off, R.string.ls_bokeh, R.string.ls_starlight, R.string.ls_aurora, R.string.ls_rain,
)

@StringRes
internal fun materialHint(material: Int): Int = when (material) {
    LockStudioConst.MATERIAL_LIQUID_GLASS -> R.string.ls_crystalline_frosted_glass_with_live
    LockStudioConst.MATERIAL_GYRO_METALLIC -> R.string.ls_brushed_titanium_gold_foil_reflecting
    LockStudioConst.MATERIAL_IRIDESCENT -> R.string.ls_optical_thin_film_rainbow_prism
    LockStudioConst.MATERIAL_HOLLOW -> R.string.ls_crisp_outline_only_numerals_with
    LockStudioConst.MATERIAL_NEON -> R.string.ls_bright_white_core_with_vivid
    LockStudioConst.MATERIAL_DUOTONE -> R.string.ls_solid_hours_paired_with_hollow
    LockStudioConst.MATERIAL_GRADIENT -> R.string.ls_smooth_two_tone_diagonal_gradient
    LockStudioConst.MATERIAL_LIQUID_CHROME -> R.string.ls_mirror_polished_undulating_liquid_mercury
    LockStudioConst.MATERIAL_AURORA_SILK -> R.string.ls_live_animated_northern_lights_silk
    LockStudioConst.MATERIAL_FROSTED_GLASS -> R.string.ls_milky_visionos_hyperos_frosted_acrylic
    else -> R.string.ls_clean_sharp_solid_typography
}

@StringRes
internal fun backdropHint(style: Int): Int = when (style) {
    LockStudioConst.BACKDROP_COLOR_POP_BW -> R.string.ls_leica_b_w_background_while
    LockStudioConst.BACKDROP_CINEMA -> R.string.ls_warm_cinema_teal_and_amber
    LockStudioConst.BACKDROP_POSTER -> R.string.ls_bold_editorial_duotone_poster_tinted
    LockStudioConst.BACKDROP_MATTE_FRAME -> R.string.ls_hyperos_magazine_gallery_mat_frame
    else -> R.string.ls_unmodified_original_lockscreen_wallpaper
}

@StringRes
internal fun ambientHint(effect: Int): Int = when (effect) {
    LockStudioConst.AMBIENT_BOKEH -> R.string.ls_dreamy_floating_depth_of_field
    LockStudioConst.AMBIENT_STARLIGHT -> R.string.ls_gentle_twinkling_micro_sparks_rising
    LockStudioConst.AMBIENT_AURORA -> R.string.ls_flowing_silky_northern_lights_waves
    LockStudioConst.AMBIENT_RAIN -> R.string.ls_subtle_diagonal_atmospheric_rain_light
    else -> R.string.ls_no_atmospheric_particle_overlay
}

@StringRes
internal fun notificationHint(behavior: Int): Int = when (behavior) {
    LockStudioConst.NOTIF_FADE_AND_COMPACT -> R.string.ls_clock_shrinks_smoothly_to_the
    LockStudioConst.NOTIF_FADE_DEPTH_ONLY -> R.string.ls_subject_cutout_fades_out_while
    else -> R.string.ls_depth_cutout_stays_visible_notifications
}

@StringRes
internal fun fitHint(fit: Int): Int = when (fit) {
    LockStudioConst.FIT_AUTO -> R.string.ls_fit_auto_help
    LockStudioConst.FIT_CLOCK_FRONT -> R.string.ls_fit_front_help
    else -> R.string.ls_fit_off_help
}

@StringRes
internal fun presetCategoryLabel(category: String): Int = when (category) {
    "Signature" -> R.string.ls_signature
    "Glass" -> R.string.ls_glass
    "Editorial" -> R.string.ls_editorial
    "Minimal" -> R.string.ls_minimal
    "Tech" -> R.string.ls_tech
    else -> R.string.ls_all
}

/** Layouts with more than one line, which can stand closer together or further apart. */
internal val STUDIO_MULTI_LINE = setOf(
    LockStudioConst.LAYOUT_STACKED,
    LockStudioConst.LAYOUT_GIANT_BLEED,
    LockStudioConst.LAYOUT_DIAGONAL,
    LockStudioConst.LAYOUT_EDITORIAL,
    LockStudioConst.LAYOUT_VERTICAL,
    LockStudioConst.LAYOUT_WORD_CLOCK,
)

/**
 * Another style, with everything kept that belongs to the person and not to a style: the depth
 * tuning, 12 or 24 hours, and what happens with notifications and on the always-on display.
 */
internal fun LockStudioConfig.withStyleOf(preset: LockStudioConfig): LockStudioConfig = preset.copy(
    enabled = true,
    depthEnabled = depthEnabled,
    depthWallpaperId = depthWallpaperId,
    depthScale = depthScale,
    depthOffsetX = depthOffsetX,
    depthOffsetY = depthOffsetY,
    depthOpacity = depthOpacity,
    depthFeatherPx = depthFeatherPx,
    subjectCastShadow = subjectCastShadow,
    parallaxStrength = parallaxStrength,
    depthFit = depthFit,
    use24h = use24h,
    notifBehavior = notifBehavior,
    aodOutlineMorph = aodOutlineMorph,
    fitDy = 0f,
    fitScale = 1f,
    fitFront = false,
    fitManual = false,
)

/** The default style. Unlike [withStyleOf] it also resets the time format and the notifications. */
internal fun LockStudioConfig.withDefaults(): LockStudioConfig {
    val fresh = LockStudioConfig()
    return withStyleOf(fresh).copy(
        use24h = fresh.use24h,
        notifBehavior = fresh.notifBehavior,
        aodOutlineMorph = fresh.aodOutlineMorph,
    )
}

/** Layout and size of one style, the letters of another and the finish of a third. */
internal fun LockStudioConfig.remixed(): LockStudioConfig {
    val styles = LOCK_STUDIO_PRESET_CATALOG.map { it.config }
    val type = styles.random()
    val finish = styles.random()
    return withStyleOf(styles.filter { it.layout != layout }.random()).copy(
        presetName = "Custom",
        fontFamily = type.fontFamily,
        fontWeight = type.fontWeight,
        hourWeight = type.hourWeight,
        material = finish.material,
        colorMode = finish.colorMode,
        primaryColor = finish.primaryColor,
        secondaryColor = finish.secondaryColor,
        opacity = finish.opacity,
        strokeWidth = finish.strokeWidth,
        shadowRadius = finish.shadowRadius,
        shadowOpacity = finish.shadowOpacity,
    )
}

/** What makes a style that style. Where the clock stands and how large it is do not. */
private fun LockStudioConfig.look(): List<Any> = listOf(
    layout, fontFamily, fontWeight, hourWeight, stretchX, slantDeg, letterSpacing, lineHeightScale,
    rotationDeg, material, colorMode, primaryColor, secondaryColor, strokeWidth, backdropStyle,
    ambientEffect,
)

/** A style that was changed no longer carries the name of the one it came from. */
internal fun LockStudioConfig.namedAfter(before: LockStudioConfig): LockStudioConfig =
    if (presetName == before.presetName && look() != before.look()) copy(presetName = "Custom") else this

/** Without what the phone works out by itself, to tell whether the person changed something. */
internal fun LockStudioConfig.ownPart(): LockStudioConfig =
    copy(enabled = true, depthWallpaperId = 0, fitDy = 0f, fitScale = 1f, fitFront = false)

@Composable
internal fun styleName(config: LockStudioConfig): String =
    if (config.presetName == "Custom") stringResource(R.string.ls_custom) else config.presetName
