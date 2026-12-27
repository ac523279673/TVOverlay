package com.tv.overlay;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/* JADX INFO: loaded from: classes.dex */
final class RootCaptureProbe {
    static final String FNTV_PACKAGE = "com.trim.tv";
    static final long RESULT_MAX_AGE_MS = 6000;
    private static final long STALE_MS = 8000;
    private static final long TICK_MS = 500;
    private static volatile String detectedPackage;
    private static volatile Result lastResult;
    private static volatile String targetPackage;
    private static volatile String trafficRxPkg;
    private final Context ctx;
    private int failures;
    private Handler handler;
    private long lastLineAt;
    private final Handler mainHandler;
    private long nextAttemptAt;
    private final Runnable onChange;
    private boolean permissionDenied;
    private final Prefs prefs;
    private Process proc;
    private Thread readerThread;
    private String runningPackage;
    private boolean sawOutput;
    private volatile boolean started;
    private HandlerThread thread;
    private static volatile String lastStatus = "未启动 root 直读";
    private static volatile boolean targetForeground = false;
    private static volatile long trafficRxBytes = -1;
    private static volatile long trafficRxAt = 0;

    static final class Result {
        final long audioBitrateBps;
        final int bitDepth;
        final long bitrateBps;
        final float fps;
        final long localBitrateBps;
        final String packageName;
        final String pixelFormat;
        final long sampledAt;
        final long trafficRxBytes;
        final long videoBitrateBps;

        Result(String packageName, float fps, long bitrateBps, long videoBitrateBps, long audioBitrateBps, long localBitrateBps, long trafficRxBytes, int bitDepth, String pixelFormat, long sampledAt) {
            this.packageName = packageName;
            this.fps = fps;
            this.bitrateBps = bitrateBps;
            this.videoBitrateBps = videoBitrateBps;
            this.audioBitrateBps = audioBitrateBps;
            this.localBitrateBps = localBitrateBps;
            this.trafficRxBytes = trafficRxBytes;
            this.bitDepth = bitDepth;
            this.pixelFormat = pixelFormat;
            this.sampledAt = sampledAt;
        }

        boolean hasSpec() {
            return this.fps > 0.0f || this.bitrateBps > 0 || this.localBitrateBps > 0 || this.bitDepth > 0 || RootCaptureProbe.nonEmpty(this.pixelFormat);
        }

        boolean fresh(long now, long maxAgeMs) {
            return this.sampledAt > 0 && now >= this.sampledAt && now - this.sampledAt <= maxAgeMs;
        }

        boolean sameAs(Result o) {
            if (o == null || Math.abs(this.fps - o.fps) > 0.05f || this.bitrateBps != o.bitrateBps || this.localBitrateBps != o.localBitrateBps || this.videoBitrateBps != o.videoBitrateBps || this.audioBitrateBps != o.audioBitrateBps || this.bitDepth != o.bitDepth) {
                return false;
            }
            if (this.packageName != null ? !this.packageName.equals(o.packageName) : o.packageName != null) {
                return false;
            }
            return RootCaptureProbe.eq(this.pixelFormat, o.pixelFormat);
        }

        String summary() {
            StringBuilder sb = new StringBuilder();
            if (RootCaptureProbe.nonEmpty(this.packageName)) {
                sb.append(this.packageName).append(" · ");
            }
            sb.append(this.fps > 0.0f ? ScreenInfoSampler.fpsLabel(this.fps) : "--fps");
            sb.append(" · ");
            long b = this.bitrateBps > 0 ? this.bitrateBps : this.localBitrateBps;
            sb.append(b > 0 ? Fmt.bitrateBps(b) : "--");
            if (this.bitDepth > 0) {
                sb.append(" · ").append(this.bitDepth).append("bit");
            }
            if (RootCaptureProbe.nonEmpty(this.pixelFormat)) {
                sb.append(" · ").append(this.pixelFormat);
            }
            return sb.toString();
        }
    }

    RootCaptureProbe(Context ctx, Runnable onChange) {
        this.ctx = ctx.getApplicationContext();
        this.prefs = new Prefs(this.ctx);
        this.onChange = onChange;
        this.mainHandler = new Handler(this.ctx.getMainLooper());
    }

    static void setTargetForeground(boolean foreground) {
        targetForeground = foreground;
        if (!foreground) {
            if (FNTV_PACKAGE.equals(targetPackage)) {
                targetPackage = null;
                return;
            }
            return;
        }
        targetPackage = FNTV_PACKAGE;
    }

    static boolean isTargetForeground() {
        return targetForeground;
    }

    static void onForegroundWindowChanged(String pkg, boolean homeOrSelf) {
        if (homeOrSelf) {
            targetForeground = false;
            targetPackage = null;
            lastResult = null;
            return;
        }
        if (!targetForeground && pkg != null && pkg.length() > 0
                && targetPackage != null && !pkg.equals(targetPackage)) {
            targetPackage = null;
            lastResult = null;
        }
    }

    static void setDetectedVideoPackage(String pkg) {
        detectedPackage = pkg;
        if (pkg != null && pkg.length() > 0) {
            targetPackage = pkg;
        } else if (targetPackage != null && !targetForeground) {
            targetPackage = null;
        }
    }

    static String getTargetPackage() {
        return targetPackage;
    }

    static long readTrafficRxBytes(String pkg) {
        if (pkg == null || !pkg.equals(trafficRxPkg) || trafficRxAt <= 0 || SystemClock.elapsedRealtime() - trafficRxAt > RESULT_MAX_AGE_MS) {
            return -1L;
        }
        return trafficRxBytes;
    }

    private void updateTrafficRx(String pkg, long rxBytes) {
        if (pkg == null || pkg.length() == 0 || rxBytes < 0) {
            return;
        }
        if (!pkg.equals(trafficRxPkg)) {
            trafficRxBytes = -1L;
        }
        trafficRxPkg = pkg;
        trafficRxBytes = rxBytes;
        trafficRxAt = SystemClock.elapsedRealtime();
    }

    static Result readFresh(Context ctx) {
        String target;
        Result r = lastResult;
        if (r == null || (target = targetPackage) == null || target.length() == 0 || r.packageName == null || !target.equals(r.packageName)) {
            return null;
        }
        Prefs p = new Prefs(ctx);
        if (!p.showSpecs() || !p.rootMode()) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (r.fresh(now, RESULT_MAX_AGE_MS)) {
            return r;
        }
        return null;
    }

    static String lastStatusText() {
        return lastStatus;
    }

    static String lastResultSummary() {
        Result r = lastResult;
        return r == null ? "无" : r.summary();
    }

    static void resetSnapshot() {
        lastResult = null;
        targetPackage = null;
        detectedPackage = null;
        trafficRxPkg = null;
        trafficRxBytes = -1L;
        trafficRxAt = 0L;
        lastStatus = "未启动 root 直读";
    }

    static boolean checkRootAvailable() {
        return checkRootAvailable(null);
    }

    static boolean checkRootAvailable(final AtomicBoolean cancel) {
        String text;
        Process p = null;
        final StringBuilder out = new StringBuilder();
        if (cancel != null && cancel.get()) {
            return false;
        }
        try {
            final Process fp = new ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start();
            p = fp;
            Thread t = new Thread(new Runnable() { // from class: com.tv.overlay.RootCaptureProbe.1
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        BufferedReader br = new BufferedReader(new InputStreamReader(fp.getInputStream(), Charset.forName("UTF-8")));
                        while (true) {
                            String line = br.readLine();
                            if (line != null) {
                                synchronized (out) {
                                    try {
                                        if (out.length() < 400) {
                                            out.append(line).append('\n');
                                        }
                                    } catch (Throwable th) {
                                        throw th;
                                    }
                                }
                            } else {
                                return;
                            }
                        }
                    } catch (Throwable th2) {
                    }
                }
            }, "tvto-root-check");
            t.setDaemon(true);
            t.start();
            long deadline = SystemClock.elapsedRealtime() + STALE_MS;
            while (SystemClock.elapsedRealtime() < deadline) {
                if (cancel != null && cancel.get()) {
                    break;
                }
                try {
                    int code = p.exitValue();
                    t.join(400L);
                    synchronized (out) {
                        text = out.toString();
                    }
                    return code == 0 && text.contains("uid=0");
                } catch (IllegalThreadStateException e) {
                    try {
                        Thread.sleep(100L);
                    } catch (InterruptedException e2) {
                        if (cancel != null) {
                            cancel.set(true);
                        }
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        } catch (Throwable th) {
        }
        if (p != null) {
            try {
                p.destroy();
            } catch (Throwable th2) {
            }
        }
        return false;
    }

    void start() {
        if (this.started) {
            return;
        }
        this.started = true;
        this.thread = new HandlerThread("tvto-rootprobe");
        this.thread.setDaemon(true);
        this.thread.start();
        this.handler = new Handler(this.thread.getLooper());
        this.handler.postDelayed(new Runnable() { // from class: com.tv.overlay.RootCaptureProbe.2
            @Override // java.lang.Runnable
            public void run() {
                if (RootCaptureProbe.this.started) {
                    try {
                        RootCaptureProbe.this.tick();
                    } catch (Throwable t) {
                        RootCaptureProbe.lastStatus = "root 直读异常：" + RootCaptureProbe.shortText(String.valueOf(t));
                        RootCaptureProbe.this.stopProcess();
                        RootCaptureProbe.this.clearResult();
                    } finally {
                        if (RootCaptureProbe.this.started && RootCaptureProbe.this.handler != null) {
                            RootCaptureProbe.this.handler.postDelayed(this, RootCaptureProbe.TICK_MS);
                        }
                    }
                }
            }
        }, 300L);
    }

    void stop() {
        this.started = false;
        Handler h = this.handler;
        this.handler = null;
        if (h != null) {
            try {
                h.removeCallbacksAndMessages(null);
            } catch (Throwable th) {
            }
        }
        stopProcess();
        HandlerThread t = this.thread;
        this.thread = null;
        if (t != null) {
            try {
                t.quit();
            } catch (Throwable th2) {
            }
        }
        clearResult();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void tick() {
        String target = targetPackage;
        boolean needRun = this.prefs.showSpecs() && this.prefs.rootMode() && target != null && target.length() > 0;
        long now = SystemClock.elapsedRealtime();
        if (!needRun) {
            if (this.proc != null) {
                stopProcess();
            }
            this.failures = 0;
            this.nextAttemptAt = 0L;
            this.lastLineAt = 0L;
            if (!this.prefs.showSpecs()) {
                lastStatus = "画面信息已关闭";
            } else if (!this.prefs.rootMode()) {
                lastStatus = "未启用 root 直读";
            } else {
                lastStatus = "等待前台视频画面";
            }
            clearResult();
            return;
        }
        if (this.proc != null && this.runningPackage != null && !this.runningPackage.equals(target)) {
            stopProcess();
            this.failures = 0;
            this.nextAttemptAt = 0L;
            this.lastLineAt = 0L;
            clearResult();
        }
        if (this.proc == null) {
            if (now < this.nextAttemptAt) {
                return;
            }
            startProcess();
        } else if (this.lastLineAt > 0 && now - this.lastLineAt > STALE_MS) {
            android.util.Log.i("TVOverlayTrace", "root stale now-last=" + (now - this.lastLineAt));
            lastStatus = "root 直读无响应，重新启动";
            stopProcess();
            this.failures++;
            this.nextAttemptAt = backoffMs() + now;
            clearResult();
        }
    }

    private long backoffMs() {
        if (this.permissionDenied) {
            return 60000L;
        }
        if (this.failures <= 1) {
            return 1500L;
        }
        if (this.failures == 2) {
            return 4000L;
        }
        if (this.failures == 3) {
            return STALE_MS;
        }
        return 30000L;
    }

    private void startProcess() {
        this.permissionDenied = false;
        this.sawOutput = false;
        String watchPkg = targetPackage;
        if (watchPkg == null || watchPkg.length() == 0) {
            return;
        }
        android.util.Log.i("TVOverlayTrace", "root startProcess pkg=" + watchPkg);
        this.runningPackage = watchPkg;
        String codePath = this.ctx.getPackageCodePath();
        String command = "CLASSPATH=" + shellQuote(codePath) + " app_process /system/bin com.tv.overlay.RootMemProbe --watch " + shellQuote(watchPkg) + " 1500 --stdin";
        try {
            final Process p = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
            this.proc = p;
            this.lastLineAt = SystemClock.elapsedRealtime();
            lastStatus = "正在启动 root 直读…";
            Thread rt = new Thread(new Runnable() { // from class: com.tv.overlay.RootCaptureProbe.3
                @Override // java.lang.Runnable
                public void run() {
                    RootCaptureProbe.this.readLoop(p);
                }
            }, "tvto-root-reader");
            rt.setDaemon(true);
            this.readerThread = rt;
            rt.start();
        } catch (Throwable t) {
            this.proc = null;
            this.failures++;
            this.nextAttemptAt = SystemClock.elapsedRealtime() + backoffMs();
            lastStatus = "无法启动 root 直读：" + shortText(String.valueOf(t));
            clearResult();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void readLoop(Process p) {
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), Charset.forName("UTF-8")));
            while (true) {
                String line = br.readLine();
                if (line == null) {
                    break;
                }
                this.lastLineAt = SystemClock.elapsedRealtime();
                handleLine(line);
            }
        } catch (Throwable th) {
            android.util.Log.i("TVOverlayTrace", "root readLoop err=" + th);
        }
        android.util.Log.i("TVOverlayTrace", "root readLoop EOF proc=" + (p == this.proc));
        onProcessExit(p);
    }

    private void handleLine(String raw) {
        if (raw == null) {
            return;
        }
        String line = raw.trim();
        if (line.length() == 0) {
            return;
        }
        android.util.Log.i("TVOverlayTrace", "root line=" + line);
        if (!line.startsWith("state=")) {
            String lower = line.toLowerCase(Locale.US);
            if (lower.contains("permission denied") || lower.contains("not allowed") || lower.contains("not permitted") || lower.contains("denied")) {
                this.permissionDenied = true;
                lastStatus = "root 授权被拒绝或失败";
                return;
            } else {
                if (lower.contains("classnotfound") || lower.contains("unable to open") || lower.contains("error") || lower.contains("killed")) {
                    lastStatus = "root 直读失败：" + shortText(line);
                    return;
                }
                return;
            }
        }
        this.sawOutput = true;
        String state = valueOf(line, "state");
        String linePkg = this.runningPackage != null ? this.runningPackage : targetPackage;
        long rxBytes = parseLong(valueOf(line, "trafficRxBytes"));
        if (rxBytes > 0) {
            updateTrafficRx(linePkg, rxBytes);
        }
        if (!"ok".equals(state)) {
            if ("nopid".equals(state)) {
                lastStatus = "等待视频应用进程";
                clearResult();
                return;
            } else if ("empty".equals(state)) {
                lastStatus = "root 直读：等待播放信息";
                clearResult();
                return;
            } else {
                if ("error".equals(state)) {
                    String msg = valueOf(line, "msg");
                    lastStatus = "root 直读失败：" + shortText(msg != null ? msg : "error");
                    clearResult();
                    return;
                }
                return;
            }
        }
        String pix = clean(valueOf(line, "pix"));
        float fps = parseFloat(valueOf(line, "fps"));
        long bps = parseLong(valueOf(line, "bitrateBps"));
        long videoBps = parseLong(valueOf(line, "videoBitrateBps"));
        long audioBps = parseLong(valueOf(line, "audioBitrateBps"));
        long localBps = parseLong(valueOf(line, "localBitrateBps"));
        int depth = parseInt(valueOf(line, "bitDepth"));
        long scan = parseLong(valueOf(line, "scanMs"));
        String pkg = linePkg;
        Result r = new Result(pkg, fps, bps, videoBps, audioBps, localBps, rxBytes, (depth > 0 || !nonEmpty(pix)) ? depth : bitDepthFromPixelFormat(pix), pix, System.currentTimeMillis());
        if (r.hasSpec()) {
            this.failures = 0;
            Result prev = lastResult;
            lastResult = r;
            lastStatus = "root 直读：" + r.summary() + (scan > 0 ? " · " + scan + "ms" : "");
            if (!r.sameAs(prev)) {
                notifyChange();
                return;
            }
            return;
        }
        lastStatus = "root 直读：未找到媒体参数";
        clearResult();
    }

    private void onProcessExit(Process p) {
        if (this.proc != p) {
            return;
        }
        this.proc = null;
        this.readerThread = null;
        if (this.started) {
            android.util.Log.i("TVOverlayTrace", "root processExit saw=" + this.sawOutput + " status=" + lastStatus);
            this.failures++;
            long now = SystemClock.elapsedRealtime();
            this.nextAttemptAt = backoffMs() + now;
            if (this.permissionDenied) {
                lastStatus = "root 授权被拒绝或失败";
            } else if (!this.sawOutput) {
                lastStatus = "root 辅助已退出（su 不可用或未授权）";
            }
            clearResult();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void stopProcess() {
        Process p = this.proc;
        this.proc = null;
        this.readerThread = null;
        this.runningPackage = null;
        trafficRxPkg = null;
        trafficRxBytes = -1L;
        trafficRxAt = 0L;
        if (p == null) {
            return;
        }
        try {
            OutputStream os = p.getOutputStream();
            if (os != null) {
                os.close();
            }
        } catch (Throwable th) {
        }
        try {
            p.destroy();
        } catch (Throwable th2) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void clearResult() {
        Result prev = lastResult;
        lastResult = null;
        if (prev != null) {
            notifyChange();
        }
    }

    private void notifyChange() {
        if (this.onChange == null) {
            return;
        }
        if (this.mainHandler == null) {
            this.onChange.run();
        } else {
            this.mainHandler.post(this.onChange);
        }
    }

    private static String valueOf(String line, String key) {
        String prefix = key + "=";
        int from = 0;
        while (true) {
            int i = line.indexOf(prefix, from);
            if (i < 0) {
                return null;
            }
            if (i == 0 || line.charAt(i - 1) == ' ') {
                int end = line.indexOf(32, prefix.length() + i);
                return end < 0 ? line.substring(prefix.length() + i) : line.substring(prefix.length() + i, end);
            }
            from = i + prefix.length();
        }
    }

    private static String clean(String v) {
        if (v == null) {
            return null;
        }
        String s = v.trim();
        if (s.length() == 0 || "-".equals(s)) {
            return null;
        }
        return s;
    }

    private static int bitDepthFromPixelFormat(String pix) {
        if (pix == null) {
            return 0;
        }
        String p = pix.toLowerCase(Locale.US);
        if (p.contains("p016") || p.contains("16le") || p.contains("16be")) {
            return 16;
        }
        if (p.contains("p012") || p.contains("12le") || p.contains("12be")) {
            return 12;
        }
        if (p.contains("p010") || p.contains("10le") || p.contains("10be")) {
            return 10;
        }
        if (!p.startsWith("yuv") && !p.startsWith("nv") && !p.startsWith("p0") && !p.startsWith("ayuv")) {
            return 0;
        }
        return 8;
    }

    private static int parseInt(String s) {
        String strTrim;
        if (s == null) {
            strTrim = "";
        } else {
            try {
                strTrim = s.trim();
            } catch (Throwable th) {
                return 0;
            }
        }
        try {
            return Integer.parseInt(strTrim);
        } catch (Throwable th) {
            return 0;
        }
    }

    private static long parseLong(String s) {
        String strTrim;
        if (s == null) {
            strTrim = "";
        } else {
            try {
                strTrim = s.trim();
            } catch (Throwable th) {
                return -1L;
            }
        }
        try {
            return Long.parseLong(strTrim);
        } catch (Throwable th) {
            return -1L;
        }
    }

    private static float parseFloat(String s) {
        String strTrim;
        if (s == null) {
            strTrim = "";
        } else {
            try {
                strTrim = s.trim();
            } catch (Throwable th) {
                return 0.0f;
            }
        }
        try {
            return Float.parseFloat(strTrim);
        } catch (Throwable th) {
            return 0.0f;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String shortText(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replace('\n', ' ').replace('\r', ' ').trim();
        return t.length() > 90 ? t.substring(0, 90) + "…" : t;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean nonEmpty(String s) {
        return s != null && s.length() > 0;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean eq(String a, String b) {
        if (a == null) {
            return b == null;
        }
        return a.equals(b);
    }

    private static String shellQuote(String s) {
        return s == null ? "''" : "'" + s.replace("'", "'\\''") + "'";
    }
}
