package com.tv.overlay;

import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/* JADX INFO: loaded from: classes.dex */
public class OverlayNotificationListenerService extends NotificationListenerService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long[] retryDelays = {500, 3000, 10000, 30000, 60000};
    private final Runnable reviveTask = new Runnable() { // from class: com.tv.overlay.OverlayNotificationListenerService.1
        @Override // java.lang.Runnable
        public void run() {
            if (RevivalSetup.supportsKeepAlive()) {
                OverlayAccessibilityService.guardNow(OverlayNotificationListenerService.this);
                OverlayService.reviveIfNeeded(OverlayNotificationListenerService.this);
            }
        }
    };

    private void scheduleRevive() {
        this.handler.removeCallbacks(this.reviveTask);
        if (RevivalSetup.supportsKeepAlive()) {
            for (long d : this.retryDelays) {
                this.handler.postDelayed(this.reviveTask, d);
            }
        }
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        if (RevivalSetup.supportsKeepAlive()) {
            OverlayAccessibilityService.watchEnabledList(this);
            scheduleRevive();
        }
    }

    @Override // android.service.notification.NotificationListenerService
    public void onListenerConnected() {
        super.onListenerConnected();
        if (RevivalSetup.supportsKeepAlive()) {
            OverlayAccessibilityService.watchEnabledList(this);
            OverlayAccessibilityService.guardNow(this);
            scheduleRevive();
            OverlayService.reviveIfNeeded(this);
        }
    }

    @Override // android.service.notification.NotificationListenerService
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (RevivalSetup.supportsKeepAlive()) {
            OverlayAccessibilityService.guardNow(this);
            OverlayService.reviveIfNeeded(this);
        }
    }

    @Override // android.service.notification.NotificationListenerService
    public void onNotificationRemoved(StatusBarNotification sbn) {
    }

    @Override // android.service.notification.NotificationListenerService, android.app.Service
    public void onDestroy() {
        this.handler.removeCallbacks(this.reviveTask);
        super.onDestroy();
    }
}
