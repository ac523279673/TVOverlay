package com.tv.overlay;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Handler;

/* JADX INFO: loaded from: classes.dex */
final class DisplayWatcher17 {
    private final DisplayManager dm;
    private final DisplayManager.DisplayListener listener;

    DisplayWatcher17(Context ctx, Handler handler, final Runnable onChange) {
        this.dm = (DisplayManager) ctx.getApplicationContext().getSystemService("display");
        this.listener = new DisplayManager.DisplayListener() { // from class: com.tv.overlay.DisplayWatcher17.1
            @Override // android.hardware.display.DisplayManager.DisplayListener
            public void onDisplayAdded(int displayId) {
            }

            @Override // android.hardware.display.DisplayManager.DisplayListener
            public void onDisplayRemoved(int displayId) {
            }

            @Override // android.hardware.display.DisplayManager.DisplayListener
            public void onDisplayChanged(int displayId) {
                if (displayId == 0 && onChange != null) {
                    onChange.run();
                }
            }
        };
        if (this.dm != null) {
            try {
                this.dm.registerDisplayListener(this.listener, handler);
            } catch (Throwable th) {
            }
        }
    }

    void stop() {
        if (this.dm == null) {
            return;
        }
        try {
            this.dm.unregisterDisplayListener(this.listener);
        } catch (Throwable th) {
        }
    }
}
