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

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        shape?.bounds = b
        if (!LauncherGlass.active(if (surface == EDIT_SHEET) PrefKeys.POPUP else surface)) {
            shape?.draw(canvas)
            return
        }
        box.set(b)
        if (surface == BUTTON) {
            drawButton(canvas)
            return
        }
        corners(box.width(), box.height())
        if (surface == EDIT_SHEET) {
            // neutral dark frost, white text on it, whatever the wallpaper colour and theme
            if (!LauncherGlass.draw(host, canvas, box.left, box.top, box.width(), box.height(), radii, SHEET_VEIL, true, true)) {
                shape?.draw(canvas)
            }
            return
        }
        val density = host.resources.displayMetrics.density
        val sheet = minOf(box.width(), box.height()) > SHEET_MIN_DP * density
        // a folder's thin veil is too weak under the text of its editor sheet
        val veil = LauncherGlass.veil(host, if (sheet && surface == PrefKeys.FOLDER) PrefKeys.POPUP else surface)
        val drawn = LauncherGlass.draw(host, canvas, box.left, box.top, box.width(), box.height(), radii, veil, sheet)
        // A sheet's own near-solid fill would hide the glass, so it is only the fallback. Round buttons keep theirs
        // (it carries the on / off colour).
        if (!drawn || !sheet) shape?.draw(canvas)
    }

    /** A round button like the shade's glass tiles: clear lens plate, thin light veil, bright rim. */
    private fun drawButton(canvas: Canvas) {
        val d = host.resources.displayMetrics.density
        box.inset(d / 2f, d / 2f)
        radii.fill(minOf(box.width(), box.height()) / 2f)
        LauncherGlass.plate(host, canvas, box, radii, CLEAR_TINT)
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
        /** Surface name of the edit mode sheets (pages, grid, shape, transition, app animation). */
        const val EDIT_SHEET = "edit_sheet"
        private val SHEET_VEIL = 0x8C181A20.toInt()
        /** Same veil in light and dark theme: the glass sits on the wallpaper, a dark veil made grey discs. */
        private const val CLEAR_TINT = 0x24FFFFFF
        private const val SHEET_MIN_DP = 96f
    }
}
