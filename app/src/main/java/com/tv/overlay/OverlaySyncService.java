package com.tv.overlay;

import android.accounts.Account;
import android.app.Service;
import android.content.AbstractThreadedSyncAdapter;
import android.content.ContentProviderClient;
import android.content.Context;
import android.content.Intent;
import android.content.SyncResult;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/* JADX INFO: loaded from: classes.dex */
public class OverlaySyncService extends Service {
    private AbstractThreadedSyncAdapter adapter;

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        this.adapter = new Adapter(this);
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        if (this.adapter == null) {
            this.adapter = new Adapter(this);
        }
        return this.adapter.getSyncAdapterBinder();
    }

    private static final class Adapter extends AbstractThreadedSyncAdapter {
        Adapter(Context context) {
            super(context, true);
        }

        @Override // android.content.AbstractThreadedSyncAdapter
        public void onPerformSync(Account account, Bundle extras, String authority, ContentProviderClient provider, SyncResult syncResult) {
            final Context ctx = getContext();
            if (ctx == null || !RevivalSetup.isUserUnlocked(ctx) || !RevivalSetup.supportsKeepAlive()) {
                return;
            }
            try {
                Prefs prefs = new Prefs(ctx);
                if (prefs.anyOverlayEnabled()) {
                    if (prefs.accessibilityUsed()) {
                        OverlayAccessibilityService.guardOnBackground(ctx);
                    }
                    if (!OverlayService.running && !OverlayService.hasInstance()) {
                        RevivalSetup.requestNotificationRebind(ctx);
                        Handler main = new Handler(Looper.getMainLooper());
                        main.post(new Runnable() { // from class: com.tv.overlay.OverlaySyncService.Adapter.1
                            @Override // java.lang.Runnable
                            public void run() {
                                OverlayService.reviveIfNeeded(ctx);
                            }
                        });
                        main.postDelayed(new Runnable() { // from class: com.tv.overlay.OverlaySyncService.Adapter.2
                            @Override // java.lang.Runnable
                            public void run() {
                                OverlayService.reviveIfNeeded(ctx);
                            }
                        }, 5000L);
                    }
                }
            } catch (Throwable th) {
            }
        }
    }
}
