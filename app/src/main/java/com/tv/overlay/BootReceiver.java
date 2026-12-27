package com.tv.overlay;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/* JADX INFO: loaded from: classes.dex */
public class BootReceiver extends BroadcastReceiver {
    public static final String ACTION_BOOT_RETRY = "com.tv.overlay.BOOT_RETRY";
    private static final int REQ_RETRY_1 = 1001;
    private static final int REQ_RETRY_2 = 1002;

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        String action = (intent == null || intent.getAction() == null) ? "" : intent.getAction();
        boolean bootAction = "android.intent.action.BOOT_COMPLETED".equals(action) || "android.intent.action.QUICKBOOT_POWERON".equals(action) || "com.htc.intent.action.QUICKBOOT_POWERON".equals(action);
        boolean retryAction = ACTION_BOOT_RETRY.equals(action);
        Prefs prefs = new Prefs(context);
        if (prefs.autoStart() && prefs.anyOverlayEnabled() && Compat.canShowOverlay(context)) {
            OverlayAccessibilityService.guardNow(context);
            if (bootAction) {
                scheduleRetry(context, 25000L, REQ_RETRY_1);
                scheduleRetry(context, 90000L, REQ_RETRY_2);
                RevivalSetup.ensureSync(context);
                if (RevivalSetup.supportsKeepAlive()) {
                    RevivalSetup.requestNotificationRebind(context);
                }
            }
            try {
                OverlayService.start(context, bootAction || retryAction);
            } catch (Throwable th) {
            }
        }
    }

    private static void scheduleRetry(Context context, long delayMs, int reqCode) {
        try {
            AlarmManager am = (AlarmManager) context.getSystemService("alarm");
            if (am == null) {
                return;
            }
            Intent i = new Intent(context, (Class<?>) BootReceiver.class);
            i.setAction(ACTION_BOOT_RETRY);
            int flags = Build.VERSION.SDK_INT >= 23 ? 134217728 | 67108864 : 134217728;
            PendingIntent pi = PendingIntent.getBroadcast(context, reqCode, i, flags);
            long triggerAt = System.currentTimeMillis() + delayMs;
            if (Build.VERSION.SDK_INT >= 23) {
                am.setAndAllowWhileIdle(0, triggerAt, pi);
            } else {
                am.set(0, triggerAt, pi);
            }
        } catch (Throwable th) {
        }
    }
}
