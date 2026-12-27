/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush as BrushIcon
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import org.zeroone.hub.R
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.hub.data.LockStudioConst
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.SegmentedColumn
import org.zeroone.support.expressive.ZeroOneActionChip
import org.zeroone.support.expressive.ZeroOneChips
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.ZeroOneSegments
import org.zeroone.support.expressive.ZeroOneSliderRow
import org.zeroone.support.expressive.ZeroOneSwitchRow
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic
import org.zeroone.support.expressive.rowSummaryStyle

/*
 * Every setting of the editor. A tool has a few parts, and a part is one control: the panel shows
 * one of them at a time, so that the lock screen above it stays in view.
 */

private val STUDIO_SWATCHES = listOf(
    0xFFFFFFFF, 0xFFE2E8F0, 0xFF7DD3FC, 0xFF38BDF8, 0xFF818CF8, 0xFFC084FC, 0xFFFB7185,
    0xFFFCA5A5, 0xFFFEF08A, 0xFFF59E0B, 0xFF4ADE80, 0xFF2DD4BF, 0xFF1E293B,
).map { it.toInt() }

private val WHITE = 0xFFFFFFFF.toInt()

/** Where the parts keep clear of the edges of the panel. */
private val SIDE = 16.dp

/** Changes the lock screen from a panel, and shows it the way the change can be seen. */
internal fun interface StudioEdit {
    /** @param drag the name of the slider that moves: one drag is one step to undo */
    fun change(drag: String?, view: StudioView, to: (LockStudioConfig) -> LockStudioConfig)

    operator fun invoke(view: StudioView = StudioView.LOCK, to: (LockStudioConfig) -> LockStudioConfig) =
        change(null, view, to)
}

/**
 * One control of a tool.
 *
 * @property label its name, which is also what it is known by: which parts there are depends on
 *     what is chosen elsewhere
 * @property view what the lock screen is shown as while this part is open
 */
internal class StudioPart(
    @StringRes val label: Int,
    val view: StudioView = StudioView.LOCK,
    val content: @Composable () -> Unit,
)

internal fun clockParts(config: LockStudioConfig, aspect: Float, edit: StudioEdit): List<StudioPart> {
    val mini = miniOf(config)
    return listOfNotNull(
        StudioPart(R.string.ls_part_layout) {
            Pictures(STUDIO_LAYOUTS, config.layout, picture = { ClockPicture(mini.copy(layout = it), aspect, named = true) }) { n ->
                edit { it.copy(layout = n) }
            }
        },
        StudioPart(R.string.ls_part_font) {
            Pictures(
                STUDIO_FONTS,
                config.fontFamily,
                picture = { ClockPicture(mini.asLine().copy(fontFamily = it), aspect, named = true) },
            ) { n -> edit { it.copy(fontFamily = n) } }
        },
        StudioPart(R.string.ls_part_size) {
            PercentSlider(
                R.string.ls_clock_size, config.scale, 0.5f..2f, edit, summary = stringResource(R.string.ls_pinch_note),
            ) { c, v -> c.copy(scale = v, fitManual = false) }
        },
        StudioPart(R.string.ls_weight) {
            StudioSlider(
                stringResource(R.string.ls_weight), "${config.fontWeight}", config.fontWeight.toFloat(), 100f..900f, edit,
            ) { c, v -> c.copy(fontWeight = (v / 50f).roundToInt() * 50) }
        },
        StudioPart(R.string.ls_hour_weight) {
            StudioSlider(
                title = stringResource(R.string.ls_hour_weight),
                shown = if (config.hourWeight < 0) stringResource(R.string.ls_match) else "${config.hourWeight}",
                // The lowest place means "like the minutes"
                value = if (config.hourWeight < 0) 50f else config.hourWeight.toFloat(),
                range = 50f..900f,
                edit = edit,
            ) { c, v -> c.copy(hourWeight = if (v < 75f) -1 else (v / 50f).roundToInt() * 50) }
        },
        StudioPart(R.string.ls_alignment) {
            Words(
                listOf(R.string.ls_center, R.string.ls_left, R.string.ls_right).map { stringResource(it) },
                config.alignment,
            ) { n -> edit { it.copy(alignment = n) } }
        },
        StudioPart(R.string.ls_stretch_x) {
            PercentSlider(R.string.ls_stretch_x, config.stretchX, 0.65f..1.45f, edit) { c, v -> c.copy(stretchX = v) }
        },
        StudioPart(R.string.ls_slant) {
            StudioSlider(
                stringResource(R.string.ls_slant), "${config.slantDeg.roundToInt()}°", config.slantDeg, -18f..18f, edit,
            ) { c, v -> c.copy(slantDeg = v.roundToInt().toFloat()) }
        },
        StudioPart(R.string.ls_rotation) {
            StudioSlider(
                stringResource(R.string.ls_rotation), "${config.rotationDeg.roundToInt()}°", config.rotationDeg, -30f..30f, edit,
            ) { c, v -> c.copy(rotationDeg = v.roundToInt().toFloat()) }
        },
        StudioPart(R.string.ls_letter_spacing) {
            StudioSlider(
                stringResource(R.string.ls_letter_spacing),
                "${config.letterSpacing.roundToInt()}",
                config.letterSpacing,
                -6f..22f,
                edit,
            ) { c, v -> c.copy(letterSpacing = v.roundToInt().toFloat()) }
        },
        StudioPart(R.string.ls_line_tightness) {
            PercentSlider(R.string.ls_line_tightness, config.lineHeightScale, 0.72f..1.2f, edit) { c, v ->
                c.copy(lineHeightScale = v)
            }
        }.takeIf { config.layout in STUDIO_MULTI_LINE },
    )
}

/** @param palette the two colors taken from the wallpaper, null while there are none */
internal fun colorParts(
    config: LockStudioConfig,
    aspect: Float,
    palette: Pair<Int, Int>?,
    edit: StudioEdit,
): List<StudioPart> {
    val mini = miniOf(config).asLine()
    val custom = config.colorMode == LockStudioConst.COLOR_CUSTOM
    val fromWallpaper = custom && palette != null &&
        config.primaryColor == palette.first && config.secondaryColor == palette.second
    val outlined = config.material == LockStudioConst.MATERIAL_HOLLOW || config.material == LockStudioConst.MATERIAL_DUOTONE
    val neon = config.material == LockStudioConst.MATERIAL_NEON
    return listOfNotNull(
        StudioPart(R.string.ls_color) {
            val colors = MaterialTheme.colorScheme
            Swatches(
                listOfNotNull(
                    StudioSwatch(
                        stringResource(R.string.ls_adaptive_monet),
                        Brush.sweepGradient(listOf(colors.primary, colors.tertiary, colors.secondary, colors.primary)),
                        config.colorMode == LockStudioConst.COLOR_ADAPTIVE,
                    ) { edit { it.copy(colorMode = LockStudioConst.COLOR_ADAPTIVE) } },
                    palette?.let { (first, second) ->
                        StudioSwatch(
                            stringResource(R.string.ls_wallpaper_colors),
                            Brush.linearGradient(listOf(Color(first), Color(second))),
                            fromWallpaper,
                        ) {
                            edit {
                                it.copy(
                                    colorMode = LockStudioConst.COLOR_CUSTOM,
                                    primaryColor = first,
                                    secondaryColor = second,
                                )
                            }
                        }
                    },
                ) + plainSwatches(
                    when {
                        config.colorMode == LockStudioConst.COLOR_WHITE -> WHITE
                        custom && !fromWallpaper -> config.primaryColor
                        else -> null
                    },
                ) { argb -> edit { it.copy(colorMode = LockStudioConst.COLOR_CUSTOM, primaryColor = argb) } },
            )
        },
        StudioPart(R.string.ls_part_accent) {
            Swatches(
                plainSwatches(config.secondaryColor.takeUnless { fromWallpaper }) { argb ->
                    edit { it.copy(secondaryColor = argb) }
                },
                note = stringResource(R.string.ls_accent_glow_color),
            )
        }.takeIf { custom },
        StudioPart(R.string.ls_part_finish) {
            Pictures(
                STUDIO_MATERIALS,
                config.material,
                note = stringResource(materialHint(config.material)),
                picture = { ClockPicture(mini.copy(material = it), aspect, named = true) },
            ) { n -> edit { it.copy(material = n) } }
        },
        StudioPart(R.string.ls_opacity) {
            PercentSlider(R.string.ls_opacity, config.opacity, 0.25f..1f, edit) { c, v -> c.copy(opacity = v) }
        },
        StudioPart(R.string.ls_outline_width) {
            StudioSlider(
                stringResource(R.string.ls_outline_width),
                String.format(Locale.getDefault(), "%.1f dp", config.strokeWidth),
                config.strokeWidth,
                1.5f..10f,
                edit,
            ) { c, v -> c.copy(strokeWidth = (v * 2).roundToInt() / 2f) }
        }.takeIf { outlined },
        StudioPart(if (neon) R.string.ls_part_glow else R.string.ls_part_shadow) {
            StudioSlider(
                stringResource(if (neon) R.string.ls_neon_glow_radius else R.string.ls_drop_shadow_radius),
                "${config.shadowRadius.roundToInt()} dp",
                config.shadowRadius,
                0f..32f,
                edit,
            ) { c, v -> c.copy(shadowRadius = v) }
        },
        StudioPart(R.string.ls_shadow_strength) {
            PercentSlider(R.string.ls_shadow_strength, config.shadowOpacity, 0f..0.9f, edit) { c, v ->
                c.copy(shadowOpacity = v)
            }
        }.takeIf { !neon },
        StudioPart(R.string.ls_view_always_on, StudioView.ALWAYS_ON) {
            Switch(R.string.ls_aod_outline_morph, R.string.ls_morphs_into_thin_anti_burn, config.aodOutlineMorph) { on ->
                edit(StudioView.ALWAYS_ON) { it.copy(aodOutlineMorph = on) }
            }
        },
    )
}

/** What the depth parts can do besides changing the config. */
internal class DepthActions(
    val turn: (Boolean) -> Unit,
    val refine: () -> Unit,
    val otherPhoto: () -> Unit,
    val importPng: () -> Unit,
    val remove: () -> Unit,
    val tryTilt: (Float) -> Unit,
)

/**
 * @param nothingFound the search ended without a subject
 * @param tried how far the preview is tilted by hand, -1 to 1
 */
@OptIn(ExperimentalLayoutApi::class)
internal fun depthParts(
    config: LockStudioConfig,
    hasSubject: Boolean,
    nothingFound: Boolean,
    busy: Boolean,
    tried: Float,
    actions: DepthActions,
    edit: StudioEdit,
): List<StudioPart> {
    val on = config.depthEnabled && hasSubject
    val inFront = on && config.depthFit != LockStudioConst.FIT_CLOCK_FRONT
    return listOfNotNull(
        StudioPart(R.string.ls_depth_effect) {
            Column {
                Switch(
                    R.string.ls_depth_effect,
                    if (hasSubject) R.string.ls_depth_effect_summary else R.string.ls_depth_first,
                    on,
                    enabled = !busy,
                    onChange = actions.turn,
                )
                if (nothingFound && !hasSubject) Note(stringResource(R.string.ls_no_subject_note))
            }
        },
        StudioPart(R.string.ls_part_cutout) {
            Column {
                val ground = rememberGrounds().row
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SIDE),
                ) {
                    ZeroOneActionChip(
                        stringResource(R.string.ls_refine_cutout),
                        enabled = !busy,
                        icon = Icons.Rounded.BrushIcon,
                        ground = ground,
                        onClick = actions.refine,
                    )
                    ZeroOneActionChip(
                        stringResource(R.string.ls_other_photo),
                        enabled = !busy,
                        icon = Icons.Rounded.Image,
                        ground = ground,
                        onClick = actions.otherPhoto,
                    )
                    ZeroOneActionChip(
                        stringResource(R.string.ls_import_png_cutout),
                        enabled = !busy,
                        icon = Icons.Rounded.Download,
                        ground = ground,
                        onClick = actions.importPng,
                    )
                    if (hasSubject) {
                        ZeroOneActionChip(
                            stringResource(R.string.ls_remove_cutout),
                            enabled = !busy,
                            icon = Icons.Rounded.DeleteOutline,
                            ground = ground,
                            onClick = actions.remove,
                        )
                    }
                }
                Note(stringResource(if (hasSubject) R.string.ls_refine_cutout_summary else R.string.ls_no_cutout_yet))
            }
        },
        StudioPart(R.string.ls_part_readable) {
            Words(
                listOf(R.string.ls_fit_auto, R.string.ls_fit_front, R.string.ls_off).map { stringResource(it) },
                FITS.indexOf(config.depthFit),
                note = stringResource(
                    if (config.depthFit == LockStudioConst.FIT_AUTO && config.fitFront && !config.fitManual) {
                        R.string.ls_cover_front
                    } else {
                        fitHint(config.depthFit)
                    },
                ),
            ) { n -> edit { it.copy(depthFit = FITS[n], fitManual = false) } }
        }.takeIf { on },
        StudioPart(R.string.ls_motion) {
            PercentSlider(
                R.string.ls_motion, config.parallaxStrength, 0f..1f, edit, summary = stringResource(R.string.ls_motion_about),
            ) { c, v -> c.copy(parallaxStrength = v) }
        },
        StudioPart(R.string.ls_try_tilt) {
            ZeroOneSliderRow(
                title = stringResource(R.string.ls_try_tilt),
                valueText = stringResource(
                    when {
                        tried < 0f -> R.string.ls_left
                        tried > 0f -> R.string.ls_right
                        else -> R.string.ls_level
                    },
                ),
                value = tried,
                range = -1f..1f,
            ) { v -> actions.tryTilt(if (v in -0.05f..0.05f) 0f else v) }
        },
        StudioPart(R.string.ls_subject_shadow) {
            PercentSlider(R.string.ls_subject_shadow, config.subjectCastShadow, 0f..1f, edit) { c, v ->
                c.copy(subjectCastShadow = v)
            }
        }.takeIf { inFront },
        StudioPart(R.string.ls_edge_softness) {
            StudioSlider(
                stringResource(R.string.ls_edge_softness),
                "${config.depthFeatherPx.roundToInt()} px",
                config.depthFeatherPx,
                0f..12f,
                edit,
            ) { c, v -> c.copy(depthFeatherPx = v) }
        }.takeIf { inFront },
        StudioPart(R.string.ls_subject_scale) {
            PercentSlider(R.string.ls_subject_scale, config.depthScale, 0.85f..1.25f, edit) { c, v -> c.copy(depthScale = v) }
        }.takeIf { inFront },
        StudioPart(R.string.ls_left_and_right) {
            PercentSlider(R.string.ls_left_and_right, config.depthOffsetX, -0.2f..0.2f, edit) { c, v -> c.copy(depthOffsetX = v) }
        }.takeIf { inFront },
        StudioPart(R.string.ls_up_and_down) {
            PercentSlider(R.string.ls_up_and_down, config.depthOffsetY, -0.2f..0.2f, edit) { c, v -> c.copy(depthOffsetY = v) }
        }.takeIf { inFront },
        StudioPart(R.string.ls_subject_opacity) {
            PercentSlider(R.string.ls_subject_opacity, config.depthOpacity, 0.35f..1f, edit) { c, v -> c.copy(depthOpacity = v) }
        }.takeIf { inFront },
    )
}

private val FITS = listOf(LockStudioConst.FIT_AUTO, LockStudioConst.FIT_CLOCK_FRONT, LockStudioConst.FIT_OFF)

internal fun photoParts(
    config: LockStudioConfig,
    wallpaper: ImageBitmap?,
    aspect: Float,
    onWallpaper: () -> Unit,
    edit: StudioEdit,
): List<StudioPart> {
    val mini = LockStudioConfig(
        enabled = true,
        colorMode = config.colorMode,
        primaryColor = config.primaryColor,
        secondaryColor = config.secondaryColor,
        // The clock stays above what the picture shows
        layout = LockStudioConst.LAYOUT_HORIZONTAL,
        showDate = false,
        scale = 0.5f,
        offsetY = -0.42f,
    )
    return listOf(
        StudioPart(R.string.ls_part_look) {
            Pictures(
                STUDIO_BACKDROPS,
                config.backdropStyle,
                note = stringResource(backdropHint(config.backdropStyle)),
                picture = {
                    LockStudioPreviewCanvas(
                        config = mini.copy(backdropStyle = it),
                        wallpaper = wallpaper,
                        subjectCutout = null,
                        aodPreview = false,
                        notifPreview = false,
                        interactiveDrag = false,
                        corner = 0.dp,
                        modifier = Modifier.fillMaxSize().partOf(aspect, 0.6f),
                    )
                },
            ) { n -> edit { it.copy(backdropStyle = n) } }
        },
        StudioPart(R.string.ls_part_effect) {
            Words(
                STUDIO_AMBIENTS.map { stringResource(it) },
                config.ambientEffect,
                note = stringResource(ambientHint(config.ambientEffect)),
            ) { n -> edit { it.copy(ambientEffect = n) } }
        },
        StudioPart(R.string.ls_part_blur) {
            StudioSlider(
                stringResource(R.string.ls_backdrop_bokeh_blur), "${config.bgBlur.roundToInt()}", config.bgBlur, 0f..22f, edit,
            ) { c, v -> c.copy(bgBlur = v) }
        },
        StudioPart(R.string.ls_part_dim) {
            PercentSlider(R.string.ls_backdrop_dim, config.bgDim, 0f..0.6f, edit) { c, v -> c.copy(bgDim = v) }
        },
        StudioPart(R.string.ls_part_wallpaper) {
            SegmentedColumn(Modifier.padding(horizontal = SIDE)) {
                ZeroOneRow(
                    title = stringResource(R.string.ls_change_lockscreen_wallpaper),
                    summary = stringResource(R.string.ls_change_wallpaper_note),
                    icon = Icons.Rounded.Wallpaper,
                    onClick = onWallpaper,
                )
            }
        },
    )
}

internal fun detailsParts(config: LockStudioConfig, edit: StudioEdit): List<StudioPart> = listOfNotNull(
    StudioPart(R.string.ls_part_date) {
        Switch(R.string.ls_show_date_strip, R.string.ls_in_clock_style, config.showDate) { on ->
            edit { it.copy(showDate = on) }
        }
    },
    StudioPart(R.string.ls_date_position) {
        Words(
            listOf(R.string.ls_above, R.string.ls_below, R.string.ls_editorial_rule).map { stringResource(it) },
            config.datePosition,
        ) { n -> edit { it.copy(datePosition = n) } }
    }.takeIf { config.showDate },
    StudioPart(R.string.ls_date_format) {
        val today = remember { Date() }
        ZeroOneChips(
            options = List(4) { it to formatPreviewDate(today, it) },
            selected = config.dateFormat,
            ground = rememberGrounds().row,
            modifier = Modifier.fillMaxWidth().padding(horizontal = SIDE),
        ) { n -> edit { it.copy(dateFormat = n) } }
    }.takeIf { config.showDate },
    StudioPart(R.string.ls_part_tagline) {
        val focus = LocalFocusManager.current
        OutlinedTextField(
            value = config.tagline,
            onValueChange = { text -> edit.change("tagline", StudioView.LOCK) { it.copy(tagline = text.take(48)) } },
            label = { Text(stringResource(R.string.ls_signature_tagline_optional)) },
            placeholder = { Text(stringResource(R.string.ls_e_g_0ne_edition_poco)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = SIDE),
        )
    },
    StudioPart(R.string.ls_time_format) {
        Words(listOf(stringResource(R.string.ls_system), "24h", "12h"), config.use24h) { n -> edit { it.copy(use24h = n) } }
    },
    StudioPart(R.string.ls_part_seconds) {
        Switch(R.string.ls_show_seconds, R.string.ls_live_seconds_counter_while_screen, config.showSeconds) { on ->
            edit { it.copy(showSeconds = on) }
        }
    },
    StudioPart(R.string.ls_part_notifications, StudioView.NOTIFICATION) {
        Words(
            listOf(R.string.ls_fade_compact, R.string.ls_fade_depth, R.string.ls_keep_depth).map { stringResource(it) },
            NOTIFICATIONS.indexOf(config.notifBehavior),
            note = stringResource(notificationHint(config.notifBehavior)),
        ) { n -> edit(StudioView.NOTIFICATION) { it.copy(notifBehavior = NOTIFICATIONS[n]) } }
    },
)

private val NOTIFICATIONS = listOf(
    LockStudioConst.NOTIF_FADE_AND_COMPACT, LockStudioConst.NOTIF_FADE_DEPTH_ONLY, LockStudioConst.NOTIF_KEEP_DEPTH,
)

/** The person's clock without where it stands, for the small pictures of the choices. */
private fun miniOf(config: LockStudioConfig): LockStudioConfig = LockStudioConfig(
    enabled = true,
    fontFamily = config.fontFamily,
    fontWeight = config.fontWeight,
    hourWeight = config.hourWeight,
    use24h = config.use24h,
    material = config.material,
    colorMode = config.colorMode,
    primaryColor = config.primaryColor,
    secondaryColor = config.secondaryColor,
    showDate = false,
    offsetY = 0f,
)

/** In one line, where the shape of the digits is what counts. */
private fun LockStudioConfig.asLine(): LockStudioConfig =
    copy(layout = LockStudioConst.LAYOUT_HORIZONTAL, scale = 1.15f)

/** A sentence about what is chosen now. */
@Composable
private fun Note(text: String) {
    Text(
        text,
        style = rowSummaryStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp),
    )
}

/** Choices as pictures of the real lock screen, each with only that one thing changed. */
@Composable
private fun Pictures(
    names: List<Int>,
    selected: Int,
    note: String? = null,
    picture: @Composable (Int) -> Unit,
    onSelect: (Int) -> Unit,
) {
    Column {
        StudioStrip(names.map { stringResource(it) }, selected, named = true, onSelect = onSelect, picture = picture)
        if (note != null) Note(note)
    }
}

/** Choices as words, by their place in [names]. */
@Composable
private fun Words(names: List<String>, selected: Int, note: String? = null, onSelect: (Int) -> Unit) {
    Column {
        ZeroOneSegments(
            options = names.mapIndexed { n, name -> n to name },
            selected = selected,
            ground = rememberGrounds().row,
            modifier = Modifier.padding(horizontal = SIDE),
            onSelect = onSelect,
        )
        if (note != null) Note(note)
    }
}

@Composable
private fun Switch(
    @StringRes title: Int,
    @StringRes summary: Int,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    SegmentedColumn(Modifier.padding(horizontal = SIDE)) {
        ZeroOneSwitchRow(
            title = stringResource(title),
            summary = stringResource(summary),
            checked = checked,
            enabled = enabled,
            onCheckedChange = onChange,
        )
    }
}

private class StudioSwatch(val name: String, val paint: Brush, val selected: Boolean, val pick: () -> Unit)

private fun plainSwatches(selected: Int?, onPick: (Int) -> Unit): List<StudioSwatch> = STUDIO_SWATCHES.map { argb ->
    StudioSwatch("#%06X".format(argb and 0xFFFFFF), SolidColor(Color(argb)), argb == selected) { onPick(argb) }
}

/** Colors next to each other. The name of the chosen one stands below, unless there is a [note]. */
@Composable
private fun Swatches(swatches: List<StudioSwatch>, note: String? = null) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val chosen = swatches.firstOrNull { it.selected }
    Column {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().selectableGroup(),
        ) {
            itemsIndexed(swatches) { _, swatch ->
                val on = swatch.selected
                val shape = RoundedCornerShape(if (on) 28.dp else 18.dp)
                Box(
                    Modifier
                        .size(56.dp)
                        .border(if (on) 3.dp else 0.dp, if (on) colors.primary else Color.Transparent, shape)
                        .padding(if (on) 6.dp else 0.dp)
                        .clip(shape)
                        .background(swatch.paint)
                        .border(1.dp, colors.onSurface.copy(alpha = 0.25f), shape)
                        .selectable(on, role = Role.RadioButton) {
                            haptic(Haptic.CLICK)
                            swatch.pick()
                        }
                        .semantics { contentDescription = swatch.name },
                )
            }
        }
        Note(note ?: chosen?.name.orEmpty())
    }
}

@Composable
private fun StudioSlider(
    title: String,
    shown: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    edit: StudioEdit,
    summary: String? = null,
    set: (LockStudioConfig, Float) -> LockStudioConfig,
) {
    ZeroOneSliderRow(title = title, valueText = shown, value = value, range = range, summary = summary) { v ->
        edit.change(title, StudioView.LOCK) { set(it, v) }
    }
}

@Composable
private fun PercentSlider(
    @StringRes title: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    edit: StudioEdit,
    summary: String? = null,
    set: (LockStudioConfig, Float) -> LockStudioConfig,
) = StudioSlider(stringResource(title), "${(value * 100).roundToInt()}%", value, range, edit, summary) { c, v ->
    set(c, (v * 100).roundToInt() / 100f)
}
