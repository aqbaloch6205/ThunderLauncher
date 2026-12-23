package com.thunder.launcher.badge

import android.content.Context
import android.os.Bundle
import com.thunder.launcher.internal.GlassLog

/**
 * OEM style badge API (ColorOS / OxygenOS): apps call
 *   contentResolver.call("content://com.android.badge/badge", "setAppBadgeCount", null, bundle{app_badge_count})
 * The provider itself is declared by the launcher (`com.thunder.launcher.hook.BadgeProvider`) and forwards here.
 */
object BadgeProvider {

    internal fun handle(ctx: Context, caller: String?, userHash: Int, method: String, arg: String?, extras: Bundle?): Bundle? {
        GlassLog.i("badge provider call: method=$method arg=$arg from=$caller extras=${extras?.keySet()}")
        if (method != "setAppBadgeCount" && method != "setBadgeCount") return null
        val count = extras?.getInt("app_badge_count", -1)?.takeIf { it >= 0 }
            ?: arg?.toIntOrNull()
            ?: extras?.getInt("badge_count", -1)?.takeIf { it >= 0 }
            ?: return null
        val pkg = caller
            ?: extras?.getString("package_name")
            ?: extras?.getString("package")
            ?: return null
        BadgeStore.set(ctx, pkg, userHash, count)
        return Bundle().apply { putBoolean("success", true) }
    }
}
