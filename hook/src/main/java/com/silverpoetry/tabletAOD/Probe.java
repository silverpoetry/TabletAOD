package com.silverpoetry.tabletAOD;

import android.Manifest;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.app.AndroidAppHelper;
import de.robv.android.xposed.XC_MethodHook;
import java.util.LinkedHashSet;
import java.util.Set;

/** KernelSU asks each live process for the hooks it actually registered. */
final class Probe {
    private static final String ACTION = "com.silverpoetry.tabletAOD.STATUS";
    private static final Set<String> matches = new LinkedHashSet<>();
    static volatile boolean wallpaperFrame;
    private static boolean registered;

    static synchronized void matched(String name, boolean success) {
        if (success) matches.add(name);
    }

    static void attach(String pkg) {
        Application app = AndroidAppHelper.currentApplication();
        if (app != null && pkg.equals(app.getPackageName())) {
            register(app);
            return;
        }
        Hook.hook(Application.class, "attach", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                Context context = (Context) p.thisObject;
                if (pkg.equals(context.getPackageName())) register(context);
            }
        }, Context.class);
    }

    private static synchronized void register(Context context) {
        if (registered) return;
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context ctx, Intent intent) {
                synchronized (Probe.class) {
                    setResultData("v1 ready " + String.join(" ", matches) + (wallpaperFrame ? " frame" : ""));
                }
            }
        };
        IntentFilter filter = new IntentFilter(ACTION);
        if (Build.VERSION.SDK_INT >= 33)
            context.registerReceiver(receiver, filter, Manifest.permission.DUMP, null, Context.RECEIVER_EXPORTED);
        else context.registerReceiver(receiver, filter, Manifest.permission.DUMP, null);
        registered = true;
    }
}
