package com.tv.overlay;

import android.content.Context;
import android.os.Build;

/* JADX INFO: loaded from: classes.dex */
final class ShizukuController {
    static final int STATUS_GRANTED = 3;
    static final int STATUS_NOT_GRANTED = 2;
    static final int STATUS_NOT_RUNNING = 1;
    static final int STATUS_UNSUPPORTED = 0;
    private static Context appContext;
    private static boolean initialized;

    private ShizukuController() {
    }

    static void init(Context ctx) {
        if (ctx != null) {
            appContext = ctx.getApplicationContext();
        }
        if (Build.VERSION.SDK_INT < 24 || initialized) {
            return;
        }
        initialized = true;
        try {
            ShizukuBridge.init(appContext);
        } catch (Throwable th) {
        }
    }

    static int status(Context ctx) {
        if (ctx != null && appContext == null) {
            init(ctx);
        }
        if (Build.VERSION.SDK_INT < 24) {
            return 0;
        }
        try {
            return ShizukuBridge.status();
        } catch (Throwable th) {
            return 1;
        }
    }

    static boolean isGranted(Context ctx) {
        return status(ctx) == 3;
    }

    static boolean requestPermission(Context ctx) {
        init(ctx);
        if (Build.VERSION.SDK_INT < 24) {
            return false;
        }
        try {
            ShizukuBridge.requestPermission();
            return true;
        } catch (Throwable th) {
            return false;
        }
    }

    static String info(Context ctx) {
        init(ctx);
        if (Build.VERSION.SDK_INT < 24) {
            return "unsupported (Android 7.0+ required)";
        }
        try {
            return ShizukuBridge.info();
        } catch (Throwable t) {
            return "error=" + t;
        }
    }

    static String exec(Context ctx, String script, int timeoutMs) {
        init(ctx);
        if (Build.VERSION.SDK_INT < 24) {
            return null;
        }
        try {
            return ShizukuBridge.exec(script, timeoutMs);
        } catch (Throwable th) {
            return null;
        }
    }

    static void onBinderChanged() {
        if (appContext == null) {
            return;
        }
        if (isGranted(appContext)) {
            applyPendingEnable(appContext);
        }
        try {
            OverlayService.requestSpecsRefresh();
        } catch (Throwable th) {
        }
    }

    static void onPermissionResult(boolean granted) {
        if (appContext == null) {
            return;
        }
        if (granted) {
            applyPendingEnable(appContext);
        }
        try {
            OverlayService.requestSpecsRefresh();
        } catch (Throwable th) {
        }
    }

    private static void applyPendingEnable(Context ctx) {
        try {
            Prefs p = new Prefs(ctx);
            if (p.pendingSpecsEnable()) {
                p.setSpecsLastRoute(2);
                p.setShowSpecs(true);
                p.setSystemCapture(true);
                p.setRootMode(false);
                p.setPendingSpecsEnable(false);
                if (!OverlayService.running && !OverlayService.hasInstance() && Compat.canShowOverlay(ctx)) {
                    OverlayService.start(ctx);
                } else {
                    OverlayService.requestSpecsRefresh();
                }
            }
        } catch (Throwable th) {
        }
    }
}
