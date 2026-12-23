package com.thunder.launcher.glass

import android.app.WallpaperManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ColorSpace
import android.graphics.LinearGradient
import android.graphics.HardwareRenderer
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.HardwareBuffer
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.SurfaceControl
import android.view.View
import android.view.ViewTreeObserver
import com.thunder.launcher.ModulePrefs
import com.thunder.launcher.PrefKeys
import com.thunder.launcher.internal.GlassLog
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import java.util.function.ObjIntConsumer

/**
 * The glass of the Thunder shade (ThunderSystemUI `ShadeGlass`), for the launcher: the screen behind the launcher window is
 * captured (own window excluded), blurred here and drawn through the same lens shader. No window blur is needed.
 *
 * The shade takes one picture per open. The launcher takes one per window: on first use, when a panel opens ([refresh]),
 * when the window gets focus again, after a rotation and when the wallpaper colours change.
 */
internal object LauncherGlass {

    private const val SCALE = 0.33f
    private const val PLATE_BLUR_DP = 8f
    private const val CLEAR_BLUR_DP = 2f
    private const val SHEET_BLUR_DP = 18f
    private const val SETTLE_MS = 600L
    private const val FIRST_MS = 50L
    private const val ROTATE_SETTLE_MS = 700L
    private const val MIN_GAP_MS = 500L
    private const val MAX_TRIES = 90

    private class Picture {
        var plate: Bitmap? = null
        var sheet: Bitmap? = null
        var plateShader: BitmapShader? = null
        var sheetShader: BitmapShader? = null
        var clear: Bitmap? = null
        var clearShader: BitmapShader? = null
        var generation = 0
        var lastGrab = 0L
        var width = 0
        var height = 0
        /** Views drawn with glass and where they were last: a moved view is drawn again. */
        val hosts = WeakHashMap<View, IntArray>()
    }

    private val main = Handler(Looper.getMainLooper())
    private val worker by lazy { Handler(HandlerThread("LauncherGlass").apply { start() }.looper) }
    /** Key = window root view. The value never holds the root strongly. */
    private val windows = WeakHashMap<View, Picture>()
    private var wallpaperHooked = false

    // ------------------------------------------------------------------ switches and tint

    /** Master switch `thunder_glass_enabled` and the surface switch (`folder`, `popup`, `music_widget`), all on by default. */
    fun active(surface: String): Boolean =
        ModulePrefs.boolean(PrefKeys.ENABLED, true) && ModulePrefs.boolean(surface, true)

    /** The veil over the glass: `<surface>_tint` percent if the user set it, else the default for light / dark. */
    fun veil(view: View, surface: String): Int {
        val night = (view.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val def = if (surface == PrefKeys.FOLDER) (if (night) 18f else 24f) else (if (night) 35f else 62f)
        val a = (ModulePrefs.float(surface + "_tint", def) * 2.55f).toInt().coerceIn(0, 255)
        return if (night) Color.argb(a, 18, 22, 31) else Color.argb(a, 255, 255, 255)
    }

    // ------------------------------------------------------------------ capture

    private fun picture(view: View): Picture {
        val root = view.rootView
        windows[root]?.let { return it }
        val p = Picture()
        windows[root] = p
        watch(root, p)
        hookWallpaper(root)
        grab(root, p, 0L)
        return p
    }

    /** A panel is opening: take a new picture for its window. */
    fun refresh(view: View) {
        if (!view.isAttachedToWindow) return
        val p = picture(view)
        if (SystemClock.uptimeMillis() - p.lastGrab >= MIN_GAP_MS) grab(view.rootView, p, 0L)
    }

    private fun watch(root: View, p: Picture) {
        val ref = WeakReference(root)
        val observer = root.viewTreeObserver
        val tmp = IntArray(2)
        observer.addOnPreDrawListener(ViewTreeObserver.OnPreDrawListener {
            for ((v, at) in p.hosts) {
                if (!v.isAttachedToWindow) continue
                v.getLocationOnScreen(tmp)
                if (tmp[0] != at[0] || tmp[1] != at[1]) { at[0] = tmp[0]; at[1] = tmp[1]; v.invalidate() }
            }
            val r = ref.get()
            if (r != null && p.width > 0 && (r.width != p.width || r.height != p.height)) {
                p.width = r.width
                p.height = r.height
                grab(r, p, ROTATE_SETTLE_MS)
            }
            true
        })
        observer.addOnWindowFocusChangeListener { focused ->
            val r = ref.get()
            // wait for the closing app animation: it is another layer and would end up in the picture
            // no picture yet: take one at once, a plain dock for 600 ms reads as "glass comes late"
            if (focused && r != null) grab(r, p, if (p.plate == null) FIRST_MS else SETTLE_MS)
        }
    }

    private fun hookWallpaper(root: View) {
        if (wallpaperHooked) return
        wallpaperHooked = true
        try {
            WallpaperManager.getInstance(root.context.applicationContext).addOnColorsChangedListener({ _, _ ->
                for ((r, p) in windows.entries.toList()) grab(r, p, SETTLE_MS)
            }, main)
        } catch (t: Throwable) {
            GlassLog.e("glass: wallpaper listener failed", t)
        }
    }

    private fun grab(root: View, p: Picture, delay: Long) {
        val gen = ++p.generation
        val ref = WeakReference(root)
        main.postDelayed({ ref.get()?.let { attempt(it, p, gen, 0) } }, delay)
    }

    private fun attempt(root: View, p: Picture, gen: Int, tries: Int) {
        if (gen != p.generation) return
        fun retry() {
            val ref = WeakReference(root)
            if (tries < MAX_TRIES) main.postDelayed({ ref.get()?.let { attempt(it, p, gen, tries + 1) } }, 32L)
        }
        // never capture while something else is on top of the launcher
        if (!root.isAttachedToWindow || root.width <= 0 || !root.hasWindowFocus()) { retry(); return }
        val d = root.resources.displayMetrics.density
        val displayId = root.display?.displayId ?: 0
        try {
            val impl = View::class.java.getMethod("getViewRootImpl").invoke(root)
            val surface = impl?.javaClass?.getMethod("getSurfaceControl")?.invoke(impl) as? SurfaceControl
            if (surface == null || !surface.isValid) { retry(); return }
            p.lastGrab = SystemClock.uptimeMillis()
            val rootRef = WeakReference(root)
            capture(displayId, surface) { shot ->
                worker.post {
                    try {
                        val plate = blur(shot, PLATE_BLUR_DP * d * SCALE)
                        val sheet = blur(shot, SHEET_BLUR_DP * d * SCALE)
                        val clear = blur(shot, CLEAR_BLUR_DP * d * SCALE)
                        main.post {
                            val r = rootRef.get()
                            if (gen != p.generation || r == null) return@post
                            val first = p.plate == null
                            p.plate = plate
                            p.sheet = sheet
                            p.plateShader = shaderOf(plate)
                            p.sheetShader = shaderOf(sheet)
                            p.clear = clear
                            p.clearShader = shaderOf(clear)
                            p.width = r.width
                            p.height = r.height
                            r.invalidate()
                            for (v in p.hosts.keys) v.invalidate()
                            // the quick first picture may hold a closing app: take a settled one after it
                            if (first) grab(r, p, SETTLE_MS)
                        }
                    } catch (t: Throwable) { GlassLog.e("glass: blur failed", t) }
                }
            }
        } catch (t: Throwable) { GlassLog.e("glass: capture failed", t) }
    }

    private fun shaderOf(b: Bitmap) =
        BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }

    private var pending: Any? = null

    private fun cls(suffix: String): Class<*> =
        try { Class.forName("android.window.ScreenCaptureInternal$suffix") }
        catch (_: ClassNotFoundException) { Class.forName("android.window.ScreenCapture$suffix") }

    /** Hidden API; needs READ_FRAME_BUFFER in the process we run in (the launcher). */
    private fun capture(displayId: Int, exclude: SurfaceControl, done: (Bitmap) -> Unit) {
        val consumer = ObjIntConsumer<Any?> { buffer, status ->
            if (buffer == null) { GlassLog.i("glass: no buffer, status $status"); return@ObjIntConsumer }
            try {
                val bmp = buffer.javaClass.getMethod("asBitmap").invoke(buffer) as? Bitmap
                (buffer.javaClass.getMethod("getHardwareBuffer").invoke(buffer) as? HardwareBuffer)?.close()
                if (bmp != null) done(bmp)
            } catch (t: Throwable) { GlassLog.e("glass: capture result failed", t) }
        }
        val listener = cls("\$ScreenCaptureListener").declaredConstructors
            .first { it.parameterTypes.singleOrNull() == ObjIntConsumer::class.java }
            .apply { isAccessible = true }.newInstance(consumer)
        pending = listener
        val builder = cls("\$CaptureArgs\$Builder").getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        fun set(name: String, value: Any) {
            builder.javaClass.methods.first { it.name == name && it.parameterTypes.size == 1 }.invoke(builder, value)
        }
        set("setFrameScale", SCALE)
        set("setExcludeLayers", arrayOf(exclude))
        val args = builder.javaClass.getMethod("build").invoke(builder)
        val wm = Class.forName("android.view.WindowManagerGlobal").getMethod("getWindowManagerService").invoke(null)!!
        wm.javaClass.methods.first { it.name == "captureDisplay" && it.parameterTypes.size == 3 }.invoke(wm, displayId, args, listener)
    }

    // ------------------------------------------------------------------ blur

    private val images = ArrayDeque<Pair<Image, ImageReader>>()

    private fun blur(src: Bitmap, radius: Float): Bitmap {
        val reader = ImageReader.newInstance(src.width, src.height, PixelFormat.RGBA_8888, 1,
            HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)
        val node = RenderNode("launcherBlur")
        node.setPosition(0, 0, src.width, src.height)
        node.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
        node.beginRecording().drawBitmap(src, 0f, 0f, null)
        node.endRecording()
        val r = HardwareRenderer()
        try {
            r.setSurface(reader.surface)
            r.setContentRoot(node)
            r.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            val image = reader.acquireLatestImage()!!
            val buffer = image.hardwareBuffer!!
            val out = Bitmap.wrapHardwareBuffer(buffer, ColorSpace.get(ColorSpace.Named.SRGB))!!
            buffer.close()
            images.addLast(image to reader)
            while (images.size > 9) images.removeFirst().let { it.first.close(); it.second.close() }
            return out
        } finally { r.destroy() }
    }

    // ------------------------------------------------------------------ draw

    private val lens by lazy {
        RuntimeShader("""
            uniform shader image;
            uniform float2 origin;
            uniform float2 size;
            uniform float4 radii;
            uniform float edge;
            uniform float rimWidth;
            float shape(float2 p) {
                float2 m = p - origin - size * 0.5;
                float radius = m.x < 0.0 ? (m.y < 0.0 ? radii.x : radii.w) : (m.y < 0.0 ? radii.y : radii.z);
                float2 q = abs(m) - (size * 0.5 - radius);
                return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
            }
            half4 main(float2 p) {
                float2 e = float2(1.0, 0.0);
                float d = shape(p);
                // inside the plate nothing bends and nothing shines: one sample and done (most pixels)
                if (d < -edge) {
                    half4 m = image.eval(p);
                    half ml = dot(m.rgb, half3(0.2126, 0.7152, 0.0722));
                    m.rgb = clamp(mix(half3(ml), m.rgb, 1.15), 0.0, 1.0) * (1.0 - mix(0.04, 0.34, smoothstep(0.45, 0.95, float(ml))));
                    m.a = 1.0;
                    return m;
                }
                float2 n = float2(shape(p + e.xy) - shape(p - e.xy), shape(p + e.yx) - shape(p - e.yx));
                n = n / max(length(n), 0.0001);
                float band = clamp(1.0 + d / max(edge, 1.0), 0.0, 1.0);
                float bend = band * band * band;
                float2 off = -n * edge * bend;
                half4 c;
                c.r = image.eval(p + off * 1.06).r;
                c.g = image.eval(p + off).g;
                c.b = image.eval(p + off * 0.94).b;
                c.a = 1.0;
                half luma = dot(c.rgb, half3(0.2126, 0.7152, 0.0722));
                c.rgb = clamp(mix(half3(luma), c.rgb, 1.15), 0.0, 1.0);
                // bright screens behind are pulled down more, so white icons and text stay readable
                c.rgb *= 1.0 - mix(0.04, 0.34, smoothstep(0.45, 0.95, float(luma)));
                float light = clamp(dot(n, float2(-0.55, -0.835)), 0.0, 1.0);
                // clear glass edge: bright from both diagonal ends, tinted by the colour behind it
                float back = clamp(dot(n, float2(0.55, 0.835)), 0.0, 1.0);
                float lit = smoothstep(-rimWidth, 0.0, d) * (0.30 + 0.55 * light + 0.40 * back) + bend * 0.14 * (light + back);
                half3 glow = mix(half3(1.0), clamp(c.rgb * 1.8, 0.0, 1.0), 0.35);
                c.rgb = mix(c.rgb, glow, half(clamp(lit, 0.0, 1.0)));
                return c;
            }
        """)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val sheetPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.25f) })
    }
    /** Edit mode sheets: most of the wallpaper's colour taken out, or a blue picture turns the whole sheet blue. */
    private val calmPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.45f) })
    }
    private val matrix = Matrix()
    private val path = Path()
    private val box = RectF()
    private val loc = IntArray(2)

    private fun place(view: View, p: Picture, shader: BitmapShader, bmp: Bitmap) {
        val at = p.hosts.getOrPut(view) { IntArray(2) }
        view.getLocationOnScreen(at)
        val m = view.resources.displayMetrics
        if ((bmp.width > bmp.height) == (m.widthPixels > m.heightPixels)) {
            matrix.setScale(1f / SCALE, 1f / SCALE)
            matrix.postTranslate(-at[0].toFloat(), -at[1].toFloat())
        } else {
            // the picture from before a rotation, shown until the new one arrives: center crop
            val k = maxOf(m.widthPixels / bmp.width.toFloat(), m.heightPixels / bmp.height.toFloat())
            matrix.setScale(k, k)
            matrix.postTranslate((m.widthPixels - bmp.width * k) / 2f - at[0], (m.heightPixels - bmp.height * k) / 2f - at[1])
        }
        shader.setLocalMatrix(matrix)
    }

    /**
     * Draws glass in [view]'s coordinates. [radii] = 8 values like Path.addRoundRect. [sheet] = the frosted panel of the
     * shade (strong blur), else the lens plate. The [tint] goes on top. False = no picture (yet) or a software canvas.
     */
    fun draw(view: View, c: Canvas, left: Float, top: Float, width: Float, height: Float, radii: FloatArray, tint: Int, sheet: Boolean, calm: Boolean = false, clear: Boolean = false): Boolean {
        if (!c.isHardwareAccelerated || width <= 0f || height <= 0f || !view.isAttachedToWindow) return false
        return try {
            val p = picture(view)
            val bmp = (if (sheet) p.sheet else if (clear) p.clear else p.plate) ?: run { p.hosts.getOrPut(view) { IntArray(2) }; return false }
            val shader = (if (sheet) p.sheetShader else if (clear) p.clearShader else p.plateShader) ?: return false
            place(view, p, shader, bmp)
            box.set(left, top, left + width, top + height)
            path.rewind()
            path.addRoundRect(box, radii, Path.Direction.CW)
            if (sheet) {
                val sp = if (calm) calmPaint else sheetPaint
                sp.shader = shader
                c.drawPath(path, sp)
            } else {
                val d = view.resources.displayMetrics.density
                val half = minOf(width, height) / 2f
                lens.setInputShader("image", shader)
                lens.setFloatUniform("origin", left, top)
                lens.setFloatUniform("size", width, height)
                lens.setFloatUniform("radii", minOf(radii[0], half), minOf(radii[2], half), minOf(radii[4], half), minOf(radii[6], half))
                lens.setFloatUniform("edge", minOf(minOf(width, height) * 0.28f, 16f * d).coerceAtLeast(1f))
                lens.setFloatUniform("rimWidth", 1.6f * d)
                paint.shader = lens
                c.drawPath(path, paint)
            }
            fill.color = tint
            c.drawPath(path, fill)
            true
        } catch (t: Throwable) {
            GlassLog.e("glass: draw failed", t)
            false
        }
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    /** The shade's lens (ThunderSystemUI ShadeGlass) with much less dimming: here the panel should stay clear. */
    private val shadeLens by lazy {
        RuntimeShader("""
            uniform shader image;
            uniform float2 origin;
            uniform float2 size;
            uniform float radius;
            uniform float edge;
            uniform float rimWidth;
            float shape(float2 p) {
                float2 q = abs(p - origin - size * 0.5) - (size * 0.5 - radius);
                return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
            }
            half4 main(float2 p) {
                float2 e = float2(1.0, 0.0);
                float d = shape(p);
                // inside the plate nothing bends and nothing shines: one sample and done (most pixels)
                if (d < -edge) {
                    half4 m = image.eval(p);
                    half ml = dot(m.rgb, half3(0.2126, 0.7152, 0.0722));
                    m.rgb = clamp(mix(half3(ml), m.rgb, 1.15), 0.0, 1.0) * (1.0 - mix(0.0, 0.08, smoothstep(0.45, 0.95, float(ml))));
                    m.a = 1.0;
                    return m;
                }
                float2 n = float2(shape(p + e.xy) - shape(p - e.xy), shape(p + e.yx) - shape(p - e.yx));
                n = n / max(length(n), 0.0001);
                float band = clamp(1.0 + d / max(edge, 1.0), 0.0, 1.0);
                float bend = band * band * band;
                float2 off = -n * edge * bend;
                half4 c;
                c.r = image.eval(p + off * 1.06).r;
                c.g = image.eval(p + off).g;
                c.b = image.eval(p + off * 0.94).b;
                c.a = 1.0;
                half luma = dot(c.rgb, half3(0.2126, 0.7152, 0.0722));
                c.rgb = clamp(mix(half3(luma), c.rgb, 1.15), 0.0, 1.0);
                // bright screens behind are pulled down more, so white icons and text stay readable
                c.rgb *= 1.0 - mix(0.0, 0.08, smoothstep(0.45, 0.95, float(luma)));
                float light = clamp(dot(n, float2(-0.55, -0.835)), 0.0, 1.0);
                // clear glass edge: bright from both diagonal ends, tinted by the colour behind it
                float back = clamp(dot(n, float2(0.55, 0.835)), 0.0, 1.0);
                float lit = smoothstep(-rimWidth, 0.0, d) * (0.30 + 0.55 * light + 0.40 * back) + bend * 0.14 * (light + back);
                half3 glow = mix(half3(1.0), clamp(c.rgb * 1.8, 0.0, 1.0), 0.35);
                c.rgb = mix(c.rgb, glow, half(clamp(lit, 0.0, 1.0)));
                return c;
            }
        """)
    }

    /** Frosted panel with the shade's glass: the strong blur behind, the shade's lens edge around it. */
    fun frost(view: View, c: Canvas, r: RectF, radius: Float, tint: Int): Boolean {
        if (!c.isHardwareAccelerated || r.width() <= 0f || r.height() <= 0f || !view.isAttachedToWindow) return false
        return try {
            val p = picture(view)
            val bmp = p.sheet ?: run { p.hosts.getOrPut(view) { IntArray(2) }; return false }
            val shader = p.sheetShader ?: return false
            place(view, p, shader, bmp)
            val d = view.resources.displayMetrics.density
            val rad = minOf(radius, r.width() / 2f, r.height() / 2f)
            shadeLens.setInputShader("image", shader)
            shadeLens.setFloatUniform("origin", r.left, r.top)
            shadeLens.setFloatUniform("size", r.width(), r.height())
            shadeLens.setFloatUniform("radius", rad)
            shadeLens.setFloatUniform("edge", minOf(minOf(r.width(), r.height()) * 0.28f, 16f * d).coerceAtLeast(1f))
            shadeLens.setFloatUniform("rimWidth", 1.6f * d)
            paint.shader = shadeLens
            c.drawRoundRect(r, rad, rad, paint)
            fill.color = tint
            c.drawRoundRect(r, rad, rad, fill)
            true
        } catch (t: Throwable) {
            GlassLog.e("glass: frost failed", t)
            false
        }
    }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE }

    /** Lens plate + rim (dock, round buttons). Without a picture the veil and rim still read as glass. */
    fun plate(view: View, c: Canvas, r: RectF, radii: FloatArray, tint: Int, clear: Boolean = false) {
        val shape = Path().apply { addRoundRect(r, radii, Path.Direction.CW) }
        if (!draw(view, c, r.left, r.top, r.width(), r.height(), radii, tint, false, clear = clear)) {
            fill.color = tint
            c.drawPath(shape, fill)
        }
        rim.strokeWidth = view.resources.displayMetrics.density
        rim.shader = LinearGradient(r.left, r.top, r.right, r.bottom,
            intArrayOf(0xB3FFFFFF.toInt(), 0x1AFFFFFF, 0x66FFFFFF), null, Shader.TileMode.CLAMP)
        c.drawPath(shape, rim)
    }
}
