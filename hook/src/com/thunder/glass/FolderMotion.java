package com.thunder.glass;

/** Old engine name, kept so a Folder.smali that still calls it does not crash the launcher. */
public final class FolderMotion {
    private FolderMotion() {}

    public static android.animation.AnimatorSet createAnimatorSet(android.view.View folder, android.view.View icon,
            android.graphics.Rect bounds, java.util.List items, android.view.View content, android.view.View footer,
            boolean open) {
        return com.thunder.launcher.hook.ThunderHooks.createAnimatorSet(folder, icon, bounds, items, content, footer, open);
    }
}
