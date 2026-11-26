package io.github.rehaancubess.joyframe.render

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLSurfaceView
import android.os.PowerManager
import android.util.Log
import android.view.Choreographer
import android.view.View
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import io.github.rehaancubess.joyframe.render.gl.*
import io.github.rehaancubess.joyframe.render.gpu.GpuSceneFrame
import io.github.rehaancubess.joyframe.render.gpu.PackedColor
import java.util.concurrent.locks.ReentrantLock
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10
import kotlin.concurrent.withLock
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
actual fun GameView(frame: GpuSceneFrame, modifier: Modifier, active: Boolean, options: GameViewOptions,
                    onFirstFrame: () -> Unit) {
    SplitGameView(listOf(frame), modifier, active, options = options, onFirstFrame = onFirstFrame)
}

/**
 * The GL thread runs on its own and draws the newest published frame. Composition only publishes;
 * it never pumps the renderer. Chaining the two into one serial path is what held the source game at
 * 39-60 fps on a mid-range phone even though each side fitted in half a frame on its own.
 */
@Composable
actual fun SplitGameView(frames: List<GpuSceneFrame>, modifier: Modifier, active: Boolean, gutter: PackedColor,
                         gapDp: Float, options: GameViewOptions, onFirstFrame: () -> Unit) {
    require(frames.size in 1..SplitLayout.MAX_PANES) { "SplitGameView needs 1 to ${SplitLayout.MAX_PANES} frames" }
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val renderer = remember { SceneRenderer(frames, options.shadowMapSize) }
    val view = remember { SceneSurface(context, renderer, options.msaaSamples) }
    val firstFrame by rememberUpdatedState(onFirstFrame)
    DisposableEffect(renderer) {
        // The GL thread says when it has drawn; the UI thread hears it, unless the view has gone by then.
        var live = true
        renderer.onFirstFrame = { view.post { if (live) firstFrame() } }
        onDispose { live = false; renderer.onFirstFrame = null }
    }
    SideEffect {
        view.options = options
        // The buffer is scaled, so the gutter is too.
        renderer.publish(frames, gutter, (gapDp * density * options.renderScale).roundToInt())
    }
    // The display's vsync, so each published frame can be given the vsync it should be shown on.
    DisposableEffect(renderer) {
        val choreographer = Choreographer.getInstance()
        var live = true
        val tick = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!live) return
                val hz = view.display?.refreshRate ?: 60f
                renderer.vsync(frameTimeNanos, (1_000_000_000.0 / hz.coerceIn(24f, 240f)).toLong())
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(tick)
        onDispose { live = false; choreographer.removeFrameCallback(tick) }
    }
    DisposableEffect(view, active) {
        if (active) view.onResume() else { renderer.wake(); view.onPause() }
        onDispose { renderer.wake(); view.onPause() }
    }
    DisposableEffect(view, options.holdSixtyHz, options.sustainedPerformance) {
        val restore = listOfNotNull(
            if (options.holdSixtyHz) SixtyHz.hold(view) else null,
            if (options.sustainedPerformance) SustainedPerformance.hold(view) else null,
        )
        onDispose { restore.forEach { it() } }
    }
    AndroidView(factory = { view }, modifier = modifier)
}

private class SceneSurface(context: Context, private val renderer: SceneRenderer, samples: Int) : GLSurfaceView(context) {
    var options = GameViewOptions.Default
        set(value) { if (field != value) { field = value; applySize() } }

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(MultisampleConfigChooser(samples))
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        applySize()
    }

    /** Resizes the surface buffer, not the view: the compositor upscales and touch stays at full size. */
    private fun applySize() {
        if (width <= 0 || height <= 0) return
        val (w, h) = options.renderSize(width, height)
        holder.setFixedSize(w, h)
    }
}

/**
 * RGB888 with a 16-bit depth buffer, as GLSurfaceView's default, plus [samples]x MSAA when the GPU
 * offers it. 4x by default ([GameViewOptions.msaaSamples]), as the other targets draw (iOS
 * `sampleCount`, the macOS offscreen renderbuffers, the browser's `antialias`). GLSurfaceView's
 * default config has no sample buffers, so without this every edge is a staircase, and a buffer scaled
 * by [GameViewOptions] stretches it further. On a Fire TV Stick (PowerVR GE8300) drawing 1600x900 for
 * a 1080p TV, 4x removed the jagged edges and still held 30 fps (see docs/verification.md).
 */
private class MultisampleConfigChooser(private val samples: Int) : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        if (samples > 1) {
            first(egl, display, intArrayOf(EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, samples))?.let {
                Log.i("Joyframe", "${samples}x MSAA")
                return it
            }
            Log.w("Joyframe", "No ${samples}x MSAA config; drawing without antialiasing")
        }
        return checkNotNull(first(egl, display, intArrayOf())) { "No OpenGL ES 3 config" }
    }

    private fun first(egl: EGL10, display: EGLDisplay, extra: IntArray): EGLConfig? {
        val attributes = intArrayOf(
            EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
        ) + extra + EGL10.EGL_NONE
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        if (!egl.eglChooseConfig(display, attributes, configs, 1, count) || count[0] == 0) return null
        return configs[0]
    }

    private companion object { const val EGL_OPENGL_ES3_BIT = 0x40 }
}

private class SceneRenderer(initial: List<GpuSceneFrame>, private val shadowMapSize: Int) : GLSurfaceView.Renderer {
    private val lock = ReentrantLock()
    private val arrived = lock.newCondition()
    private var frames = initial
    private var gutter = SplitLayout.DefaultGutter
    private var gapPixels = 0
    private var published = 0L
    // Starts behind so the first draw takes the opening frame without waiting.
    private var taken = -1L
    private var woken = false
    private var backend: GlSceneBackend? = null
    private var width = 1
    private var height = 1
    /** Called on the GL thread after the first frame is drawn, once. */
    @Volatile var onFirstFrame: (() -> Unit)? = null
    private var drawn = false

    // ---- frame pacing
    // A game that publishes every other vsync (30 fps on a 60 Hz TV) used to have each frame shown as
    // soon as it was drawn: drawing time wanders across a vsync, so frames landed 33, 50, 33, 17 ms
    // apart, which stutters even at an average of 30 fps (measured on a Fire TV Stick 4K Max). Each
    // frame now carries the vsync it should be shown on, evenly spaced at the rate the game publishes,
    // and EGL_ANDROID_presentation_time holds it back to that vsync if it is ready early.
    @Volatile private var vsyncAt = 0L
    @Volatile private var period = 16_666_667L
    /** Vsyncs between publishes, recent first: their median is the game's cadence. */
    private val gaps = IntArray(9) { 1 }
    private var gapIndex = 0
    private var lastSlot = 0L
    private var lastTarget = 0L
    /** When the newest published frame should be shown; 0 for as soon as it is drawn. */
    private var target = 0L
    private var presentation: Boolean? = null

    /** The main thread's latest vsync and the display's period. */
    fun vsync(frameTimeNanos: Long, periodNanos: Long) { vsyncAt = frameTimeNanos; period = periodNanos }

    private fun schedule(now: Long): Long {
        val p = period; val v = vsyncAt
        if (v == 0L) return 0L
        // The vsync this frame was published in.
        val slot = v + Math.floorDiv(now - v, p) * p
        if (lastSlot != 0L) {
            gaps[gapIndex] = ((slot - lastSlot + p / 2) / p).toInt().coerceIn(1, 4)
            gapIndex = (gapIndex + 1) % gaps.size
        }
        lastSlot = slot
        val cadence = gaps.sorted()[gaps.size / 2].toLong()
        // Evenly spaced after the last one, one vsync later than the earliest it could be shown: a TV
        // stick's GPU needs most of a 30 fps frame, and without that vsync of headroom about one frame
        // in nine slipped a vsync and the next caught up (33/50/17 ms). After a long stall, start the
        // spacing again from here.
        val lead = (cadence + if (cadence > 1) 1 else 0) * p
        var next = if (lastTarget == 0L) slot + lead else maxOf(lastTarget + cadence * p, slot + p)
        if (next > slot + lead + p) next = slot + lead
        lastTarget = next
        return next
    }

    fun publish(next: List<GpuSceneFrame>, gutter: PackedColor, gapPixels: Int) = lock.withLock {
        frames = next; this.gutter = gutter; this.gapPixels = gapPixels
        published++
        target = schedule(System.nanoTime())
        arrived.signal()
    }

    /** Lets a waiting draw return at once, so pausing or tearing down is not held up. */
    fun wake() = lock.withLock { woken = true; arrived.signalAll() }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        backend = GlSceneBackend.create(AndroidGl(), GlslDialect.Es300)?.also { it.shadowMapSize = shadowMapSize }
        presentation = null
    }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { this.width = width; this.height = height }
    override fun onDrawFrame(gl: GL10?) {
        // Wait briefly for a newer frame; while nothing moves this bounds the redraw rate instead of spinning.
        var fresh = false
        var showAt = 0L
        val (current, colour, gap) = lock.withLock {
            var remaining = MAX_WAIT_NANOS
            try {
                while (published == taken && !woken && remaining > 0L) remaining = arrived.awaitNanos(remaining)
            } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
            woken = false
            fresh = taken != published
            taken = published
            showAt = target
            Triple(frames, gutter, gapPixels)
        }
        val backend = backend ?: return
        backend.renderPanes(current, width.coerceAtLeast(1), height.coerceAtLeast(1), colour, gap)
        // Half a period early, so the compositor takes it on that vsync and not the one after.
        if (fresh && showAt != 0L) present(showAt - period / 2)
        if (!drawn) onFirstFrame?.let { drawn = true; it() }
    }

    /** Asks for this frame to be shown no earlier than [atNanos] (System.nanoTime), where EGL supports it. */
    private fun present(atNanos: Long) {
        val display = EGL14.eglGetCurrentDisplay()
        if (presentation == null) presentation = display != EGL14.EGL_NO_DISPLAY &&
            EGL14.eglQueryString(display, EGL14.EGL_EXTENSIONS)?.contains("EGL_ANDROID_presentation_time") == true
        if (presentation != true) return
        // Never ask for a time already gone: that is "as soon as possible" anyway.
        if (atNanos <= System.nanoTime()) return
        EGLExt.eglPresentationTimeANDROID(display, EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW), atNanos)
    }

    private companion object { const val MAX_WAIT_NANOS = 50_000_000L }
}

/** Asks for the panel's own 60 Hz mode while the view is on screen; panels already near 60 Hz, or without such a mode, are left alone. */
private object SixtyHz {
    fun hold(view: View): (() -> Unit)? {
        val window = view.context.findActivity()?.window ?: return null
        @Suppress("DEPRECATION")
        val display = view.display ?: window.windowManager.defaultDisplay ?: return null
        val current = display.mode
        // Already about 60 Hz, as a TV at 59.94 is: switching to an exact 60 makes the TV re-sync over
        // HDMI and show black for a second or two.
        if (abs(current.refreshRate - 60f) < 1f) return null
        val target = display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .minByOrNull { abs(it.refreshRate - 60f) }
            ?.takeIf { abs(it.refreshRate - 60f) < 1f } ?: return null
        val previous = window.attributes.preferredDisplayModeId
        if (previous == target.modeId) return null
        window.attributes = window.attributes.apply { preferredDisplayModeId = target.modeId }
        return { window.attributes = window.attributes.apply { preferredDisplayModeId = previous } }
    }
}

/** Sustained performance mode where the device supports it, restored when the view leaves. */
private object SustainedPerformance {
    fun hold(view: View): (() -> Unit)? {
        val window = view.context.findActivity()?.window ?: return null
        val power = view.context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
        if (!power.isSustainedPerformanceModeSupported) return null
        window.setSustainedPerformanceMode(true)
        return { window.setSustainedPerformanceMode(false) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
