package com.tv.overlay;

import android.app.AppOpsManager;
import android.content.Context;
import android.os.Build;
import android.os.Process;

/* JADX INFO: loaded from: classes.dex */
final class UsageAccess {
    private UsageAccess() {
    }

    static boolean granted(Context ctx) {
        int mode;
        if (Build.VERSION.SDK_INT < 23) {
            return false;
        }
        try {
            AppOpsManager aom = (AppOpsManager) ctx.getSystemService("appops");
            if (aom == null) {
                return false;
            }
            if (Build.VERSION.SDK_INT >= 29) {
                mode = aom.unsafeCheckOpNoThrow("android:get_usage_stats", Process.myUid(), ctx.getPackageName());
            } else {
                mode = aom.checkOpNoThrow("android:get_usage_stats", Process.myUid(), ctx.getPackageName());
            }
            return mode == 0;
        } catch (Throwable th) {
            return false;
        }
    }
}
