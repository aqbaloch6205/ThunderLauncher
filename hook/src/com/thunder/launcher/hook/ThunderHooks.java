package com.thunder.launcher.hook;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.SystemClock;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GENERATED from the public API of the old GlassEngine. The only class Launcher3 smali talks to: it loads
 * com.thunder.launcher.LauncherEngine from the installed system app and forwards. If the app is missing or a call
 * fails, the stock behaviour is returned. Plain Java on purpose: no Kotlin runtime inside the launcher.
 */
public final class ThunderHooks {
    private static final String TAG = "ThunderLauncher";
    private static final String PKG = "com.thunder.launcher";
    private static final long RETRY_MS = 5000L;

    private static volatile Class<?> engine;
    private static volatile long lastTry;
    private static final ConcurrentHashMap<Integer, Method> METHODS = new ConcurrentHashMap<>();

    private ThunderHooks() {}

    @SuppressLint("PrivateApi")
    static Class<?> engine() {
        Class<?> c = engine;
        if (c != null) return c;
        synchronized (ThunderHooks.class) {
            if (engine != null) return engine;
            long now = SystemClock.uptimeMillis();
            if (lastTry != 0 && now - lastTry < RETRY_MS) return null;
            try {
                Context app = (Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
                if (app == null) return null;
                lastTry = now;
                // only the preinstalled app may run code inside the launcher
                if ((app.getPackageManager().getApplicationInfo(PKG, 0).flags & ApplicationInfo.FLAG_SYSTEM) == 0) {
                    Log.w(TAG, PKG + " is not a system app, ignored");
                    return null;
                }
                Context pkg = app.createPackageContext(PKG, Context.CONTEXT_INCLUDE_CODE | Context.CONTEXT_IGNORE_SECURITY);
                engine = pkg.getClassLoader().loadClass(PKG + ".LauncherEngine");
            } catch (Throwable t) {
                Log.w(TAG, "Thunder Launcher not loaded", t);
            }
            return engine;
        }
    }

    static Object call(int id, String name, Class<?>[] types, Object[] args) {
        try {
            Method m = METHODS.get(id);
            if (m == null) {
                Class<?> c = engine();
                if (c == null) return null;
                m = c.getMethod(name, types);
                METHODS.put(id, m);
            }
            return m.invoke(null, args);
        } catch (Throwable t) {
            Log.w(TAG, name + " failed", t);
            return null;
        }
    }

    // ------------------------------------------------------------------ API

    public static void init(android.content.Context context) {
        call(0, "init", new Class<?>[] {android.content.Context.class}, new Object[] {context});
    }

    public static void init(android.view.View view) {
        call(1, "init", new Class<?>[] {android.view.View.class}, new Object[] {view});
    }

    public static void setDebug(boolean enabled) {
        call(2, "setDebug", new Class<?>[] {boolean.class}, new Object[] {enabled});
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void addRefreshListener(Runnable listener) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void addBlurListener(Runnable listener) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void addFrameListener(Runnable listener) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static boolean isCrossWindowBlurEnabled() {
        return false;
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static boolean isActive() {
        return false;
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static boolean isEnabled(String surface) {
        return false;
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static float tint(String key) {
        return 0f;
    }

    public static void attach(android.view.View view, String surface) {
        call(10, "attach", new Class<?>[] {android.view.View.class, String.class}, new Object[] {view, surface});
    }

    public static void attach(android.view.View view, String surface, float saturation) {
        call(11, "attach", new Class<?>[] {android.view.View.class, String.class, float.class}, new Object[] {view, surface, saturation});
    }

    public static void detach(android.view.View view) {
        call(12, "detach", new Class<?>[] {android.view.View.class}, new Object[] {view});
    }

    public static boolean drawRegion(android.view.View view, android.graphics.Canvas canvas, String surface, float left, float top, float width, float height, float[] radii) {
        Object r = call(13, "drawRegion", new Class<?>[] {android.view.View.class, android.graphics.Canvas.class, String.class, float.class, float.class, float.class, float.class, float[].class}, new Object[] {view, canvas, surface, left, top, width, height, radii});
        return r != null ? (Boolean) r : false;
    }

    public static boolean drawFolderIcon(android.view.View view, android.graphics.Canvas canvas, int style, int previewSize, float scale, int offsetX, int offsetY, int scaledRadius, android.graphics.Path clip) {
        Object r = call(14, "drawFolderIcon", new Class<?>[] {android.view.View.class, android.graphics.Canvas.class, int.class, int.class, float.class, int.class, int.class, int.class, android.graphics.Path.class}, new Object[] {view, canvas, style, previewSize, scale, offsetX, offsetY, scaledRadius, clip});
        return r != null ? (Boolean) r : false;
    }

    public static boolean drawFolderIcon(android.view.View view, android.graphics.Canvas canvas, int style, int previewSize, float scale, int offsetX, int offsetY, int scaledRadius, android.graphics.Path clip, int homeMode) {
        Object r = call(15, "drawFolderIcon", new Class<?>[] {android.view.View.class, android.graphics.Canvas.class, int.class, int.class, float.class, int.class, int.class, int.class, android.graphics.Path.class, int.class}, new Object[] {view, canvas, style, previewSize, scale, offsetX, offsetY, scaledRadius, clip, homeMode});
        return r != null ? (Boolean) r : false;
    }

    public static boolean drawFolderIcon(android.view.View view, android.graphics.Canvas canvas, int style, int previewSize, float scale, int offsetX, int offsetY, int scaledRadius, android.graphics.Path clip, int homeMode, int extraX, int extraY) {
        Object r = call(16, "drawFolderIcon", new Class<?>[] {android.view.View.class, android.graphics.Canvas.class, int.class, int.class, float.class, int.class, int.class, int.class, android.graphics.Path.class, int.class, int.class, int.class}, new Object[] {view, canvas, style, previewSize, scale, offsetX, offsetY, scaledRadius, clip, homeMode, extraX, extraY});
        return r != null ? (Boolean) r : false;
    }

    /** Folder.thunderCreateAnim: null = the launcher plays its stock open / close animation. */
    public static android.animation.AnimatorSet createAnimatorSet(android.view.View folder, android.view.View icon, android.graphics.Rect bounds, java.util.List items, android.view.View content, android.view.View footer, boolean open) {
        return (android.animation.AnimatorSet) call(90, "createAnimatorSet", new Class<?>[] {android.view.View.class, android.view.View.class, android.graphics.Rect.class, java.util.List.class, android.view.View.class, android.view.View.class, boolean.class}, new Object[] {folder, icon, bounds, items, content, footer, open});
    }

    public static void onDropVisualize(Object dragInfo) {
        call(17, "onDropVisualize", new Class<?>[] {Object.class}, new Object[] {dragInfo});
    }

    public static boolean drawDropOutline(android.view.ViewGroup layout, android.graphics.Canvas canvas, android.graphics.Paint paint, Object lp) {
        Object r = call(18, "drawDropOutline", new Class<?>[] {android.view.ViewGroup.class, android.graphics.Canvas.class, android.graphics.Paint.class, Object.class}, new Object[] {layout, canvas, paint, lp});
        return r != null ? (Boolean) r : false;
    }

    public static void expandFolderDragBounds(android.view.View view, android.graphics.Rect bounds) {
        call(19, "expandFolderDragBounds", new Class<?>[] {android.view.View.class, android.graphics.Rect.class}, new Object[] {view, bounds});
    }

    public static int folderExtraX(android.view.View view) {
        Object r = call(20, "folderExtraX", new Class<?>[] {android.view.View.class}, new Object[] {view});
        return r != null ? (Integer) r : 0;
    }

    public static int folderExtraY(android.view.View view) {
        Object r = call(21, "folderExtraY", new Class<?>[] {android.view.View.class}, new Object[] {view});
        return r != null ? (Integer) r : 0;
    }

    public static void positionFolderLabel(android.view.View view) {
        call(22, "positionFolderLabel", new Class<?>[] {android.view.View.class}, new Object[] {view});
    }

    public static boolean folderSwipe(android.view.View view, android.view.MotionEvent event) {
        Object r = call(23, "folderSwipe", new Class<?>[] {android.view.View.class, android.view.MotionEvent.class}, new Object[] {view, event});
        return r != null ? (Boolean) r : false;
    }

    public static void folderPreviewBegin(android.view.View view, android.graphics.Canvas canvas, float dim) {
        call(24, "folderPreviewBegin", new Class<?>[] {android.view.View.class, android.graphics.Canvas.class, float.class}, new Object[] {view, canvas, dim});
    }

    public static void folderPreviewEnd(android.view.View view, android.graphics.Canvas canvas) {
        call(25, "folderPreviewEnd", new Class<?>[] {android.view.View.class, android.graphics.Canvas.class}, new Object[] {view, canvas});
    }

    public static void folderAttach(android.view.View folder) {
        call(26, "folderAttach", new Class<?>[] {android.view.View.class}, new Object[] {folder});
    }

    public static int folderOpenPage(android.view.View view) {
        Object r = call(27, "folderOpenPage", new Class<?>[] {android.view.View.class}, new Object[] {view});
        return r != null ? (Integer) r : 0;
    }

    public static void folderPreviewGoto(android.view.View view, int page) {
        call(28, "folderPreviewGoto", new Class<?>[] {android.view.View.class, int.class}, new Object[] {view, page});
    }

    public static int folderClampPage(android.view.View view, int page) {
        Object r = call(29, "folderClampPage", new Class<?>[] {android.view.View.class, int.class}, new Object[] {view, page});
        return r != null ? (Integer) r : 0;
    }

    public static int folderPreviewPageStart(android.view.View view, int page) {
        Object r = call(30, "folderPreviewPageStart", new Class<?>[] {android.view.View.class, int.class}, new Object[] {view, page});
        return r != null ? (Integer) r : 0;
    }

    public static int folderPageStart(android.view.View view) {
        Object r = call(31, "folderPageStart", new Class<?>[] {android.view.View.class}, new Object[] {view});
        return r != null ? (Integer) r : 0;
    }

    public static boolean applyFolderSpan(android.view.View icon, Object info) {
        Object r = call(32, "applyFolderSpan", new Class<?>[] {android.view.View.class, Object.class}, new Object[] {icon, info});
        return r != null ? (Boolean) r : false;
    }

    public static int folderMaxPreview(int mode, int count) {
        Object r = call(33, "folderMaxPreview", new Class<?>[] {int.class, int.class}, new Object[] {mode, count});
        return r != null ? (Integer) r : Math.min(count, 9);
    }

    public static int previewSlots(int mode, int count) {
        Object r = call(34, "previewSlots", new Class<?>[] {int.class, int.class}, new Object[] {mode, count});
        return r != null ? (Integer) r : 9;
    }

    public static void styleFolderIndicators(android.view.View left, android.view.View right, android.view.View dots) {
        call(35, "styleFolderIndicators", new Class<?>[] {android.view.View.class, android.view.View.class, android.view.View.class}, new Object[] {left, right, dots});
    }

    public static int folderDirectCount(int mode, int count) {
        Object r = call(36, "folderDirectCount", new Class<?>[] {int.class, int.class}, new Object[] {mode, count});
        return r != null ? (Integer) r : Math.min(count, 9);
    }

    public static int folderHitTest(int mode, int numItems, int shown, float avail, float extraX, float extraY, float icon, float x, float y) {
        Object r = call(37, "folderHitTest", new Class<?>[] {int.class, int.class, int.class, float.class, float.class, float.class, float.class, float.class, float.class}, new Object[] {mode, numItems, shown, avail, extraX, extraY, icon, x, y});
        return r != null ? (Integer) r : -1;
    }

    public static void folderSlot(int mode, int index, int numItems, float avail, float extraX, float extraY, float icon, float[] out) {
        call(38, "folderSlot", new Class<?>[] {int.class, int.class, int.class, float.class, float.class, float.class, float.class, float[].class}, new Object[] {mode, index, numItems, avail, extraX, extraY, icon, out});
    }

    public static boolean drawFolderPanel(android.view.View view, android.graphics.Canvas canvas) {
        Object r = call(39, "drawFolderPanel", new Class<?>[] {android.view.View.class, android.graphics.Canvas.class}, new Object[] {view, canvas});
        return r != null ? (Boolean) r : false;
    }

    public static int fitFolderGrid(int count, int maxX, int maxY) {
        Object r = call(40, "fitFolderGrid", new Class<?>[] {int.class, int.class, int.class}, new Object[] {count, maxX, maxY});
        return r != null ? (Integer) r : (maxX << 8) | maxY;
    }

    public static boolean showFolderEditor(android.app.Activity activity, long folderId, String name, int itemCount, Runnable onDone) {
        Object r = call(41, "showFolderEditor", new Class<?>[] {android.app.Activity.class, long.class, String.class, int.class, Runnable.class}, new Object[] {activity, folderId, name, itemCount, onDone});
        return r != null ? (Boolean) r : false;
    }

    public static boolean showHomeEditBar(android.app.Activity activity, android.view.View hotseat) {
        Object r = call(42, "showHomeEditBar", new Class<?>[] {android.app.Activity.class, android.view.View.class}, new Object[] {activity, hotseat});
        return r != null ? (Boolean) r : false;
    }

    public static void dismissHomeEditBar() {
        call(43, "dismissHomeEditBar", new Class<?>[] {}, new Object[] {});
    }

    public static void onHomeIntent(android.app.Activity activity, android.content.Intent intent) {
        call(44, "onHomeIntent", new Class<?>[] {android.app.Activity.class, android.content.Intent.class}, new Object[] {activity, intent});
    }

    public static boolean isHomeEditBarShown() {
        Object r = call(45, "isHomeEditBarShown", new Class<?>[] {}, new Object[] {});
        return r != null ? (Boolean) r : false;
    }

    public static android.view.animation.Interpolator appOpenInterpolator(android.content.Context context, android.view.animation.Interpolator stock) {
        Object r = call(46, "appOpenInterpolator", new Class<?>[] {android.content.Context.class, android.view.animation.Interpolator.class}, new Object[] {context, stock});
        return r != null ? (android.view.animation.Interpolator) r : stock;
    }

    public static void tuneCloseSpring(Object config) {
        call(47, "tuneCloseSpring", new Class<?>[] {Object.class}, new Object[] {config});
    }

    public static void bubbleOverlay(android.graphics.Canvas canvas, android.view.View view) {
        call(48, "bubbleOverlay", new Class<?>[] {android.graphics.Canvas.class, android.view.View.class}, new Object[] {canvas, view});
    }

    public static android.view.animation.Interpolator appOpenXInterpolator(android.content.Context context, android.view.animation.Interpolator stock) {
        Object r = call(49, "appOpenXInterpolator", new Class<?>[] {android.content.Context.class, android.view.animation.Interpolator.class}, new Object[] {context, stock});
        return r != null ? (android.view.animation.Interpolator) r : stock;
    }

    public static void onWorkspaceScrolled(android.view.View workspace) {
        call(50, "onWorkspaceScrolled", new Class<?>[] {android.view.View.class}, new Object[] {workspace});
    }

    public static int defaultPageIndex(android.view.View workspace) {
        Object r = call(51, "defaultPageIndex", new Class<?>[] {android.view.View.class}, new Object[] {workspace});
        return r != null ? (Integer) r : 0;
    }

    public static void onWorkspaceBound(android.view.View workspace) {
        call(52, "onWorkspaceBound", new Class<?>[] {android.view.View.class}, new Object[] {workspace});
    }

    public static boolean canStripScreen(int screenId) {
        Object r = call(53, "canStripScreen", new Class<?>[] {int.class}, new Object[] {screenId});
        return r != null ? (Boolean) r : true;
    }

    public static String folderEditedName() {
        Object r = call(54, "folderEditedName", new Class<?>[] {}, new Object[] {});
        return r != null ? (String) r : null;
    }

    public static int folderSizeMode(long folderId) {
        Object r = call(55, "folderSizeMode", new Class<?>[] {long.class}, new Object[] {folderId});
        return r != null ? (Integer) r : 0;
    }

    public static int folderHomeMode(long folderId) {
        Object r = call(56, "folderHomeMode", new Class<?>[] {long.class}, new Object[] {folderId});
        return r != null ? (Integer) r : 3;
    }

    public static int defaultFolderStyle() {
        Object r = call(57, "defaultFolderStyle", new Class<?>[] {}, new Object[] {});
        return r != null ? (Integer) r : 1;
    }

    public static Object badgeDot(Object provider, Object item, Object stock) {
        Object r = call(58, "badgeDot", new Class<?>[] {Object.class, Object.class, Object.class}, new Object[] {provider, item, stock});
        return r != null ? (Object) r : stock;
    }

    public static void onNotifPosted(android.content.Context ctx, android.service.notification.StatusBarNotification sbn) {
        call(59, "onNotifPosted", new Class<?>[] {android.content.Context.class, android.service.notification.StatusBarNotification.class}, new Object[] {ctx, sbn});
    }

    public static void onNotifRemoved(android.content.Context ctx, android.service.notification.StatusBarNotification sbn, int reason) {
        call(60, "onNotifRemoved", new Class<?>[] {android.content.Context.class, android.service.notification.StatusBarNotification.class, int.class}, new Object[] {ctx, sbn, reason});
    }

    public static void onNotifConnected(android.service.notification.NotificationListenerService service) {
        call(61, "onNotifConnected", new Class<?>[] {android.service.notification.NotificationListenerService.class}, new Object[] {service});
    }

    public static void onIconClick(android.view.View view) {
        call(62, "onIconClick", new Class<?>[] {android.view.View.class}, new Object[] {view});
    }

    public static int notificationCount(android.app.Notification n) {
        Object r = call(63, "notificationCount", new Class<?>[] {android.app.Notification.class}, new Object[] {n});
        return r != null ? (Integer) r : n.number;
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static Object beginViewDraw(android.view.View view, android.graphics.Canvas canvas) {
        return null;
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void endViewDraw(android.view.View view, android.graphics.Canvas canvas, Object token) {
    }

    public static boolean drawAppBadge(android.view.View view, android.graphics.Canvas canvas) {
        Object r = call(66, "drawAppBadge", new Class<?>[] {android.view.View.class, android.graphics.Canvas.class}, new Object[] {view, canvas});
        return r != null ? (Boolean) r : false;
    }

    public static boolean drawFolderBadges(android.view.View icon, android.graphics.Canvas canvas) {
        Object r = call(67, "drawFolderBadges", new Class<?>[] {android.view.View.class, android.graphics.Canvas.class}, new Object[] {icon, canvas});
        return r != null ? (Boolean) r : false;
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onHotspotChanged(android.view.View view, float x, float y) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void attachUnderlay(android.view.View view, String surface, String tintKey, boolean glass, boolean openEdges, boolean tintInGlass, boolean rimOnTop, boolean segmented, boolean sheenOnTop, boolean imageContent) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void attachPress(android.view.View view, String surface) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void detachUnderlay(android.view.View view) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onDozeAmount(float amount) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static boolean isDozing() {
        return false;
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onTouch(android.view.MotionEvent event) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onWindowAdded(android.view.View root, android.view.WindowManager.LayoutParams params) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onDisplayAreaAppeared(Object organizer) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void setRootLayerProvider(java.util.function.IntFunction provider) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onAppAnimationTargets(Object[] apps) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onAppAnimationTarget(Object target) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onTransitionChanges(java.util.Collection changes) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onAppAnimationFinished() {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onKeyguardTransition(String from, String to, String state) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onKeyguardGoingAway(boolean goingAway) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onFingerprintAuthenticated() {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onShadeTouch(android.view.MotionEvent event) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static boolean mutesStockRipple() {
        return false;
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static boolean onWiredChargingRipple(Object controller) {
        return false;
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onWirelessChargingLayout(android.view.View layout) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void playRipple(android.content.Context context, float x, float y, float durationScale) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void cancelRipple() {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onClock(Object clock) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onCustomClockView(android.view.View root) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onLockWallpaperFrame(Object engine, android.graphics.Bitmap bitmap) {
    }

    /** Not part of Thunder Launcher: kept so an old hook can not crash the launcher. */
    public static void onLockWallpaperZoom(Object engine) {
    }
}
