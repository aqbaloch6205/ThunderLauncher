package com.thunder.launcher.glass

import android.graphics.Canvas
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
    private val path = Path()
    private val flat = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        shape?.bounds = b
        if (!LauncherGlass.active(surface)) {
            shape?.draw(canvas)
            return
        }
        box.set(b)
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

    private companion object {
        const val SHEET_MIN_DP = 96f
    }
}
