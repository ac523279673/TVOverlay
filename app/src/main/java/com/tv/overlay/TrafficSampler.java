package com.tv.overlay;

import android.net.TrafficStats;
import android.os.SystemClock;

/* JADX INFO: loaded from: classes.dex */
public final class TrafficSampler {
    private long lastRx = -1;
    private long lastTx = -1;
    private long lastTs = 0;

    public void reset() {
        this.lastRx = TrafficStats.getTotalRxBytes();
        this.lastTx = TrafficStats.getTotalTxBytes();
        this.lastTs = SystemClock.elapsedRealtime();
    }

    public long[] sample() {
        long now = SystemClock.elapsedRealtime();
        long rx = TrafficStats.getTotalRxBytes();
        long tx = TrafficStats.getTotalTxBytes();
        if (rx == -1 || tx == -1) {
            return new long[]{-1, -1};
        }
        if (this.lastRx < 0 || this.lastTs == 0) {
            this.lastRx = rx;
            this.lastTx = tx;
            this.lastTs = now;
            return new long[]{0, 0};
        }
        long dt = now - this.lastTs;
        if (dt <= 0) {
            return new long[]{0, 0};
        }
        long drx = rx - this.lastRx;
        long dtx = tx - this.lastTx;
        if (drx < 0 || dtx < 0) {
            this.lastRx = rx;
            this.lastTx = tx;
            this.lastTs = now;
            return new long[]{0, 0};
        }
        this.lastRx = rx;
        this.lastTx = tx;
        this.lastTs = now;
        long rxRate = (drx * 1000) / dt;
        long txRate = (1000 * dtx) / dt;
        return new long[]{rxRate, txRate};
    }
}
