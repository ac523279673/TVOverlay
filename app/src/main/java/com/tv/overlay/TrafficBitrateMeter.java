package com.tv.overlay;

import android.os.SystemClock;
import android.util.Log;
import java.util.ArrayDeque;
import java.util.Locale;

/* JADX INFO: loaded from: classes.dex */
final class TrafficBitrateMeter {
    private static final long HOLD_MS = 5000;
    private static final long MIN_TOTAL_DT_MS = 900;
    private static final long WINDOW_MS = 6000;
    private static volatile String lastDebug = "未采样";
    private static volatile String loggedDebug = "";
    private long holdAt;
    private long holdBps;
    private long lastElapsed;
    private String pkg;
    private long lastRx = -1;
    private final ArrayDeque<long[]> samples = new ArrayDeque<>();

    TrafficBitrateMeter() {
    }

    static String lastDebugText() {
        return lastDebug;
    }

    private static void publishDebug(String msg) {
        lastDebug = msg;
        if (!msg.equals(loggedDebug)) {
            loggedDebug = msg;
            Log.i("TvTrafficMeter", msg);
        }
    }

    synchronized long sample(String packageName, long rxBytes) {
        long avg;
        if (packageName != null) {
            if (packageName.length() != 0) {
                if (!packageName.equals(this.pkg)) {
                    reset();
                    this.pkg = packageName;
                }
                long now = SystemClock.elapsedRealtime();
                if (rxBytes < 0) {
                    if (this.holdBps > 0 && now - this.holdAt <= HOLD_MS) {
                        publishDebug(this.pkg + " 暂无快照 hold=" + fmtBps(this.holdBps));
                        return this.holdBps;
                    }
                    publishDebug(this.pkg + " 暂无接收字节快照");
                    return 0L;
                }
                if (this.lastRx >= 0 && rxBytes >= this.lastRx) {
                    long dt = now - this.lastElapsed;
                    if (dt >= 250) {
                        long delta = rxBytes - this.lastRx;
                        this.samples.addLast(new long[]{now, delta, dt});
                    }
                } else if (this.lastRx >= 0) {
                    // 计数器回退（设备重启/统计重置）：清空旧窗口样本，避免跨重置区间算出异常均值
                    this.samples.clear();
                    this.holdBps = 0L;
                    this.holdAt = 0L;
                }
                this.lastRx = rxBytes;
                this.lastElapsed = now;
                prune(now);
                long totalBytes = 0;
                long totalDt = 0;
                for (long[] s : this.samples) {
                    totalBytes += s[1];
                    totalDt += s[2];
                }
                if (totalDt >= MIN_TOTAL_DT_MS) {
                    if (totalDt > 0) {
                        double d = totalBytes;
                        Double.isNaN(d);
                        double d2 = totalDt;
                        Double.isNaN(d2);
                        avg = Math.round((d * 1000.0d) / d2);
                    } else {
                        avg = 0;
                    }
                    if (avg >= 30000 && avg <= 500000000) {
                        this.holdBps = avg;
                        this.holdAt = now;
                        publishDebug(this.pkg + " rx=" + rxBytes + " avg=" + fmtBps(avg) + " window=" + totalDt + "ms");
                        return avg;
                    }
                    this.holdBps = 0L;
                }
                long avg2 = this.holdBps;
                if (avg2 > 0 && now - this.holdAt <= HOLD_MS) {
                    publishDebug(this.pkg + " rx=" + rxBytes + " hold=" + fmtBps(this.holdBps));
                    return this.holdBps;
                }
                publishDebug(this.pkg + " rx=" + rxBytes + " 速率不足");
                return 0L;
            }
        }
        reset();
        publishDebug("无前台视频应用");
        return 0L;
    }

    synchronized void reset() {
        this.pkg = null;
        this.lastRx = -1L;
        this.lastElapsed = 0L;
        this.holdBps = 0L;
        this.holdAt = 0L;
        this.samples.clear();
    }

    private void prune(long now) {
        while (!this.samples.isEmpty() && now - this.samples.peekFirst()[0] > WINDOW_MS) {
            this.samples.removeFirst();
        }
    }

    private static String fmtBps(long bps) {
        double d = bps;
        Double.isNaN(d);
        double mbps = d / 1000000.0d;
        if (mbps >= 1.0d) {
            return String.format(Locale.US, "%.2fMbps", Double.valueOf(mbps));
        }
        StringBuilder sb = new StringBuilder();
        double d2 = bps;
        Double.isNaN(d2);
        return sb.append(Math.round(d2 / 1000.0d)).append("Kbps").toString();
    }
}
