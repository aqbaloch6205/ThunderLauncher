package com.thunder.launcher.glass

import android.graphics.Canvas
import android.graphics.Shader
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Color
import android.content.res.Configuration
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import com.thunder.launcher.PrefKeys

/**
 * Glass behind a view's content. The shape (corners) comes from the view's own background. Big surfaces (cards, sheets)
 * are the shade's frosted panel, small ones (round buttons) its lens plate. Without a picture the view's own background is drawn.
 */
internal class GlassDrawable(
    private val host: View,
    private val shape: Drawable?,
    private val surface: String
) : Drawable() {

    private val radii = FloatArray(8)
    private val box = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        shape?.bounds = b
        if (!LauncherGlass.active(surface)) {
            shape?.draw(canvas)
            return
        }
        box.set(b)
        if (surface == BUTTON) {
            drawButton(canvas)
            return
        }
        corners(box.width(), box.height())
        val density = host.resources.displayMetrics.density
        val sheet = minOf(box.width(), box.height()) > SHEET_MIN_DP * density
        // a folder's thin veil is too weak under the text of its editor sheet
        val veil = LauncherGlass.veil(host, if (sheet && surface == PrefKeys.FOLDER) PrefKeys.POPUP else surface)
        val drawn = LauncherGlass.draw(host, canvas, box.left, box.top, box.width(), box.height(), radii, veil, sheet)
        // A sheet's own near-solid fill would hide the glass, so it is only the fallback. Round buttons keep theirs
        // (it carries the on / off colour).
        if (!drawn || !sheet) shape?.draw(canvas)
    }

    /**
     * A round button exactly like the shade's (ThunderSkin GlassBox): lens plate, light tint, 1 dp rim that is bright at
     * the top left. The view's own grey disc is not drawn. Without a picture the tint and rim still read as glass.
     */
    private fun drawButton(canvas: Canvas) {
        val d = host.resources.displayMetrics.density
        val night = (host.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        box.inset(d / 2f, d / 2f)
        val r = minOf(box.width(), box.height()) / 2f
        radii.fill(r)
        val tint = if (night) 0x2EFFFFFF else 0x80343D52.toInt()
        if (!LauncherGlass.draw(host, canvas, box.left, box.top, box.width(), box.height(), radii, tint, false)) {
            paint.style = Paint.Style.FILL
            paint.shader = null
            paint.color = tint
            canvas.drawRoundRect(box, r, r, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = d
        paint.color = Color.WHITE
        paint.shader = LinearGradient(
            box.left, box.top, box.right, box.bottom,
            if (night) 0x66FFFFFF else 0xCCFFFFFF.toInt(), if (night) NIGHT_B else LIGHT_B, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(box, r, r, paint)
    }

    override fun getOutline(outline: Outline) {
        val s = shape ?: return super.getOutline(outline)
        s.bounds = bounds
        s.getOutline(outline)
    }

    override fun getPadding(padding: Rect): Boolean = shape?.getPadding(padding) ?: false

    private fun corners(width: Float, height: Float) {
        val max = minOf(width, height) / 2f
        val g = shape as? GradientDrawable
        val own = g?.cornerRadii
        when {
            g?.shape == GradientDrawable.OVAL -> radii.fill(max)
            own != null && own.size == 8 -> for (i in 0 until 8) radii[i] = own[i].coerceAtMost(max)
            else -> radii.fill((g?.cornerRadius ?: max).coerceAtMost(max))
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        /** Surface name of the round edit bar buttons. */
        const val BUTTON = "button"
        private const val NIGHT_B = 0x0DFFFFFF
        private const val LIGHT_B = 0x33FFFFFF
        private const val SHEET_MIN_DP = 96f
    }
}
