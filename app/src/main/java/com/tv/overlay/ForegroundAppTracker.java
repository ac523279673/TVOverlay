package com.tv.overlay;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;

/* JADX INFO: loaded from: classes.dex */
final class ForegroundAppTracker {
    private long lastQueryEnd = 0;
    private String lastPackage = null;

    ForegroundAppTracker() {
    }

    String update(Context ctx, long now) {
        long start;
        try {
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService("usagestats");
            if (usm == null) {
                return this.lastPackage;
            }
            if (this.lastQueryEnd <= 0) {
                start = Math.max(0L, now - 86400000);
            } else {
                long start2 = this.lastQueryEnd;
                start = Math.max(0L, start2 - 1500);
            }
            UsageEvents events = usm.queryEvents(start, now);
            if (events != null) {
                UsageEvents.Event ev = new UsageEvents.Event();
                long bestTs = -1;
                String bestPkg = null;
                while (events.hasNextEvent() && events.getNextEvent(ev)) {
                    if (ev.getEventType() == 1) {
                        String pkg = ev.getPackageName();
                        long ts = ev.getTimeStamp();
                        if (pkg != null && ts >= bestTs) {
                            bestTs = ts;
                            bestPkg = pkg;
                        }
                    }
                }
                if (bestPkg != null) {
                    this.lastPackage = bestPkg;
                }
            }
            this.lastQueryEnd = now;
            return this.lastPackage;
        } catch (Throwable th) {
        }
        return this.lastPackage;
    }
}
