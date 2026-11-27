package com.silverpoetry.tabletAOD;

import static com.silverpoetry.tabletAOD.Hook.before;
import static com.silverpoetry.tabletAOD.Hook.findClass;
import static com.silverpoetry.tabletAOD.Hook.hook;
import static com.silverpoetry.tabletAOD.Hook.method;

import android.view.SurfaceControl;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

final class WallpaperScale {
    static void install(ClassLoader loader) {
        Class<?> panel = findClass("com.android.keyguard.panel.KeyguardPanelViewController", loader);
        Class<?> manager = findClass("com.android.keyguard.fullaod.MiuiFullAodManager", loader);
        if (panel == null) return;
        Method enabled = method(manager, "isWallpaperScaleEnable");
        Method zoom = method(panel, "setWallpaperZoom", float.class);
        Method transform = method(panel, "transformWallpaperZoomOut", float.class);
        Field managerField = XposedHelpers.findFieldIfExists(panel, "miuiFullAodManager");
        if (enabled == null || zoom == null || transform == null || managerField == null) return;

        HookScope animating = new HookScope() {
            @Override
            protected void afterOutermostCall(MethodHookParam p) throws ReflectiveOperationException {
                SurfaceControl leash = (SurfaceControl) p.args[2];
                if (p.hasThrowable() || leash == null || !leash.isValid()) return;
                if (!(boolean) enabled.invoke(managerField.get(p.thisObject))) return;
                if (!Probe.wallpaperFrame) Probe.wallpaperFrame = true;
                float progress = (float) transform.invoke(null, p.args[0]);
                zoom.invoke(p.thisObject, Math.max(0f, Math.min(1f, progress)));
            }
        };
        // Let WindowManager apply the native zoom curve to the existing wallpaper crop.
        XposedBridge.hookMethod(enabled, before(p -> {
            if (animating.active()) p.setResult(false);
        }));
        boolean found = false;
        for (Method frame : panel.getDeclaredMethods()) {
            Class<?>[] args = frame.getParameterTypes();
            if (frame.getName().equals("doDeductedImageScaleAnim") && frame.getReturnType() == void.class
                    && args.length >= 3 && args[0] == float.class && args[2] == SurfaceControl.class) {
                XposedBridge.hookMethod(frame, animating);
                found = true;
            }
        }
        if (!found) return;

        Class<?> windows = findClass("android.view.WindowManagerGlobal", null);
        Method init = method(panel, "initDeductedImageScale");
        if (init == null) return;
        HookScope initializing = new HookScope();
        XposedBridge.hookMethod(init, initializing);
        Probe.matched("wallpaper", hook(windows, "getWallpaperByShowWhenLocked", before(p -> {
            // Initialization already sets the zoom. Skip the subsequent raw surface write.
            if (initializing.active() && (boolean) p.args[1]) p.setResult(null);
        }), int.class, boolean.class));
    }
}
