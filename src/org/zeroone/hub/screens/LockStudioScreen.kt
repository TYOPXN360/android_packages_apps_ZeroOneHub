/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.zeroone.hub.R
import org.zeroone.hub.data.LockStudioAiSegmenter
import org.zeroone.hub.data.LockStudioConfig
import org.zeroone.hub.data.LockStudioConst
import org.zeroone.hub.data.LockStudioStore
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.StatusBarIcons
import org.zeroone.support.expressive.ZeroOneToastState
import org.zeroone.support.expressive.rememberHaptic

/** Steps of one slider closer together than this are one step to undo. */
private const val SAME_DRAG_MS = 650L
private const val UNDO_STEPS = 20
private const val NAME_LENGTH = 40

/**
 * Saves the config off the main thread, and only once a slider or a drag comes to rest. SystemUI
 * reads the whole config again after every save, so saving each step made both of them stutter.
 */
private class ConfigSaver(private val context: Context, private val scope: CoroutineScope) {
    private val lock = Any()
    private var latest: LockStudioConfig? = null
    private var job: Job? = null

    fun save(config: LockStudioConfig) {
        synchronized(lock) { latest = config }
        job?.cancel()
        job = scope.launch {
            delay(SAVE_DELAY_MS)
            withContext(Dispatchers.IO) { write() }
        }
    }

    /** Writes what is still waiting, now. For leaving the editor or the screen. */
    fun flush() {
        job?.cancel()
        write()
    }

    private fun write() = synchronized(lock) {
        latest?.let { LockStudioStore.saveConfig(context, it) }
        latest = null
    }

    private companion object {
        const val SAVE_DELAY_MS = 150L
    }
}

@Composable
private fun rememberLiveStudioGyro(active: Boolean): State<Offset> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(context, active) {
        if (!active) {
            tilt.value = Offset.Zero
            return@DisposableEffect onDispose {}
        }
        val sm = context.getSystemService(SensorManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }
        var smoothX = 0f
        var smoothY = 0f
        var refX = 0f
        var refY = 0f
        var initialized = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                val gy = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
                if (!initialized) {
                    refX = gx
                    refY = gy
                    initialized = true
                } else {
                    refX += (gx - refX) * 0.015f
                    refY += (gy - refY) * 0.015f
                }
                val dx = ((gx - refX) * 2.2f).coerceIn(-1f, 1f)
                val dy = ((gy - refY) * 2.2f).coerceIn(-1f, 1f)
                smoothX += (dx - smoothX) * 0.16f
                smoothY += (dy - smoothY) * 0.16f
                tilt.value = Offset(smoothX, smoothY)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        runCatching {
            sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            runCatching { sm.unregisterListener(listener) }
        }
    }
    return tilt
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** White icons at both edges of the display, for as long as a photo is behind them. */
@Composable
private fun LightBarIcons() {
    val context = LocalContext.current
    StatusBarIcons(Color.Black)
    DisposableEffect(context) {
        val bars = context.activity()?.window?.insetsController
        val buttons = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        val before = (bars?.systemBarsAppearance ?: 0) and buttons
        bars?.setSystemBarsAppearance(0, buttons)
        onDispose { bars?.setSystemBarsAppearance(before, buttons) }
    }
}

/** A photo whose subject is cut out by hand. */
private class CutoutJob(val photo: Bitmap, val mask: Bitmap?, val search: Boolean, val offerWallpaper: Boolean)

/**
 * Lock Studio: the lock screen over the whole display, first to choose a style and then to change it.
 * Both are the same picture with another panel at the bottom. Every change is on the real lock screen
 * right away; Cancel and Undo bring back what was there before.
 */
@Composable
fun LockStudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    val window = LocalView.current
    val density = LocalDensity.current.density
    // The toast of the page would lie on the buttons of the panel
    val toast = remember { ZeroOneToastState() }

    var config by remember { mutableStateOf(LockStudioStore.loadConfig(context)) }
    var undo by remember { mutableStateOf<List<LockStudioConfig>>(emptyList()) }
    var lastDrag by remember { mutableStateOf<String?>(null) }
    var lastStepMs by remember { mutableLongStateOf(0L) }

    // The editor, with the lock screen as it was before and as it was right after opening
    var editing by remember { mutableStateOf(false) }
    var before by remember { mutableStateOf(config) }
    var opened by remember { mutableStateOf(config) }
    var tool by remember { mutableStateOf(StudioTool.CLOCK) }
    // The control last used of each tool, by its label
    val openParts = remember { mutableStateMapOf<StudioTool, Int>() }
    var view by remember { mutableStateOf(StudioView.LOCK) }
    var whole by remember { mutableStateOf(false) }
    var tried by remember { mutableFloatStateOf(0f) }
    var dialog by remember { mutableStateOf<StudioDialog?>(null) }
    var cutout by remember { mutableStateOf<CutoutJob?>(null) }

    var wallpaper by remember { mutableStateOf<Bitmap?>(null) }
    var wallpaperImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var subject by remember { mutableStateOf<Bitmap?>(null) }
    var subjectImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var palette by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var mood by remember { mutableStateOf<Int?>(null) }
    var shade by remember { mutableFloatStateOf(0f) }
    var stale by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var nothingFound by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }

    // The lock screen's own size: the preview, Auto-fit and the cutout all work in it.
    val screen = remember(context) {
        val b = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        IntSize(b.width().coerceAtLeast(1), b.height().coerceAtLeast(1))
    }
    val aspect = screen.width.toFloat() / screen.height
    val smallWallpaper = rememberSmall(wallpaperImage)
    val pager = rememberPagerState(pageCount = { STUDIO_STYLES.size + 1 })

    // Never read here: the sensor would recompose the whole screen many times a second.
    val liveTilt = rememberLiveStudioGyro(active = editing && tried == 0f && view != StudioView.ALWAYS_ON)
    val clockDrag = remember { LockStudioClockDrag() }
    val saver = remember(context) { ConfigSaver(context.applicationContext, scope) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(context, lifecycleOwner) {
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reload++
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                saver.flush()
            }
        }
        val wallpaperReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                reload++
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        runCatching {
            context.registerReceiver(
                wallpaperReceiver,
                IntentFilter(Intent.ACTION_WALLPAPER_CHANGED),
                Context.RECEIVER_NOT_EXPORTED,
            )
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            runCatching { context.unregisterReceiver(wallpaperReceiver) }
            saver.flush()
            LockStudioAiSegmenter.release()
        }
    }

    LaunchedEffect(reload) {
        withContext(Dispatchers.IO) {
            val largest = LockStudioStore.nativeMaxDim(context)
            val photo = LockStudioStore.loadLockscreenWallpaper(context, largest)
            val old = LockStudioStore.isCutoutStaleForCurrentWallpaper(context, config)
            val cut = if (old) null else LockStudioStore.loadDepthSubjectBitmap(largest)
            val colors = photo?.let { LockStudioStore.extractWallpaperPalette(it) }
            val color = photo?.let { photoColor(it) }
            val top = photo?.let { topShade(it) } ?: 0f
            withContext(Dispatchers.Main) {
                wallpaper = photo
                wallpaperImage = photo?.asImageBitmap()
                subject = cut
                subjectImage = cut?.asImageBitmap()
                palette = colors
                mood = color
                shade = top
                stale = old
                nothingFound = false
            }
        }
    }

    fun say(text: String, takeBack: (() -> Unit)? = null) = toast.show(text, takeBack)

    fun put(next: LockStudioConfig) {
        config = next
        saver.save(next)
    }

    /** The cutout on the disk stays the newest one, whatever else is brought back. */
    fun bringBack(old: LockStudioConfig) = put(old.copy(depthWallpaperId = config.depthWallpaperId))

    fun update(drag: String? = null, undoable: Boolean = true, to: (LockStudioConfig) -> LockStudioConfig) {
        val old = config
        val next = to(old)
        if (next == old) return
        if (undoable) {
            val now = SystemClock.uptimeMillis()
            if (drag == null || drag != lastDrag || now - lastStepMs > SAME_DRAG_MS) {
                undo = (undo + old).takeLast(UNDO_STEPS)
            }
            lastDrag = drag
            lastStepMs = now
        }
        put(next)
    }

    val edit = StudioEdit { drag, seen, to ->
        view = seen
        update(drag) { old -> to(old).namedAfter(old) }
    }

    // ---------------------------------------------------------------------------------------
    // Keep the clock readable: measure the subject over the clock and fit the clock around it.
    // ---------------------------------------------------------------------------------------
    var subjectGrid by remember { mutableStateOf<LockStudioDepthFit.SubjectGrid?>(null) }
    var coverage by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(subject, config.depthScale, config.depthOffsetX, config.depthOffsetY) {
        val cut = subject
        subjectGrid = if (cut == null) null else withContext(Dispatchers.Default) {
            LockStudioDepthFit.buildGrid(
                subject = cut,
                screenW = screen.width,
                screenH = screen.height,
                depthScale = config.depthScale,
                depthOffsetX = config.depthOffsetX,
                depthOffsetY = config.depthOffsetY,
            )
        }
    }
    val fitInputs = listOf<Any>(
        config.layout, config.scale, config.offsetX, config.offsetY, config.fontFamily,
        config.stretchX, config.lineHeightScale, config.showDate, config.datePosition,
        config.tagline.isNotBlank(), config.alignment, config.depthEnabled, config.depthFit,
        config.fitManual,
    )
    LaunchedEffect(subjectGrid, fitInputs) {
        val grid = subjectGrid
        if (grid == null || !config.depthEnabled) {
            coverage = 0f
            return@LaunchedEffect
        }
        delay(120)
        val base = config
        val w = screen.width.toFloat()
        val h = screen.height.toFloat()
        if (base.depthFit == LockStudioConst.FIT_AUTO && !base.fitManual) {
            val fit = withContext(Dispatchers.Default) { LockStudioDepthFit.fit(base, grid, w, h, density) }
            coverage = fit.coverage
            // A drag that started meanwhile decides the place itself.
            val changed = fit.dy != base.fitDy || fit.scale != base.fitScale || fit.front != base.fitFront
            if (changed && !clockDrag.active) {
                update(undoable = false) { it.copy(fitDy = fit.dy, fitScale = fit.scale, fitFront = fit.front) }
            }
        } else {
            coverage = withContext(Dispatchers.Default) {
                LockStudioDepthFit.coverage(base.copy(depthFit = LockStudioConst.FIT_OFF), grid, w, h, density)
            }
        }
    }

    // ---------------------------------------------------------------------------------------
    // Photos and cutouts
    // ---------------------------------------------------------------------------------------

    /** A new cutout is on the disk: it belongs to the wallpaper that is set now. */
    suspend fun useCutout() {
        val id = withContext(Dispatchers.IO) { LockStudioStore.getCurrentLockWallpaperId(context) }
        stale = false
        nothingFound = false
        update { it.copy(depthEnabled = true, depthWallpaperId = id, fitManual = false) }
        reload++
    }

    val pngPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val problem = withContext(Dispatchers.IO) { LockStudioStore.importTransparentPng(context, uri) }
            if (problem == null) {
                useCutout()
                say(context.getString(R.string.ls_depth_cutout_imported))
            } else {
                say(problem)
            }
        }
    }

    suspend fun showWallpaper(photo: Bitmap?, done: Int) {
        if (photo == null) {
            say(context.getString(R.string.ls_could_not_apply_selected_wallpaper))
            return
        }
        shade = withContext(Dispatchers.Default) { topShade(photo) }
        wallpaper = photo
        wallpaperImage = photo.asImageBitmap()
        subject = null
        subjectImage = null
        stale = false
        nothingFound = false
        val id = withContext(Dispatchers.IO) { LockStudioStore.getCurrentLockWallpaperId(context) }
        update(undoable = false) { it.copy(depthEnabled = false, depthWallpaperId = id) }
        palette = withContext(Dispatchers.Default) { LockStudioStore.extractWallpaperPalette(photo) }
        mood = withContext(Dispatchers.Default) { photoColor(photo) }
        say(context.getString(done))
    }

    val lockPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val photo = withContext(Dispatchers.IO) { LockStudioStore.applyWallpaperFromUri(context, uri, alsoHome = false) }
            showWallpaper(photo, R.string.ls_lockscreen_wallpaper_updated_ready_to)
        }
    }

    val bothPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val photo = withContext(Dispatchers.IO) { LockStudioStore.applyWallpaperFromUri(context, uri, alsoHome = true) }
            showWallpaper(photo, R.string.ls_home_lock_wallpaper_updated)
        }
    }

    val subjectPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val photo = withContext(Dispatchers.IO) {
                LockStudioStore.decodeUriBitmap(context, uri, LockStudioStore.nativeMaxDim(context))
            }
            if (photo != null) {
                cutout = CutoutJob(photo, mask = null, search = true, offerWallpaper = true)
            } else {
                say(context.getString(R.string.ls_could_not_load_selected_image))
            }
        }
    }

    fun findSubject() {
        val photo = wallpaper
        if (photo == null) {
            subjectPicker.launch(arrayOf("image/*"))
            return
        }
        if (busy) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.Default) { LockStudioAiSegmenter.segmentSubject(context, photo) }
            when (result) {
                is LockStudioAiSegmenter.Result.Success -> {
                    val saved = withContext(Dispatchers.IO) {
                        LockStudioStore.saveMaskedSubject(context, photo, result.maskBitmap, false)
                    }
                    result.maskBitmap.recycle()
                    if (saved) {
                        useCutout()
                        say(context.getString(R.string.ls_subject_found_in, (result.elapsedMs + 50) / 100 / 10f))
                    } else {
                        say(context.getString(R.string.ls_failed_to_save_ai_cutout))
                    }
                }
                is LockStudioAiSegmenter.Result.Failure -> {
                    nothingFound = true
                    say(result.message)
                }
            }
            busy = false
        }
    }

    fun saveCutout(job: CutoutJob, mask: Bitmap, asWallpaper: Boolean) {
        cutout = null
        busy = true
        scope.launch {
            val saved = withContext(Dispatchers.Default) {
                // The brush works on a smaller photo: snap its edges to this one at full size.
                val full = LockStudioAiSegmenter.refineMask(job.photo, mask)
                mask.recycle()
                LockStudioStore.saveMaskedSubject(context, job.photo, full, asWallpaper).also { full.recycle() }
            }
            busy = false
            if (saved) {
                useCutout()
                say(context.getString(R.string.ls_depth_cutout_saved))
            } else {
                say(context.getString(R.string.ls_failed_to_save_depth_cutout))
            }
        }
    }

    val depth = DepthActions(
        turn = { on -> if (on && subject == null) findSubject() else edit { it.copy(depthEnabled = on) } },
        refine = {
            val photo = wallpaper
            if (photo == null) {
                subjectPicker.launch(arrayOf("image/*"))
            } else {
                cutout = CutoutJob(photo, subject, search = subject == null, offerWallpaper = false)
            }
        },
        otherPhoto = { subjectPicker.launch(arrayOf("image/*")) },
        importPng = { pngPicker.launch(arrayOf("image/png")) },
        remove = {
            LockStudioStore.clearDepthFiles(context)
            update(undoable = false) { it.copy(depthEnabled = false) }
            reload++
        },
        tryTilt = { tried = it },
    )

    // ---------------------------------------------------------------------------------------
    // Styles, and going in and out of the editor
    // ---------------------------------------------------------------------------------------
    fun use(style: LockStudioConfig, said: String) {
        val old = config
        put(old.withStyleOf(style))
        // The same picture is on the first page now, so nothing has to move there
        scope.launch { pager.scrollToPage(0) }
        say(said) { bringBack(old) }
    }

    fun share(style: LockStudioConfig = config) {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("ZeroOne Lock Studio", style.encodeShareCode()))
        say(context.getString(R.string.ls_preset_code_copied))
    }

    fun takeCode(code: String): Boolean {
        val style = LockStudioConfig.decodeShareCode(code, currentEnabled = true, currentDepth = config.depthEnabled)
            ?.let { it.copy(presetName = it.presetName.trim().take(NAME_LENGTH).ifEmpty { "Custom" }) }
            ?: return false
        val said = context.getString(R.string.ls_imported, style.presetName)
        if (editing) {
            update { it.withStyleOf(style) }
            say(said)
        } else {
            use(style, said)
        }
        dialog = null
        return true
    }

    fun openEditor(style: LockStudioConfig?) {
        before = config
        val start = (style?.let { config.withStyleOf(it) } ?: config).copy(enabled = true)
        if (start != config) put(start)
        opened = start
        undo = emptyList()
        tool = StudioTool.CLOCK
        openParts.clear()
        view = StudioView.LOCK
        whole = false
        tried = 0f
        toast.clear()
        editing = true
    }

    fun closeEditor(keep: Boolean) {
        val old = before
        val changed = config.ownPart() != old.ownPart() || config.enabled != old.enabled
        editing = false
        dialog = null
        toast.clear()
        if (!keep && changed) bringBack(old)
        saver.flush()
        if (keep && changed) {
            say(context.getString(R.string.ls_saved_note)) { bringBack(old) }
            scope.launch { pager.scrollToPage(0) }
        }
    }

    fun leaveEditor() {
        if (config.ownPart() != opened.ownPart()) dialog = StudioDialog.DISCARD else closeEditor(keep = false)
    }

    BackHandler(enabled = editing) { if (whole) whole = false else leaveEditor() }

    val job = cutout
    if (job != null) {
        LockStudioCutout(
            photo = job.photo,
            mask = job.mask,
            search = job.search,
            offerWallpaper = job.offerWallpaper,
            onCancel = { cutout = null },
            onSave = { mask, asWallpaper -> saveCutout(job, mask, asWallpaper) },
        )
        return
    }

    LightBarIcons()
    if (editing) {
        val parts = when (tool) {
            StudioTool.CLOCK -> clockParts(config, aspect, edit)
            StudioTool.COLOR -> colorParts(config, aspect, palette, edit)
            StudioTool.DEPTH -> depthParts(config, subjectImage != null, nothingFound, busy, tried, depth, edit)
            StudioTool.PHOTO -> photoParts(
                config, smallWallpaper, aspect, onWallpaper = { dialog = StudioDialog.WALLPAPER }, edit = edit,
            )
            StudioTool.DETAILS -> detailsParts(config, edit)
        }
        val part = parts.firstOrNull { it.label == openParts[tool] } ?: parts.first()
        // Shown as what the open control is about, unless somebody looks at the whole of it
        LaunchedEffect(tool, part.label, whole) {
            tried = 0f
            if (!whole) view = part.view
        }
        StudioDark(mood) {
            LockStudioEditor(
                config = config,
                wallpaper = wallpaperImage,
                subject = subjectImage,
                shade = shade,
                tilt = { if (tried != 0f) Offset(tried, tried * 0.45f) else liveTilt.value },
                drag = clockDrag,
                tool = tool,
                onTool = { tool = it },
                parts = parts,
                part = part,
                onPart = { openParts[tool] = it.label },
                view = view,
                onView = { view = it },
                whole = whole,
                onWhole = { whole = it },
                // Auto-fit takes care of it by itself, unless the clock was placed by hand
                covered = (coverage * 100).roundToInt().takeIf {
                    config.depthEnabled && subjectImage != null && coverage > LockStudioDepthFit.MAX_COVER &&
                        (config.depthFit == LockStudioConst.FIT_OFF ||
                            config.depthFit == LockStudioConst.FIT_AUTO && config.fitManual)
                },
                onFit = { update { it.copy(depthFit = LockStudioConst.FIT_AUTO, fitManual = false) } },
                busy = busy,
                canUndo = undo.isNotEmpty(),
                onUndo = {
                    undo.lastOrNull()?.let {
                        undo = undo.dropLast(1)
                        lastDrag = null
                        bringBack(it)
                    }
                },
                onCancel = { leaveEditor() },
                onMore = { dialog = StudioDialog.MORE },
                onDone = { closeEditor(keep = true) },
                onPlaced = { x, y, scale ->
                    // What the person sees becomes their own placement; Auto-fit then only reports.
                    update {
                        it.copy(
                            offsetX = x,
                            offsetY = y,
                            scale = scale,
                            fitDy = 0f,
                            fitScale = 1f,
                            fitFront = false,
                            fitManual = it.depthEnabled && it.depthFit == LockStudioConst.FIT_AUTO,
                        )
                    }
                },
                onCentered = { window.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK) },
                onRecenter = {
                    haptic(Haptic.CLICK)
                    update { it.copy(offsetX = 0f, offsetY = -0.14f, fitManual = false) }
                },
                toast = toast,
            )
        }
    } else {
        StudioDark(mood) {
            LockStudioGallery(
                config = config,
                wallpaper = wallpaperImage,
                subject = subjectImage,
                shade = shade,
                aspect = aspect,
                pager = pager,
                stale = stale,
                busy = busy,
                toast = toast,
                onFindSubject = { findSubject() },
                onDismissStale = {
                    stale = false
                    LockStudioStore.clearDepthFiles(context)
                    update(undoable = false) { it.copy(depthEnabled = false) }
                },
                onBack = onBack,
                onWallpaper = { dialog = StudioDialog.WALLPAPER },
                onMore = { dialog = StudioDialog.GALLERY },
                onTurnOn = { update(undoable = false) { it.copy(enabled = true) } },
                onUse = { use(it, context.getString(R.string.ls_now_in_use, it.presetName)) },
                onCustomize = { openEditor(it) },
                onShare = { share() },
            )
        }
    }

    StudioDark(mood) {
        when (dialog) {
            StudioDialog.WALLPAPER -> WallpaperDialog(
                onLock = {
                    dialog = null
                    lockPicker.launch(arrayOf("image/*"))
                },
                onBoth = {
                    dialog = null
                    bothPicker.launch(arrayOf("image/*"))
                },
                onBrowse = {
                    dialog = null
                    val browse = Intent(Intent.ACTION_SET_WALLPAPER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching {
                        context.startActivity(Intent(browse).setPackage("com.google.android.apps.wallpaper"))
                    }.recoverCatching { context.startActivity(browse) }
                },
                onDismiss = { dialog = null },
            )
            StudioDialog.IMPORT -> ImportDialog(onApply = { takeCode(it) }, onDismiss = { dialog = null })
            StudioDialog.GALLERY -> GallerySheet(
                enabled = config.enabled,
                onEnabled = { on -> update(undoable = false) { it.copy(enabled = on) } },
                onShare = {
                    dialog = null
                    // The style that is shown, which may not be the one in use
                    val shown = STUDIO_STYLES.getOrNull(pager.currentPage - 1)
                    share(shown?.let { config.withStyleOf(it.config) } ?: config)
                },
                onImport = { dialog = StudioDialog.IMPORT },
                onDismiss = { dialog = null },
            )
            StudioDialog.MORE -> MoreSheet(
                onRemix = {
                    dialog = null
                    update { it.remixed() }
                },
                onShare = {
                    dialog = null
                    share()
                },
                onImport = { dialog = StudioDialog.IMPORT },
                onReset = {
                    dialog = null
                    update { it.withDefaults() }
                },
                onDismiss = { dialog = null },
            )
            StudioDialog.DISCARD -> DiscardDialog(
                text = R.string.ls_discard_text,
                onKeep = { dialog = null },
                onDiscard = { closeEditor(keep = false) },
            )
            null -> Unit
        }
    }
}
