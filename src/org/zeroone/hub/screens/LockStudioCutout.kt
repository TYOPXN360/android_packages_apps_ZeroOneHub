/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush as Gradient
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.zeroone.hub.R
import org.zeroone.hub.data.LockStudioAiSegmenter
import org.zeroone.support.expressive.FieldText
import org.zeroone.support.expressive.Section
import org.zeroone.support.expressive.SectionNote
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.ZeroOneBarButton
import org.zeroone.support.expressive.ZeroOneChoice
import org.zeroone.support.expressive.ZeroOneChoiceGrid
import org.zeroone.support.expressive.ZeroOnePage
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.ZeroOneSliderRow
import org.zeroone.support.expressive.ZeroOneSwitchRow
import org.zeroone.support.expressive.rememberGrounds

/** How a finger changes the cutout. */
private enum class CutoutTool { SMART, KEEP, REMOVE, FILL }

/** Longest side of the mask while editing; saving snaps it to the photo at full size. */
private const val WORK_MAX_SIDE = 1024
private const val UNDO_STEPS = 12

/** What goes behind the clock is this dark while the marks are shown. */
private val BEHIND = Color(0xB80A0D18)

/**
 * Refine cutout: fixes by hand what stands in front of the clock.
 * - Smart edge: brush over an edge and it snaps to the edge in the photo.
 * - Keep and Remove: paint what stays in front of the clock, or goes behind it.
 * - Tap fill: one tap removes an area of similar color, such as the sky.
 *
 * @param mask the cutout there is now
 * @param search looks for the subject right away
 * @param offerWallpaper asks whether [photo] becomes the wallpaper of the lock screen too
 */
@Composable
internal fun LockStudioCutout(
    photo: Bitmap,
    mask: Bitmap?,
    search: Boolean,
    offerWallpaper: Boolean,
    onCancel: () -> Unit,
    onSave: (mask: Bitmap, asWallpaper: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val work = remember(photo) {
        val scale = min(1f, WORK_MAX_SIDE.toFloat() / max(photo.width, photo.height).coerceAtLeast(1))
        val w = (photo.width * scale).roundToInt().coerceAtLeast(64)
        val h = (photo.height * scale).roundToInt().coerceAtLeast(64)
        if (w == photo.width && h == photo.height) photo else Bitmap.createScaledBitmap(photo, w, h, true)
    }
    // How bright the photo is, the guide for Smart edge
    val luma = remember(work) {
        val w = work.width
        val h = work.height
        val px = IntArray(w * h)
        work.getPixels(px, 0, w, 0, 0, w, h)
        FloatArray(px.size) {
            val p = px[it]
            (0.299f * ((p ushr 16) and 0xFF) + 0.587f * ((p ushr 8) and 0xFF) + 0.114f * (p and 0xFF)) / 255f
        }
    }
    val painted = remember(work, mask) {
        if (mask != null) {
            extractAlphaMask(mask, work.width, work.height)
        } else {
            Bitmap.createBitmap(work.width, work.height, Bitmap.Config.ARGB_8888).apply {
                eraseColor(if (search) AndroidColor.TRANSPARENT else AndroidColor.WHITE)
            }
        }
    }

    val undo = remember { mutableStateListOf<Bitmap>() }
    var tick by remember { mutableIntStateOf(0) }
    var tool by remember { mutableStateOf(if (mask != null || search) CutoutTool.SMART else CutoutTool.FILL) }
    var brush by remember { mutableFloatStateOf(34f) }
    var similar by remember { mutableFloatStateOf(34f) }
    var sizing by remember { mutableStateOf(false) }
    var marks by remember { mutableStateOf(true) }
    var asWallpaper by remember { mutableStateOf(offerWallpaper) }
    var busy by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var shown by remember { mutableStateOf(IntSize(1, 1)) }

    DisposableEffect(Unit) {
        onDispose {
            undo.forEach { it.recycle() }
            undo.clear()
        }
    }

    fun keepStep() {
        if (undo.size >= UNDO_STEPS) undo.removeAt(0).recycle()
        undo.add(painted.copy(Bitmap.Config.ARGB_8888, false))
    }

    fun findSubject(undoable: Boolean) {
        if (busy) return
        if (undoable) keepStep()
        busy = true
        status = context.getString(R.string.ls_finding_subject)
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                // The model sees the whole photo; the mask comes back at the editing size.
                LockStudioAiSegmenter.segmentSubject(
                    context = context,
                    source = work,
                    outWidth = painted.width,
                    outHeight = painted.height,
                )
            }
            when (result) {
                is LockStudioAiSegmenter.Result.Success -> {
                    painted.replaceWith(result.maskBitmap)
                    result.maskBitmap.recycle()
                    tick++
                    status = context.getString(R.string.ls_subject_found_in, (result.elapsedMs + 50) / 100 / 10f)
                }
                is LockStudioAiSegmenter.Result.Failure -> status = result.message
            }
            busy = false
        }
    }

    LaunchedEffect(search) {
        if (search) findSubject(undoable = false)
    }

    fun toMask(at: Offset): Offset = Offset(
        at.x / shown.width.coerceAtLeast(1) * painted.width,
        at.y / shown.height.coerceAtLeast(1) * painted.height,
    )

    fun strokeSize(): Float = brush * 2f * painted.width / shown.width.coerceAtLeast(1)

    // Smart edge: the stroke is drawn into its own layer, then the mask under it is snapped to
    // the photo's edges when the finger lifts.
    var smartStroke by remember { mutableStateOf<Bitmap?>(null) }
    val smartBounds = remember { RectF() }

    fun paint(from: Offset, to: Offset) {
        val a = toMask(from)
        val b = toMask(to)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = strokeSize()
            color = AndroidColor.WHITE
        }
        when (tool) {
            CutoutTool.SMART -> {
                val layer = smartStroke ?: return
                AndroidCanvas(layer).drawLine(a.x, a.y, b.x, b.y, stroke)
                val r = stroke.strokeWidth
                smartBounds.union(min(a.x, b.x) - r, min(a.y, b.y) - r, max(a.x, b.x) + r, max(a.y, b.y) + r)
            }
            CutoutTool.REMOVE -> {
                stroke.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                AndroidCanvas(painted).drawLine(a.x, a.y, b.x, b.y, stroke)
            }
            else -> AndroidCanvas(painted).drawLine(a.x, a.y, b.x, b.y, stroke)
        }
        tick++
    }

    fun finishSmartStroke() {
        val layer = smartStroke ?: return
        smartStroke = null
        val bounds = RectF(smartBounds)
        smartBounds.setEmpty()
        if (bounds.isEmpty) {
            layer.recycle()
            return
        }
        val radius = (strokeSize() / 6f).roundToInt().coerceIn(3, 12)
        busy = true
        scope.launch {
            withContext(Dispatchers.Default) { snapToEdges(painted, layer, luma, bounds, radius) }
            layer.recycle()
            tick++
            busy = false
        }
    }

    fun cancel() {
        if (undo.isNotEmpty()) asking = true else onCancel()
    }

    BackHandler { cancel() }

    val photoImage = remember(work) { work.asImageBitmap() }
    val paintedImage = remember(tick, painted) { painted.asImageBitmap() }
    val strokeImage = remember(tick, smartStroke) { smartStroke?.asImageBitmap() }
    val about = stringResource(R.string.ls_mask_status)
    val grounds = rememberGrounds()

    Box(Modifier.fillMaxSize()) {
        ZeroOnePage(
            title = stringResource(R.string.ls_refine_cutout),
            onBack = { cancel() },
            bottomPadding = 104.dp,
            actions = {
                ZeroOneBarButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = stringResource(R.string.ls_undo),
                    enabled = undo.isNotEmpty() && !busy,
                ) {
                    val last = undo.removeAt(undo.lastIndex)
                    painted.replaceWith(last)
                    last.recycle()
                    tick++
                }
            },
            hero = {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.5f).dp)
                        .aspectRatio(work.width.toFloat() / work.height)
                        .clip(RoundedCornerShape(26.dp))
                        .onSizeChanged { shown = it }
                        .semantics { contentDescription = about }
                        .pointerInput(tool, brush, similar, busy) {
                            if (busy) return@pointerInput
                            if (tool == CutoutTool.FILL) {
                                detectTapGestures { at ->
                                    val m = toMask(at)
                                    keepStep()
                                    busy = true
                                    scope.launch {
                                        withContext(Dispatchers.Default) {
                                            floodFillMask(work, painted, m.x.toInt(), m.y.toInt(), similar.toInt())
                                        }
                                        tick++
                                        busy = false
                                    }
                                }
                            } else {
                                var last = Offset.Zero
                                detectDragGestures(
                                    onDragStart = { start ->
                                        keepStep()
                                        if (tool == CutoutTool.SMART) {
                                            smartStroke?.recycle()
                                            smartBounds.setEmpty()
                                            smartStroke = Bitmap.createBitmap(painted.width, painted.height, Bitmap.Config.ALPHA_8)
                                        }
                                        last = start
                                        paint(start, start)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        paint(last, change.position)
                                        last = change.position
                                    },
                                    onDragEnd = { finishSmartStroke() },
                                    onDragCancel = { finishSmartStroke() },
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(photoImage, null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    if (marks) {
                        // A layer of its own: what is kept is cut out of the dark, not out of the photo
                        Canvas(
                            Modifier.fillMaxSize().graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                            },
                        ) {
                            drawRect(BEHIND)
                            drawImage(
                                paintedImage,
                                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                                blendMode = BlendMode.DstOut,
                            )
                        }
                    }
                    strokeImage?.let {
                        Image(
                            it,
                            null,
                            contentScale = ContentScale.FillBounds,
                            colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (sizing) {
                        Box(
                            Modifier
                                .size(with(density) { (brush * 2f).toDp() })
                                .border(1.dp, Color.Black.copy(alpha = 0.5f), CircleShape)
                                .padding(1.dp)
                                .border(2.dp, Color.White, CircleShape),
                        )
                    }
                    if (busy) CircularProgressIndicator(color = Color.White)
                }
                FieldText(
                    status ?: about,
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 14.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            },
        ) {
            item(key = "tool") {
                Column {
                    SectionTitle(stringResource(R.string.ls_tool))
                    ZeroOneChoiceGrid(
                        choices = listOf(
                            ZeroOneChoice(CutoutTool.SMART, stringResource(R.string.ls_smart_edge), icon = Icons.Rounded.AutoFixHigh),
                            ZeroOneChoice(CutoutTool.KEEP, stringResource(R.string.ls_keep), icon = Icons.Rounded.Brush),
                            ZeroOneChoice(CutoutTool.REMOVE, stringResource(R.string.ls_remove), icon = Icons.Rounded.CleaningServices),
                            ZeroOneChoice(CutoutTool.FILL, stringResource(R.string.ls_tap_remove), icon = Icons.Rounded.FormatColorFill),
                        ),
                        selected = tool,
                        columns = 4,
                        ground = grounds.row,
                        toast = false,
                    ) { tool = it }
                    SectionNote(
                        stringResource(
                            when (tool) {
                                CutoutTool.SMART -> R.string.ls_smart_edge_help
                                CutoutTool.KEEP -> R.string.ls_keep_help
                                CutoutTool.REMOVE -> R.string.ls_remove_help
                                CutoutTool.FILL -> R.string.ls_tap_remove_help
                            },
                        ),
                    )
                }
            }
            item(key = "brush") {
                Section(null) {
                    if (tool == CutoutTool.FILL) {
                        ZeroOneSliderRow(
                            title = stringResource(R.string.ls_how_similar),
                            valueText = "${similar.roundToInt()}%",
                            value = similar,
                            range = 5f..100f,
                        ) { similar = it }
                    } else {
                        ZeroOneSliderRow(
                            title = stringResource(R.string.ls_brush_size),
                            valueText = "${(brush / 80f * 100).roundToInt()}%",
                            value = brush,
                            range = 8f..80f,
                            onFinished = { sizing = false },
                        ) {
                            sizing = true
                            brush = it
                        }
                    }
                    ZeroOneSwitchRow(
                        title = stringResource(R.string.ls_show_marks),
                        summary = stringResource(R.string.ls_marks_about),
                        checked = marks,
                        onCheckedChange = { marks = it },
                    )
                    if (offerWallpaper) {
                        ZeroOneSwitchRow(
                            title = stringResource(R.string.ls_set_photo_as_lock_wallpaper),
                            checked = asWallpaper,
                            onCheckedChange = { asWallpaper = it },
                        )
                    }
                }
            }
            item(key = "again") {
                Section(stringResource(R.string.ls_start_over)) {
                    ZeroOneRow(
                        title = stringResource(R.string.ls_find_subject_again),
                        summary = stringResource(R.string.ls_find_again_about),
                        icon = Icons.Rounded.AutoAwesome,
                        enabled = !busy,
                        chevron = null,
                    ) { findSubject(undoable = true) }
                    ZeroOneRow(
                        title = stringResource(R.string.ls_invert),
                        summary = stringResource(R.string.ls_invert_about),
                        icon = Icons.Rounded.InvertColors,
                        enabled = !busy,
                        chevron = null,
                    ) {
                        keepStep()
                        invertAlphaMask(painted)
                        tick++
                    }
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Gradient.verticalGradient(
                        0f to grounds.page.copy(alpha = 0f),
                        0.4f to grounds.page.copy(alpha = 0.94f),
                        1f to grounds.page,
                    ),
                )
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(Modifier.widthIn(max = 616.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { cancel() }, modifier = Modifier.weight(1f).heightIn(min = 54.dp)) {
                    Text(stringResource(R.string.ls_cancel))
                }
                Button(
                    onClick = { onSave(painted.copy(Bitmap.Config.ARGB_8888, false), asWallpaper) },
                    enabled = !busy,
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                ) { Text(stringResource(R.string.ls_save)) }
            }
        }
    }

    if (asking) {
        DiscardDialog(
            text = R.string.ls_discard_cutout,
            onKeep = { asking = false },
            onDiscard = {
                asking = false
                onCancel()
            },
        )
    }
}

private fun Bitmap.replaceWith(other: Bitmap) {
    val canvas = AndroidCanvas(this)
    canvas.drawColor(AndroidColor.TRANSPARENT, PorterDuff.Mode.CLEAR)
    canvas.drawBitmap(other, 0f, 0f, null)
}

/**
 * Snaps the mask to the photo's edges under [stroke] (an ALPHA_8 layer the size of [mask]):
 * a guided filter of the mask, guided by [luma], blended in by the stroke's coverage.
 */
private fun snapToEdges(mask: Bitmap, stroke: Bitmap, luma: FloatArray, bounds: RectF, radius: Int) {
    val w = mask.width
    val h = mask.height
    val pad = radius * 2 + 2
    val x0 = (bounds.left.toInt() - pad).coerceIn(0, w - 1)
    val y0 = (bounds.top.toInt() - pad).coerceIn(0, h - 1)
    val x1 = (bounds.right.toInt() + pad).coerceIn(x0 + 1, w)
    val y1 = (bounds.bottom.toInt() + pad).coerceIn(y0 + 1, h)
    val bw = x1 - x0
    val bh = y1 - y0
    val maskPx = IntArray(bw * bh)
    mask.getPixels(maskPx, 0, bw, x0, y0, bw, bh)
    val strokePx = IntArray(bw * bh)
    stroke.copy(Bitmap.Config.ARGB_8888, false).let {
        it.getPixels(strokePx, 0, bw, x0, y0, bw, bh)
        it.recycle()
    }
    val guide = FloatArray(bw * bh)
    val src = FloatArray(bw * bh)
    for (y in 0 until bh) {
        for (x in 0 until bw) {
            val i = y * bw + x
            guide[i] = luma[(y + y0) * w + x + x0]
            src[i] = (maskPx[i] ushr 24) / 255f
        }
    }
    val snapped = LockStudioAiSegmenter.guidedFilter(guide, src, bw, bh, radius, 4e-4f)
    for (i in maskPx.indices) {
        val k = (strokePx[i] ushr 24) / 255f
        if (k <= 0f) continue
        val t = ((snapped[i] - 0.3f) / 0.4f).coerceIn(0f, 1f)
        val edge = t * t * (3f - 2f * t)
        val a = (src[i] * (1f - k) + edge * k).coerceIn(0f, 1f)
        maskPx[i] = ((a * 255f + 0.5f).toInt() shl 24) or 0x00FFFFFF
    }
    mask.setPixels(maskPx, 0, bw, x0, y0, bw, bh)
}

private fun extractAlphaMask(input: Bitmap, targetW: Int, targetH: Int): Bitmap {
    val scaled = if (input.width == targetW && input.height == targetH) {
        input
    } else {
        Bitmap.createScaledBitmap(input, targetW, targetH, true)
    }
    val pixels = IntArray(targetW * targetH)
    scaled.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
    if (scaled !== input) scaled.recycle()
    for (i in pixels.indices) {
        val a = pixels[i] ushr 24
        pixels[i] = AndroidColor.argb(a, 255, 255, 255)
    }
    return Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
    }
}

private fun invertAlphaMask(mask: Bitmap) {
    val w = mask.width
    val h = mask.height
    val pixels = IntArray(w * h)
    mask.getPixels(pixels, 0, w, 0, 0, w, h)
    for (i in pixels.indices) {
        val a = pixels[i] ushr 24
        pixels[i] = ((255 - a) shl 24) or 0x00FFFFFF
    }
    mask.setPixels(pixels, 0, w, 0, 0, w, h)
}

/** Takes an area of similar colour, from a tap outwards, out of the mask. */
private fun floodFillMask(
    source: Bitmap,
    mask: Bitmap,
    startX: Int,
    startY: Int,
    tolerance: Int,
) {
    val w = source.width
    val h = source.height
    if (startX !in 0 until w || startY !in 0 until h) return

    val srcPx = IntArray(w * h)
    val maskPx = IntArray(w * h)
    source.getPixels(srcPx, 0, w, 0, 0, w, h)
    mask.getPixels(maskPx, 0, w, 0, 0, w, h)

    val seed = srcPx[startY * w + startX]
    val sr = AndroidColor.red(seed)
    val sg = AndroidColor.green(seed)
    val sb = AndroidColor.blue(seed)

    val visited = BooleanArray(w * h)
    val queue = IntArray(w * h)
    var head = 0
    var tail = 0
    val startIdx = startY * w + startX
    visited[startIdx] = true
    queue[tail++] = startIdx

    val tol = tolerance.coerceIn(5, 140)
    fun tryAdd(n: Int) {
        if (visited[n]) return
        val c = srcPx[n]
        if (abs(AndroidColor.red(c) - sr) <= tol && abs(AndroidColor.green(c) - sg) <= tol && abs(AndroidColor.blue(c) - sb) <= tol) {
            visited[n] = true
            queue[tail++] = n
        }
    }
    while (head < tail) {
        val idx = queue[head++]
        maskPx[idx] = AndroidColor.TRANSPARENT
        val x = idx % w
        if (x > 0) tryAdd(idx - 1)
        if (x + 1 < w) tryAdd(idx + 1)
        if (idx >= w) tryAdd(idx - w)
        if (idx + w < w * h) tryAdd(idx + w)
    }
    mask.setPixels(maskPx, 0, w, 0, 0, w, h)
}
