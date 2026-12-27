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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import org.zeroone.hub.R
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.hub.data.LockStudioConst
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.Section
import org.zeroone.support.expressive.SectionNote
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.SegmentedColumn
import org.zeroone.support.expressive.ZeroOneChips
import org.zeroone.support.expressive.ZeroOneChoice
import org.zeroone.support.expressive.ZeroOneChoiceGrid
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.ZeroOneSegments
import org.zeroone.support.expressive.ZeroOneSliderRow
import org.zeroone.support.expressive.ZeroOneSwitchRow
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic

private val STUDIO_SWATCHES = listOf(
    0xFFFFFFFF, 0xFFE2E8F0, 0xFF7DD3FC, 0xFF38BDF8, 0xFF818CF8, 0xFFC084FC, 0xFFFB7185,
    0xFFFCA5A5, 0xFFFEF08A, 0xFFF59E0B, 0xFF4ADE80, 0xFF2DD4BF, 0xFF1E293B,
).map { it.toInt() }

private val WHITE = 0xFFFFFFFF.toInt()

/** Changes the lock screen from a panel, and shows it the way the change can be seen. */
internal fun interface StudioEdit {
    /** @param drag the name of the slider that moves: one drag is one step to undo */
    fun change(drag: String?, view: StudioView, to: (LockStudioConfig) -> LockStudioConfig)

    operator fun invoke(view: StudioView = StudioView.LOCK, to: (LockStudioConfig) -> LockStudioConfig) =
        change(null, view, to)
}

@Composable
internal fun ClockPanel(config: LockStudioConfig, wallpaper: ImageBitmap?, aspect: Float, edit: StudioEdit) {
    var fine by rememberSaveable { mutableStateOf(false) }
    val mini = miniOf(config)
    Column {
        SectionTitle(stringResource(R.string.ls_clock_layout))
        PictureGrid(STUDIO_LAYOUTS, config.layout, { mini.copy(layout = it) }, wallpaper, aspect, tall = true) { n ->
            edit { it.copy(layout = n) }
        }
    }
    Column {
        SectionTitle(stringResource(R.string.ls_font_family))
        PictureGrid(
            STUDIO_FONTS,
            config.fontFamily,
            { mini.copy(layout = LockStudioConst.LAYOUT_HORIZONTAL, scale = 1.2f, fontFamily = it) },
            wallpaper,
            aspect,
        ) { n -> edit { it.copy(fontFamily = n) } }
    }
    Section(stringResource(R.string.ls_size_and_weight), note = stringResource(R.string.ls_pinch_note)) {
        PercentSlider(R.string.ls_clock_size, config.scale, 0.5f..2f, edit) { c, v -> c.copy(scale = v, fitManual = false) }
        StudioSlider(
            title = stringResource(R.string.ls_weight),
            shown = "${config.fontWeight}",
            value = config.fontWeight.toFloat(),
            range = 100f..900f,
            edit = edit,
        ) { c, v -> c.copy(fontWeight = (v / 50f).roundToInt() * 50) }
        PickRow(
            stringResource(R.string.ls_alignment),
            listOf(
                stringResource(R.string.ls_center),
                stringResource(R.string.ls_left),
                stringResource(R.string.ls_right),
            ),
            config.alignment,
        ) { n -> edit { it.copy(alignment = n) } }
    }
    if (!fine) {
        SegmentedColumn {
            ZeroOneRow(
                title = stringResource(R.string.ls_fine_tune_show),
                summary = stringResource(R.string.ls_fine_tune_about),
                icon = Icons.Rounded.Tune,
            ) { fine = true }
        }
        return
    }
    Section(stringResource(R.string.ls_fine_tune_type)) {
        StudioSlider(
            title = stringResource(R.string.ls_hour_weight),
            shown = if (config.hourWeight < 0) stringResource(R.string.ls_match) else "${config.hourWeight}",
            // The lowest place means "like the minutes"
            value = if (config.hourWeight < 0) 50f else config.hourWeight.toFloat(),
            range = 50f..900f,
            edit = edit,
        ) { c, v -> c.copy(hourWeight = if (v < 75f) -1 else (v / 50f).roundToInt() * 50) }
        PercentSlider(R.string.ls_stretch_x, config.stretchX, 0.65f..1.45f, edit) { c, v -> c.copy(stretchX = v) }
        StudioSlider(
            stringResource(R.string.ls_slant), "${config.slantDeg.roundToInt()}°", config.slantDeg, -18f..18f, edit,
        ) { c, v -> c.copy(slantDeg = v.roundToInt().toFloat()) }
        StudioSlider(
            stringResource(R.string.ls_rotation), "${config.rotationDeg.roundToInt()}°", config.rotationDeg, -30f..30f, edit,
        ) { c, v -> c.copy(rotationDeg = v.roundToInt().toFloat()) }
        StudioSlider(
            stringResource(R.string.ls_letter_spacing), "${config.letterSpacing.roundToInt()}", config.letterSpacing, -6f..22f, edit,
        ) { c, v -> c.copy(letterSpacing = v.roundToInt().toFloat()) }
        if (config.layout in STUDIO_MULTI_LINE) {
            PercentSlider(R.string.ls_line_tightness, config.lineHeightScale, 0.72f..1.2f, edit) { c, v ->
                c.copy(lineHeightScale = v)
            }
        }
    }
}

/** @param palette the two colors taken from the wallpaper, null while there are none */
@Composable
internal fun ColorPanel(
    config: LockStudioConfig,
    wallpaper: ImageBitmap?,
    aspect: Float,
    palette: Pair<Int, Int>?,
    edit: StudioEdit,
) {
    val mini = miniOf(config)
    val custom = config.colorMode == LockStudioConst.COLOR_CUSTOM
    val fromWallpaper = custom && palette != null &&
        config.primaryColor == palette.first && config.secondaryColor == palette.second
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.ls_color))
        ZeroOneChips(
            options = listOfNotNull(
                0 to stringResource(R.string.ls_adaptive_monet),
                (1 to stringResource(R.string.ls_wallpaper_colors)).takeIf { palette != null },
            ),
            selected = when {
                config.colorMode == LockStudioConst.COLOR_ADAPTIVE -> 0
                fromWallpaper -> 1
                else -> -1
            },
            ground = rememberGrounds().row,
        ) { source ->
            edit {
                if (source == 0 || palette == null) {
                    it.copy(colorMode = LockStudioConst.COLOR_ADAPTIVE)
                } else {
                    it.copy(
                        colorMode = LockStudioConst.COLOR_CUSTOM,
                        primaryColor = palette.first,
                        secondaryColor = palette.second,
                    )
                }
            }
        }
        Swatches(
            selected = when {
                config.colorMode == LockStudioConst.COLOR_WHITE -> WHITE
                custom && !fromWallpaper -> config.primaryColor
                else -> null
            },
        ) { argb -> edit { it.copy(colorMode = LockStudioConst.COLOR_CUSTOM, primaryColor = argb) } }
    }
    if (custom) {
        Column {
            SectionTitle(stringResource(R.string.ls_accent_glow_color))
            Swatches(config.secondaryColor.takeUnless { fromWallpaper }) { argb -> edit { it.copy(secondaryColor = argb) } }
        }
    }
    Column {
        SectionTitle(stringResource(R.string.ls_material_finish))
        PictureGrid(
            STUDIO_MATERIALS,
            config.material,
            { mini.copy(layout = LockStudioConst.LAYOUT_HORIZONTAL, scale = 1.2f, material = it) },
            wallpaper,
            aspect,
        ) { n -> edit { it.copy(material = n) } }
        SectionNote(stringResource(materialHint(config.material)))
    }
    val neon = config.material == LockStudioConst.MATERIAL_NEON
    Section(stringResource(R.string.ls_light)) {
        PercentSlider(R.string.ls_opacity, config.opacity, 0.25f..1f, edit) { c, v -> c.copy(opacity = v) }
        if (config.material == LockStudioConst.MATERIAL_HOLLOW || config.material == LockStudioConst.MATERIAL_DUOTONE) {
            StudioSlider(
                stringResource(R.string.ls_outline_width),
                String.format(Locale.getDefault(), "%.1f dp", config.strokeWidth),
                config.strokeWidth,
                1.5f..10f,
                edit,
            ) { c, v -> c.copy(strokeWidth = (v * 2).roundToInt() / 2f) }
        }
        StudioSlider(
            stringResource(if (neon) R.string.ls_neon_glow_radius else R.string.ls_drop_shadow_radius),
            "${config.shadowRadius.roundToInt()} dp",
            config.shadowRadius,
            0f..32f,
            edit,
        ) { c, v -> c.copy(shadowRadius = v) }
        if (!neon) {
            PercentSlider(R.string.ls_shadow_strength, config.shadowOpacity, 0f..0.9f, edit) { c, v ->
                c.copy(shadowOpacity = v)
            }
        }
        ZeroOneSwitchRow(
            title = stringResource(R.string.ls_aod_outline_morph),
            summary = stringResource(R.string.ls_morphs_into_thin_anti_burn),
            checked = config.aodOutlineMorph,
            onCheckedChange = { on -> edit(StudioView.ALWAYS_ON) { it.copy(aodOutlineMorph = on) } },
        )
    }
}

/** What the depth panel can do besides changing the config. */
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
@Composable
internal fun DepthPanel(
    config: LockStudioConfig,
    hasSubject: Boolean,
    nothingFound: Boolean,
    busy: Boolean,
    tried: Float,
    actions: DepthActions,
    edit: StudioEdit,
) {
    val on = config.depthEnabled && hasSubject
    val inFront = on && config.depthFit != LockStudioConst.FIT_CLOCK_FRONT
    Column {
        SegmentedColumn {
            ZeroOneSwitchRow(
                title = stringResource(R.string.ls_depth_effect),
                summary = stringResource(if (hasSubject) R.string.ls_depth_effect_summary else R.string.ls_depth_first),
                checked = on,
                enabled = !busy,
                onCheckedChange = actions.turn,
            )
            ZeroOneRow(
                title = stringResource(R.string.ls_refine_cutout),
                summary = stringResource(if (hasSubject) R.string.ls_refine_cutout_summary else R.string.ls_no_cutout_yet),
                icon = Icons.Rounded.Brush,
                enabled = !busy,
                onClick = actions.refine,
            )
        }
        if (nothingFound && !hasSubject) SectionNote(stringResource(R.string.ls_no_subject_note))
    }
    if (on) {
        Column {
            SectionTitle(stringResource(R.string.ls_keep_clock_readable))
            ZeroOneSegments(
                options = listOf(
                    LockStudioConst.FIT_AUTO to stringResource(R.string.ls_fit_auto),
                    LockStudioConst.FIT_CLOCK_FRONT to stringResource(R.string.ls_fit_front),
                    LockStudioConst.FIT_OFF to stringResource(R.string.ls_off),
                ),
                selected = config.depthFit,
                ground = rememberGrounds().row,
            ) { fit -> edit { it.copy(depthFit = fit, fitManual = false) } }
            SectionNote(
                stringResource(
                    if (config.depthFit == LockStudioConst.FIT_AUTO && config.fitFront && !config.fitManual) {
                        R.string.ls_cover_front
                    } else {
                        fitHint(config.depthFit)
                    },
                ),
            )
        }
    }
    Section(stringResource(R.string.ls_motion_and_edges)) {
        PercentSlider(
            R.string.ls_motion,
            config.parallaxStrength,
            0f..1f,
            edit,
            summary = stringResource(R.string.ls_motion_about),
        ) { c, v -> c.copy(parallaxStrength = v) }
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
        if (inFront) {
            PercentSlider(R.string.ls_subject_shadow, config.subjectCastShadow, 0f..1f, edit) { c, v ->
                c.copy(subjectCastShadow = v)
            }
            StudioSlider(
                stringResource(R.string.ls_edge_softness),
                "${config.depthFeatherPx.roundToInt()} px",
                config.depthFeatherPx,
                0f..12f,
                edit,
            ) { c, v -> c.copy(depthFeatherPx = v) }
        }
    }
    if (inFront) {
        Section(stringResource(R.string.ls_subject_position)) {
            PercentSlider(R.string.ls_subject_scale, config.depthScale, 0.85f..1.25f, edit) { c, v -> c.copy(depthScale = v) }
            PercentSlider(R.string.ls_left_and_right, config.depthOffsetX, -0.2f..0.2f, edit) { c, v -> c.copy(depthOffsetX = v) }
            PercentSlider(R.string.ls_up_and_down, config.depthOffsetY, -0.2f..0.2f, edit) { c, v -> c.copy(depthOffsetY = v) }
            PercentSlider(R.string.ls_subject_opacity, config.depthOpacity, 0.35f..1f, edit) { c, v -> c.copy(depthOpacity = v) }
        }
    }
    Section(stringResource(R.string.ls_another_cutout)) {
        ZeroOneRow(
            title = stringResource(R.string.ls_other_photo),
            summary = stringResource(R.string.ls_other_photo_about),
            icon = Icons.Rounded.Image,
            enabled = !busy,
            onClick = actions.otherPhoto,
        )
        ZeroOneRow(
            title = stringResource(R.string.ls_import_png_cutout),
            summary = stringResource(R.string.ls_png_about),
            icon = Icons.Rounded.Download,
            enabled = !busy,
            onClick = actions.importPng,
        )
        if (hasSubject) {
            ZeroOneRow(
                title = stringResource(R.string.ls_remove_cutout),
                summary = stringResource(R.string.ls_remove_cutout_about),
                icon = Icons.Rounded.DeleteOutline,
                enabled = !busy,
                chevron = null,
                onClick = actions.remove,
            )
        }
    }
}

@Composable
internal fun PhotoPanel(
    config: LockStudioConfig,
    wallpaper: ImageBitmap?,
    aspect: Float,
    onWallpaper: () -> Unit,
    edit: StudioEdit,
) {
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
    Column {
        SectionTitle(stringResource(R.string.ls_photo_style))
        PictureGrid(
            STUDIO_BACKDROPS,
            config.backdropStyle,
            { mini.copy(backdropStyle = it) },
            wallpaper,
            aspect,
            tall = true,
            center = 0.6f,
        ) { n -> edit { it.copy(backdropStyle = n) } }
        SectionNote(stringResource(backdropHint(config.backdropStyle)))
    }
    SegmentedColumn {
        ZeroOneRow(
            title = stringResource(R.string.ls_change_lockscreen_wallpaper),
            summary = stringResource(R.string.ls_change_wallpaper_note),
            icon = Icons.Rounded.Wallpaper,
            onClick = onWallpaper,
        )
    }
    Column {
        SectionTitle(stringResource(R.string.ls_ambient_effect))
        ZeroOneChips(
            options = STUDIO_AMBIENTS.mapIndexed { n, name -> n to stringResource(name) },
            selected = config.ambientEffect,
            ground = rememberGrounds().row,
        ) { n -> edit { it.copy(ambientEffect = n) } }
        SectionNote(stringResource(ambientHint(config.ambientEffect)))
    }
    Section(stringResource(R.string.ls_behind_clock)) {
        StudioSlider(
            stringResource(R.string.ls_backdrop_bokeh_blur),
            "${config.bgBlur.roundToInt()}",
            config.bgBlur,
            0f..22f,
            edit,
        ) { c, v -> c.copy(bgBlur = v) }
        PercentSlider(R.string.ls_backdrop_dim, config.bgDim, 0f..0.6f, edit) { c, v -> c.copy(bgDim = v) }
    }
}

@Composable
internal fun DetailsPanel(config: LockStudioConfig, edit: StudioEdit) {
    val focus = LocalFocusManager.current
    Section(stringResource(R.string.ls_time)) {
        PickRow(
            stringResource(R.string.ls_time_format),
            listOf(stringResource(R.string.ls_system), "24h", "12h"),
            config.use24h,
        ) { n -> edit { it.copy(use24h = n) } }
        ZeroOneSwitchRow(
            title = stringResource(R.string.ls_show_seconds),
            summary = stringResource(R.string.ls_live_seconds_counter_while_screen),
            checked = config.showSeconds,
            onCheckedChange = { on -> edit { it.copy(showSeconds = on) } },
        )
    }
    val today = remember { Date() }
    Section(stringResource(R.string.ls_date_signature)) {
        ZeroOneSwitchRow(
            title = stringResource(R.string.ls_show_date_strip),
            summary = stringResource(R.string.ls_in_clock_style),
            checked = config.showDate,
            onCheckedChange = { on -> edit { it.copy(showDate = on) } },
        )
        if (config.showDate) {
            PickRow(
                stringResource(R.string.ls_date_position),
                listOf(
                    stringResource(R.string.ls_above),
                    stringResource(R.string.ls_below),
                    stringResource(R.string.ls_editorial_rule),
                ),
                config.datePosition,
            ) { n -> edit { it.copy(datePosition = n) } }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(stringResource(R.string.ls_date_format), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                ZeroOneChips(
                    options = List(4) { it to formatPreviewDate(today, it) },
                    selected = config.dateFormat,
                ) { n -> edit { it.copy(dateFormat = n) } }
            }
        }
        OutlinedTextField(
            value = config.tagline,
            onValueChange = { text -> edit.change("tagline", StudioView.LOCK) { it.copy(tagline = text.take(48)) } },
            label = { Text(stringResource(R.string.ls_signature_tagline_optional)) },
            placeholder = { Text(stringResource(R.string.ls_e_g_0ne_edition_poco)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
    Column {
        SectionTitle(stringResource(R.string.ls_when_notifications_arrive))
        ZeroOneChips(
            options = listOf(
                LockStudioConst.NOTIF_FADE_AND_COMPACT to stringResource(R.string.ls_fade_compact),
                LockStudioConst.NOTIF_FADE_DEPTH_ONLY to stringResource(R.string.ls_fade_depth),
                LockStudioConst.NOTIF_KEEP_DEPTH to stringResource(R.string.ls_keep_depth),
            ),
            selected = config.notifBehavior,
            ground = rememberGrounds().row,
        ) { n -> edit(StudioView.NOTIFICATION) { it.copy(notifBehavior = n) } }
        SectionNote(stringResource(notificationHint(config.notifBehavior)))
    }
}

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

/** Choices as pictures of the real lock screen, each with only that one thing changed. */
@Composable
private fun PictureGrid(
    names: List<Int>,
    selected: Int,
    make: (Int) -> LockStudioConfig,
    wallpaper: ImageBitmap?,
    aspect: Float,
    tall: Boolean = false,
    center: Float = 0.5f,
    onSelect: (Int) -> Unit,
) {
    ZeroOneChoiceGrid(
        choices = names.mapIndexed { n, name -> ZeroOneChoice(n, stringResource(name)) },
        selected = selected,
        columns = 4,
        ground = rememberGrounds().row,
        toast = false,
        picture = { choice, _ ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (tall) 0.85f else 1.3f)
                    .clip(RoundedCornerShape(11.dp)),
            ) {
                LockStudioPreviewCanvas(
                    config = make(choice.value),
                    wallpaper = wallpaper,
                    subjectCutout = null,
                    aodPreview = false,
                    notifPreview = false,
                    interactiveDrag = false,
                    corner = 0.dp,
                    modifier = Modifier.partOf(aspect, center).clearAndSetSemantics {},
                )
            }
        },
        onSelect = onSelect,
    )
}

@Composable
private fun Swatches(selected: Int?, onPick: (Int) -> Unit) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        STUDIO_SWATCHES.chunked(7).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { argb ->
                    val on = argb == selected
                    val shape = RoundedCornerShape(if (on) 24.dp else 14.dp)
                    val name = "#%06X".format(argb and 0xFFFFFF)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .border(if (on) 3.dp else 0.dp, if (on) colors.primary else Color.Transparent, shape)
                            .padding(if (on) 6.dp else 0.dp)
                            .clip(shape)
                            .background(Color(argb))
                            .border(1.dp, colors.onSurface.copy(alpha = 0.25f), shape)
                            .selectable(on, role = Role.RadioButton) {
                                haptic(Haptic.CLICK)
                                onPick(argb)
                            }
                            .semantics { contentDescription = name },
                    )
                }
                repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A setting of two to four words that stand next to each other under its name. */
@Composable
private fun PickRow(title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        ZeroOneSegments(options.mapIndexed { n, name -> n to name }, selected, onSelect = onPick)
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
