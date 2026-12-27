package com.tv.overlay;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.provider.Settings;
import android.view.View;

/* JADX INFO: loaded from: classes.dex */
public final class Compat {
    private Compat() {
    }

    public static boolean canDrawOverlays(Context ctx) {
        if (Build.VERSION.SDK_INT < 23) {
            return true;
        }
        try {
            return Settings.canDrawOverlays(ctx);
        } catch (Throwable th) {
            return true;
        }
    }

    public static boolean canShowOverlay(Context ctx) {
        if (canDrawOverlays(ctx)) {
            return true;
        }
        return OverlayAccessibilityService.supportsAccessibilityOverlay() && OverlayAccessibilityService.isEnabled(ctx);
    }

    public static void setBg(View v, Drawable d) {
        if (v == null) {
            return;
        }
        v.setBackgroundDrawable(d);
    }

    public static int cmp(long a, long b) {
        if (a < b) {
            return -1;
        }
        return a == b ? 0 : 1;
    }

    public static boolean hasUsageStatsApi() {
        return Build.VERSION.SDK_INT >= 23;
    }

    public static boolean isLegacyUsage() {
        return Build.VERSION.SDK_INT < 23;
    }
}
