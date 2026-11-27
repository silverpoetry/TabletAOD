package com.silverpoetry.tabletAOD;

import de.robv.android.xposed.XC_MethodHook;

/** Limits a hook override to a particular synchronous call. */
class HookScope extends XC_MethodHook {
    private static final String OUTER_SCOPE = "lcdAodOuterScope";
    private final ThreadLocal<Boolean> active = new ThreadLocal<>();

    final boolean active() {
        return Boolean.TRUE.equals(active.get());
    }

    @Override
    protected final void beforeHookedMethod(MethodHookParam param) {
        param.setObjectExtra(OUTER_SCOPE, active.get());
        active.set(true);
    }

    @Override
    protected final void afterHookedMethod(MethodHookParam param) throws Throwable {
        if (param.getObjectExtra(OUTER_SCOPE) != null) return;
        active.remove();
        afterOutermostCall(param);
    }

    protected void afterOutermostCall(MethodHookParam param) throws Throwable {}
}
