package com.tv.overlay;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

/* JADX INFO: loaded from: classes.dex */
final class NotiCompat {
    private NotiCompat() {
    }

    static void ensure(Context ctx, String id, String name) {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        create(ctx, id, name);
    }

    private static void create(Context ctx, String id, String name) {
        NotificationManager nm;
        if (Build.VERSION.SDK_INT >= 26 && (nm = (NotificationManager) ctx.getSystemService("notification")) != null) {
            try {
                NotificationChannel ch = new NotificationChannel(id, name, 1);
                ch.setShowBadge(false);
                ch.setSound(null, null);
                ch.enableVibration(false);
                ch.setLockscreenVisibility(-1);
                nm.createNotificationChannel(ch);
            } catch (Throwable th) {
            }
        }
    }
}
