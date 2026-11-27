package com.silverpoetry.tabletAOD;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.res.Configuration;
import android.os.Bundle;
import android.service.dreams.DreamService;
import android.view.Display;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class Hook implements IXposedHookLoadPackage {
    private static final String AOD = "com.miui.aod";
    private static final String SYSTEM_UI = "com.android.systemui";
    private static final String SHOW_STYLE = "com.miui.aod.doze.MiuiShowStyleController";
    private static final int SHOW_ON_TAP = 0;
    private static final int SHOW_ALWAYS = 2;
    private static final Set<Class<?>> configuredPlugins =
            Collections.newSetFromMap(new WeakHashMap<Class<?>, Boolean>());

    @Override
    public void handleLoadPackage(LoadPackageParam load) {
        if (!load.packageName.equals(load.processName)) return;
        if (AOD.equals(load.packageName)) {
            Probe.attach(AOD);
            ClassLoader loader = load.classLoader;
            Class<?> utils = configureAodPlugin(loader, isLcd());
            if (utils != null) configureStyleList(loader, utils);
        } else if (SYSTEM_UI.equals(load.packageName)) {
            Probe.attach(SYSTEM_UI);
            boolean lcd = isLcd();
            observeAodPlugin(load.classLoader, lcd);
            if (lcd) configureLcdDisplay(load.classLoader);
        }
    }

    private static void observeAodPlugin(ClassLoader loader, boolean lcd) {
        Class<?> factory = findClass("com.android.systemui.shared.plugins.PluginInstance$PluginFactory", loader);
        if (factory == null) return;
        Field appInfo = XposedHelpers.findFieldIfExists(factory, "pluginAppInfo");
        if (appInfo == null) return;

        hook(factory, "createClassLoader", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) throws IllegalAccessException {
                ApplicationInfo info = (ApplicationInfo) appInfo.get(p.thisObject);
                if (info != null && AOD.equals(info.packageName) && p.getResult() instanceof ClassLoader) {
                    configureAodPlugin((ClassLoader) p.getResult(), lcd);
                }
            }
        });
    }

    private static synchronized Class<?> configureAodPlugin(ClassLoader loader, boolean lcd) {
        Class<?> utils = findClass("com.miui.aod.Utils", loader);
        if (utils == null || !configuredPlugins.add(utils)) return utils;
        Probe.matched("linkage", hook(utils, "isSupportLinkageStyle", XC_MethodReplacement.returnConstant(true)));
        boolean charging = hook(utils, "isShowAlwaysWhenCharging", XC_MethodReplacement.returnConstant(false), Context.class);
        boolean modeHook = hook(utils, "resolveShowStyle", before(p -> {
            int mode = (int) p.args[1];
            if (mode == SHOW_ON_TAP || mode == SHOW_ALWAYS) p.setResult(mode);
        }), Context.class, int.class);
        Probe.matched("modes", charging && modeHook);
        if (lcd) configureSmartTimeout(loader);
        return utils;
    }

    private static void configureStyleList(ClassLoader loader, Class<?> utils) {
        Class<?> styles = findClass("com.miui.aod.settings.AodStyleCategoriesActivity", loader);
        if (styles == null) return;
        HookScope styleList = new HookScope();
        boolean activity = hook(styles, "onCreate", styleList, Bundle.class);
        hook(styles, "onConfigurationChanged", styleList, Configuration.class);
        boolean gate = hook(utils, "isPadDevice", before(p -> {
            if (styleList.active()) p.setResult(false);
        }));
        Probe.matched("styles", activity && gate);
        // Settings can address the separate pad Activity directly, bypassing the regular entry.
        Class<?> pad = findClass("com.miui.aod.settings.AodStyleCategoriesActivityForPad", loader);
        if (activity && gate && pad != null) {
            hook(Instrumentation.class, "newActivity", before(p -> {
                if (pad.getName().equals(p.args[1])) p.args[1] = styles.getName();
            }), ClassLoader.class, String.class, Intent.class);
        }
    }

    private static void configureSmartTimeout(ClassLoader loader) {
        Class<?> controller = findClass(SHOW_STYLE, loader);
        if (controller == null) return;
        Field lightByFod = XposedHelpers.findFieldIfExists(controller, "lightByFOD");
        if (lightByFod != null) {
            // A stale fingerprint display request otherwise leaves the LCD backlight on.
            Probe.matched("timeout", hook(controller, "smartHide", before(p -> lightByFod.setBoolean(p.thisObject, false))));
        }
    }

    private static boolean isLcd() {
        Class<?> properties = XposedHelpers.findClass("android.os.SystemProperties", null);
        return "lcd".equalsIgnoreCase((String) XposedHelpers.callStaticMethod(properties, "get",
                "ro.vendor.display.type"));
    }

    private static void configureLcdDisplay(ClassLoader loader) {
        Class<?> host = findClass("com.android.keyguard.doze.MiuiDozeService", loader);
        if (host == null) return;
        WallpaperScale.install(loader);
        Class<?> injector = findClass("com.android.keyguard.injector.DozeServiceHostInjector", loader);
        hook(injector, "updateMayNeedScreenFade", XC_MethodReplacement.returnConstant(false));
        // NaN leaves brightness to HyperOS. The phone plugin can request panel maximum for a clock.
        Probe.matched("brightness", hook(DreamService.class, "setDozeScreenBrightness", before(p -> {
            if (host.isInstance(p.thisObject)) p.args[0] = Float.NaN;
        }), float.class));
        // Translate the request to Android while the plugin keeps its own doze state.
        Probe.matched("lcd", hook(DreamService.class, "setDozeScreenState", before(p -> {
            if (!host.isInstance(p.thisObject)) return;
            int state = (int) p.args[0];
            if (state == Display.STATE_DOZE || state == Display.STATE_DOZE_SUSPEND
                    || state == Display.STATE_ON_SUSPEND) {
                p.args[0] = Display.STATE_ON;
            }
        }), int.class));
    }

    static Class<?> findClass(String name, ClassLoader loader) {
        return XposedHelpers.findClassIfExists(name, loader);
    }

    static Method method(Class<?> type, String name, Class<?>... parameters) {
        return type == null ? null : XposedHelpers.findMethodExactIfExists(type, name, (Object[]) parameters);
    }

    static boolean hook(Class<?> type, String name, XC_MethodHook callback, Class<?>... parameters) {
        Method method = method(type, name, parameters);
        if (method == null) return false;
        XposedBridge.hookMethod(method, callback);
        return true;
    }

    interface BeforeHook {
        void run(XC_MethodHook.MethodHookParam param) throws Throwable;
    }

    static XC_MethodHook before(BeforeHook callback) {
        return new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                callback.run(param);
            }
        };
    }
}
