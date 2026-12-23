package com.thunder.launcher

import android.app.Activity
import android.content.ContextWrapper
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.thunder.launcher.glass.LauncherGlass
import com.thunder.launcher.internal.call
import com.thunder.launcher.internal.field

/**
 * A floating glass plate behind the dock icons, the same lens glass as the shade tiles. It is the hotseat's background,
 * so it slides and fades with the dock. No smali of its own: installed from the workspace hooks.
 * `thunder_glass_dock` = 0 turns it off, `thunder_glass_dock_tint` = veil in percent (default 4).
 */
internal object DockGlass {

    /** Safe and cheap to call often. */
    fun install(view: View) {
        var c = view.context
        while (c is ContextWrapper && c !is Activity) c = c.baseContext
        val activity = c as? Activity ?: return
        val hotseat = activity.call("getHotseat") as? View ?: return
        if (hotseat.background is Plate) return
        hotseat.background = Plate(hotseat, hotseat.background)
        hotseat.post { LauncherGlass.refresh(hotseat) }
    }

    private class Plate(private val host: View, private val stock: Drawable?) : Drawable() {
        private val box = RectF()
        private val radii = FloatArray(8)

        override fun draw(canvas: Canvas) {
            if (!LauncherGlass.active(PrefKeys.DOCK) || !measure()) {
                stock?.bounds = bounds
                stock?.draw(canvas)
                return
            }
            val d = host.resources.displayMetrics.density
            radii.fill(minOf(32f * d, minOf(box.width(), box.height()) / 2f))
            val a = (ModulePrefs.float("dock_tint", 4f) * 2.55f).toInt().coerceIn(0, 255)
            LauncherGlass.plate(host, canvas, box, radii, (a shl 24) or 0x00FFFFFF, clear = true)
        }

        /** The plate around the icons (works for the bottom dock and the side dock in landscape). False = empty dock. */
        private fun measure(): Boolean {
            val icons = host.call("getShortcutsAndWidgets") as? ViewGroup ?: return false
            box.setEmpty()
            val iconPx = iconSize(icons)
            for (i in 0 until icons.childCount) {
                val v = icons.getChildAt(i)
                if (v.visibility != View.VISIBLE || v.width == 0) continue
                val left = icons.left + v.left + (v.width - iconPx) / 2f
                val top = (icons.top + v.top + v.paddingTop).toFloat()
                box.union(left, top, left + iconPx, top + iconPx)
            }
            if (box.isEmpty) return false
            val d = host.resources.displayMetrics.density
            box.inset(-12f * d, -12f * d)
            val margin = 6f * d
            box.left = maxOf(box.left, margin)
            box.right = minOf(box.right, host.width - margin)
            return true
        }

        /** Read from the icons themselves: DeviceProfile has no icon size field on this launcher. */
        private fun iconSize(icons: ViewGroup): Int {
            var size = 0
            for (i in 0 until icons.childCount) {
                val v = icons.getChildAt(i)
                val own = (v as? TextView)?.compoundDrawables?.getOrNull(1)?.bounds?.height()
                    ?: v.field("mIconSize") as? Int ?: 0
                size = maxOf(size, own)
            }
            // a dock of folders only has no icon drawable to ask
            return if (size > 0) size else (56f * host.resources.displayMetrics.density).toInt()
        }

        // no padding of our own: the launcher sets the hotseat's padding itself
        override fun getPadding(padding: Rect): Boolean = false
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
