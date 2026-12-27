package com.tv.overlay;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* JADX INFO: loaded from: classes.dex */
final class SystemCaptureProbe {
    private static final int CMD_TIMEOUT_MS = 6000;
    private static final int LATENCY_TIMEOUT_MS = 1800;
    private static final long METRICS_CACHE_MS = 5000;
    static final long POLL_INTERVAL_MS = 2000;
    static final long RESULT_MAX_AGE_MS = 12000;
    private static final long NET_EST_WINDOW_MS = 13000L;
    private static final long NET_EST_MIN_SPAN_MS = 10000L;
    private static final long NET_EST_HOLD_MS = 15000L;
    private static volatile long lastAttemptAt;
    private static volatile Result lastResult;
    private static volatile String lastStatus = "未采样";
    private static volatile SystemCaptureProbe sInstance;
    private static volatile boolean foregroundNoise;
    private CodecMetrics cachedMetrics;
    private long cachedMetricsAtMs;
    private final Context ctx;
    private Handler handler;
    private final String homePackage;
    private String lastGoodPackage;
    private String lastVideoCodec;
    private String lastVideoCodecKey;
    private float lastVideoFps;
    private String lastVideoFpsKey;
    private Handler mainHandler;
    private final Runnable onChange;
    private final Prefs prefs;
    private boolean started;
    private HandlerThread thread;
    private final ForegroundAppTracker fgTracker = new ForegroundAppTracker();
    private int cachedMetricsUid = -1;
    private int probeFailures;
    private int logBitratePid = -1;
    private String logBitrateLayerKey;
    private boolean logBitrateFetched;
    private long logBitrateFirstTryAt;
    private long logBitrateLastTryAt;
    private long logVideoBitrateBps = -1L;
    private long logAudioBitrateBps = -1L;
    private String netEstimatePkg;
    private final ArrayDeque<long[]> netEstimateSamples = new ArrayDeque<>();
    private long netEstimateHoldBps = -1L;
    private long netEstimateHoldAt;
    private long netEstimateLoggedBps = -1L;

    SystemCaptureProbe(Context ctx, Runnable onChange) {
        this.ctx = ctx.getApplicationContext();
        this.prefs = new Prefs(this.ctx);
        this.onChange = onChange;
        this.mainHandler = new Handler(this.ctx.getMainLooper());
        String hp = null;
        try {
            Intent home = new Intent("android.intent.action.MAIN");
            home.addCategory("android.intent.category.HOME");
            ResolveInfo ri = this.ctx.getPackageManager().resolveActivity(home, 65536);
            if (ri != null && ri.activityInfo != null) {
                hp = ri.activityInfo.packageName;
            }
        } catch (Throwable th) {
        }
        this.homePackage = hp;
    }

    static final class Result {
        final long audioBitrateBps;
        final long netEstimateBps;
        final int bitDepth;
        final boolean displayOutput;
        final int height;
        final String layerName;
        final String mode;
        final String packageName;
        final String pixelFormat;
        final float refreshRate;
        final long sampledAt;
        final long trafficRxBytes;
        final long videoBitrateBps;
        final String videoCodec;
        final int width;

        Result(String mode, int width, int height, float refreshRate, String layerName, String videoCodec, int bitDepth, String pixelFormat, long sampledAt, boolean displayOutput, String packageName, long trafficRxBytes, long videoBitrateBps, long audioBitrateBps, long netEstimateBps) {
            this.mode = mode == null ? "SDR" : mode;
            this.width = width;
            this.height = height;
            this.refreshRate = refreshRate;
            this.layerName = layerName;
            this.videoCodec = videoCodec;
            this.bitDepth = bitDepth;
            this.pixelFormat = pixelFormat;
            this.sampledAt = sampledAt;
            this.displayOutput = displayOutput;
            this.packageName = packageName;
            this.trafficRxBytes = trafficRxBytes;
            this.videoBitrateBps = videoBitrateBps;
            this.audioBitrateBps = audioBitrateBps;
            this.netEstimateBps = netEstimateBps;
        }

        boolean hasSpec() {
            return this.width > 0 && this.height > 0;
        }

        boolean fresh(long now, long maxAgeMs) {
            return this.sampledAt > 0 && now >= this.sampledAt && now - this.sampledAt <= maxAgeMs;
        }

        boolean sameAs(Result o) {
            if (o == null || this.width != o.width || this.height != o.height || Math.abs(this.refreshRate - o.refreshRate) > 0.05f) {
                return false;
            }
            if (this.mode != null ? !this.mode.equals(o.mode) : o.mode != null) {
                return false;
            }
            if (this.layerName != null ? !this.layerName.equals(o.layerName) : o.layerName != null) {
                return false;
            }
            if (this.bitDepth != o.bitDepth) {
                return false;
            }
            if (this.videoCodec != null ? !this.videoCodec.equals(o.videoCodec) : o.videoCodec != null) {
                return false;
            }
            if (this.pixelFormat != null ? !this.pixelFormat.equals(o.pixelFormat) : o.pixelFormat != null) {
                return false;
            }
            if (this.displayOutput != o.displayOutput) {
                return false;
            }
            if (this.packageName != null ? !this.packageName.equals(o.packageName) : o.packageName != null) {
                return false;
            }
            if (this.videoBitrateBps != o.videoBitrateBps || this.audioBitrateBps != o.audioBitrateBps || this.netEstimateBps != o.netEstimateBps) {
                return false;
            }
            return true;
        }

        String summary() {
            StringBuilder sb = new StringBuilder();
            sb.append(this.mode).append(" · ").append(this.width).append((char) 215).append(this.height);
            if (this.refreshRate > 0.0f) {
                sb.append('@').append(DisplayProbe.refreshLabel(this.refreshRate));
            }
            if (this.videoCodec != null && this.videoCodec.length() > 0) {
                sb.append(" · ").append(this.videoCodec);
            }
            if (this.videoBitrateBps > 0) {
                sb.append(" · ").append(Fmt.bitrateBps(this.videoBitrateBps));
            }
            if (this.netEstimateBps > 0) {
                sb.append(" · ≈").append(Fmt.bitrateBps(this.netEstimateBps));
            }
            if (this.bitDepth > 0) {
                sb.append(" · ").append(this.bitDepth).append("bit");
            }
            if (this.pixelFormat != null && this.pixelFormat.length() > 0) {
                sb.append(" · ").append(this.pixelFormat);
            }
            if (this.layerName != null && this.layerName.length() > 0) {
                sb.append(" · ").append(this.layerName);
            }
            return sb.toString();
        }
    }

    static boolean isForegroundNoise() {
        return foregroundNoise;
    }

    /**
     * 无障碍窗口变化时立即标记前台状态并作废旧视频结果，避免退出视频回桌面后
     * 仍沿用上一轮 12 秒有效期内的视频规格。
     */
    static void onForegroundWindowChanged(String pkg, boolean homeOrSelf) {
        if (pkg == null || pkg.length() == 0) {
            return;
        }
        foregroundNoise = homeOrSelf;
        SystemCaptureProbe inst = sInstance;
        Result prev = lastResult;
        if (prev != null && !prev.displayOutput) {
            boolean switched = homeOrSelf || prev.packageName == null || !pkg.equals(prev.packageName);
            if (switched) {
                lastResult = null;
                if (inst != null) {
                    inst.notifyChange();
                }
            }
        }
        if (homeOrSelf) {
            lastStatus = "前台为桌面或本应用，等待显示输出采样";
        }
    }

    static Result readFresh(Context ctx) {
        Result r = lastResult;
        if (r == null) {
            return null;
        }
        Prefs p = new Prefs(ctx);
        if (!p.showSpecs() || (!p.systemCapture() && !p.rootMode())) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (!r.fresh(now, RESULT_MAX_AGE_MS)) {
            return null;
        }
        return r;
    }

    static String lastStatusText() {
        return lastStatus;
    }

    static String lastResultSummary() {
        Result r = lastResult;
        return r == null ? "无" : r.summary();
    }

    void start() {
        if (this.started) {
            return;
        }
        this.started = true;
        sInstance = this;
        this.thread = new HandlerThread("tvto-sysprobe");
        this.thread.setDaemon(true);
        this.thread.start();
        this.handler = new Handler(this.thread.getLooper());
        this.handler.postDelayed(new Runnable() { // from class: com.tv.overlay.SystemCaptureProbe.1
            @Override // java.lang.Runnable
            public void run() {
                if (SystemCaptureProbe.this.started) {
                    try {
                        SystemCaptureProbe.this.probeOnce();
                    } catch (Throwable t) {
                        SystemCaptureProbe.lastStatus = "采样异常: " + t;
                        SystemCaptureProbe.this.clearResult();
                    } finally {
                        if (SystemCaptureProbe.this.started && SystemCaptureProbe.this.handler != null) {
                            SystemCaptureProbe.this.handler.postDelayed(this, SystemCaptureProbe.POLL_INTERVAL_MS);
                        }
                    }
                }
            }
        }, 600L);
    }

    void stop() {
        this.started = false;
        if (sInstance == this) {
            sInstance = null;
            foregroundNoise = false;
        }
        Handler h = this.handler;
        this.handler = null;
        if (h != null) {
            try {
                h.removeCallbacksAndMessages(null);
            } catch (Throwable th) {
            }
        }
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
    /* JADX WARN: Code duplicated, block: B:281:0x0503  */
    /* JADX WARN: Code duplicated, block: B:284:0x050a A[Catch: all -> 0x050f, TRY_LEAVE, TryCatch #13 {all -> 0x050f, blocks: (B:276:0x04f0, B:284:0x050a, B:296:0x052b, B:298:0x0530), top: B:441:0x04f0 }] */
    /* JADX WARN: Code duplicated, block: B:288:0x0512  */
    /* JADX WARN: Code duplicated, block: B:293:0x0524 A[Catch: all -> 0x055f, TRY_LEAVE, TryCatch #17 {all -> 0x055f, blocks: (B:291:0x0518, B:293:0x0524), top: B:449:0x0518 }] */
    /* JADX WARN: Code duplicated, block: B:296:0x052b A[Catch: all -> 0x050f, TRY_ENTER, TryCatch #13 {all -> 0x050f, blocks: (B:276:0x04f0, B:284:0x050a, B:296:0x052b, B:298:0x0530), top: B:441:0x04f0 }] */
    /* JADX WARN: Code duplicated, block: B:309:0x0551  */
    /* JADX WARN: Code duplicated, block: B:310:0x0557  */
    /* JADX WARN: Code duplicated, block: B:313:0x0565  */
    /* JADX WARN: Code duplicated, block: B:316:0x0574 A[ADDED_TO_REGION] */
    /* JADX WARN: Code duplicated, block: B:323:0x0589  */
    /* JADX WARN: Code duplicated, block: B:435:0x0537 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:449:0x0518 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Unreachable blocks removed: 2, instructions: 2 */
    public void probeOnce() {
        lastAttemptAt = System.currentTimeMillis();
        if (Build.VERSION.SDK_INT < 24) {
            lastStatus = "系统级采集需要 Android 7.0+";
            clearResult();
            return;
        }
        boolean rootRoute = this.prefs.rootMode();
        if (!this.prefs.showSpecs() || (!this.prefs.systemCapture() && !rootRoute)) {
            lastStatus = this.prefs.showSpecs() ? "显示输出模式（未启用 Shizuku / root）" : "画面信息已关闭";
            clearResult();
            return;
        }
        if (!rootRoute) {
            int st = ShizukuController.status(this.ctx);
            if (st != 3) {
                if (st == 1) {
                    lastStatus = "Shizuku 未运行";
                } else if (st == 2) {
                    lastStatus = "Shizuku 已连接但未授权";
                } else {
                    lastStatus = "Shizuku 不可用";
                }
                clearResult();
                return;
            }
        }
        long nowMs = System.currentTimeMillis();
        String fg = this.fgTracker.update(this.ctx, nowMs);
        android.util.Log.i("TVOverlayTrace", "rawFg=" + fg);
        if (fg == null || fg.length() == 0) {
            fg = queryTopActivityPackage();
        }
        if ((fg == null || fg.length() == 0) && RootCaptureProbe.getTargetPackage() != null) {
            fg = RootCaptureProbe.getTargetPackage();
        }
        boolean noiseFg = false;
        if ("com.android.systemui".equals(fg)) {
            fg = this.lastGoodPackage;
            if (fg == null || fg.length() == 0) {
                noiseFg = true;
                clearVideoCache();
            }
        } else if (fg != null && !isNoisePackage(fg)) {
            this.lastGoodPackage = fg;
        } else if (fg != null && isNoisePackage(fg)) {
            this.lastGoodPackage = null;
            noiseFg = true;
            clearVideoCache();
            fg = null;
        }
        foregroundNoise = noiseFg;
        String pidPkg = (fg == null || fg.length() == 0) ? "com.trim.tv" : fg;
        int fgUid = -1;
        try {
            fgUid = this.ctx.getPackageManager().getApplicationInfo(pidPkg, 0).uid;
        } catch (Throwable ignored) {
        }
        String script = "dumpsys SurfaceFlinger 2>/dev/null; echo '__TVTO_SF_LIST__'; dumpsys SurfaceFlinger --list 2>/dev/null; echo '__TVTO_PID__'; pidof "
                + shellQuote(pidPkg) + " 2>/dev/null; echo '__TVTO_NET__'; "
                + "dumpsys netstats 2>/dev/null | grep -E '^ +[0-9]+ +[0-9]+'";
        long t0 = SystemClock.elapsedRealtime();
        String out = execCmd(script, CMD_TIMEOUT_MS);
        long cost = SystemClock.elapsedRealtime() - t0;
        if (out == null) {
            this.probeFailures++;
            lastStatus = (rootRoute ? "root" : "Shizuku") + " 执行 dumpsys 超时/失败 (" + cost + "ms) · 连续失败 " + this.probeFailures;
            if (this.probeFailures >= 3) {
                clearResult();
            }
            return;
        }
        this.probeFailures = 0;
        int marker = out.indexOf("__TVTO_SF_LIST__");
        String dump;
        String rest;
        if (marker >= 0) {
            dump = out.substring(0, marker);
            rest = out.substring("__TVTO_SF_LIST__".length() + marker);
        } else {
            dump = out;
            rest = "";
        }
        if (noiseFg) {
            // 桌面/本应用在前台时不再从残留 Surface 层复活后台视频应用的规格，直接显示当前显示输出
            clearVideoCache();
            if (!setDisplayOutputResult(dump)) {
                lastStatus = "前台为桌面或本应用（未取到当前显示输出）";
                clearResult();
            }
            return;
        }
        int pidMarker = rest.indexOf("__TVTO_PID__");
        String list = pidMarker >= 0 ? rest.substring(0, pidMarker) : rest;
        String pidText = pidMarker >= 0 ? rest.substring("__TVTO_PID__".length() + pidMarker).trim() : "";
        String netText = "";
        int netMarker = pidText.indexOf("__TVTO_NET__");
        if (netMarker >= 0) {
            netText = pidText.substring("__TVTO_NET__".length() + netMarker).trim();
            pidText = pidText.substring(0, netMarker).trim();
        }
        Map<Integer, Long> netRxByUid = new HashMap<>();
        if (netText.length() > 0) {
            for (String line : netText.split("\\r?\\n")) {
                try {
                    String[] netParts = line.trim().split("\\s+");
                    if (netParts.length >= 2) {
                        int uid = Integer.parseInt(netParts[0]);
                        long rx = Long.parseLong(netParts[1]);
                        netRxByUid.put(Integer.valueOf(uid), Long.valueOf(rx));
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        int fgPid = 0;
        try {
            String first = pidText.split("\\s+")[0].trim();
            fgPid = Integer.parseInt(first);
        } catch (Throwable ignored) {
        }
        List<SurfaceFlingerParser.Layer> layers = SurfaceFlingerParser.parseLayers(dump);
        SurfaceFlingerParser.Layer best = SurfaceFlingerParser.pickBest(layers, fg, this.homePackage, this.ctx.getPackageName());
        android.util.Log.i("TVOverlayTrace", "fg=" + fg + " home=" + this.homePackage + " layers=" + layers.size() + " best=" + (best == null ? "null" : best.name + " pkg=" + best.pkg + " " + best.width + "x" + best.height) + " noise=" + noiseFg + " target=" + RootCaptureProbe.getTargetPackage() + " tf=" + RootCaptureProbe.isTargetForeground());
        if (best == null) {
            android.util.Log.i("TVOverlayTrace", "bestNull branch display=" + SurfaceFlingerParser.pickDisplayOutput(dump));
            if (!RootCaptureProbe.isTargetForeground() && setDisplayOutputResult(dump)) {
                return;
            }
            lastStatus = "未发现视频 SurfaceView 层 (" + layers.size() + " layers, " + cost + "ms)";
            clearResult();
            return;
        }
        String vp = fg;
        String layerKey = videoLayerKey(best.name);
        boolean layerMatchesFg = vp != null && vp.length() > 0
                && (best.name.contains(vp) || (best.pkg != null && best.pkg.equals(vp)));
        boolean layerStrong = best.surfaceView || best.protectedContent || best.yuv;
        String alt = SurfaceFlingerParser.pickLatencyName(best.name, list);
        String[] names = alt != null && alt.length() > 0 && !alt.equals(best.name)
                ? new String[]{best.name, alt} : new String[]{best.name};
        SurfaceFlingerParser.Latency lat = SurfaceFlingerParser.Latency.INVALID;
        boolean hadValidLatency = false;
        boolean hadStaleLatency = false;
        for (String name : names) {
            String latOut = execCmd("dumpsys SurfaceFlinger --latency " + shellQuote(name), LATENCY_TIMEOUT_MS);
            if (latOut == null || latOut.length() == 0) {
                continue;
            }
            SurfaceFlingerParser.Latency cur = SurfaceFlingerParser.parseLatency(latOut, System.nanoTime());
            if (cur.valid) {
                lat = cur;
                hadValidLatency = true;
                if (cur.fresh) {
                    break;
                }
                hadStaleLatency = true;
            }
        }
        if (hadValidLatency) {
            if (!lat.fresh) {
                boolean fgUnknown = vp == null || vp.length() == 0;
                boolean stillPlayer = layerStrong
                        && (RootCaptureProbe.isTargetForeground() || fgUnknown || layerMatchesFg);
                if (!stillPlayer) {
                    if (RootCaptureProbe.isTargetForeground() || !setDisplayOutputResult(dump)) {
                        lastStatus = "视频层无新帧（可能已暂停/缓冲）"
                                + (hadStaleLatency ? " · age=" + lat.frameAgeMs + "ms" : "");
                        clearResult();
                    }
                    return;
                }
            }
        } else if (!layerStrong
                || (vp != null && !layerMatchesFg && best.pkg != null && !best.pkg.equals(vp))) {
            if (!RootCaptureProbe.isTargetForeground() && setDisplayOutputResult(dump)) {
                return;
            }
            lastStatus = "SurfaceFlinger --latency 无帧数据，无法确认正在播放";
            clearResult();
            return;
        }
        int depth = SurfaceFlingerParser.bitDepthFromFormat(best.format);
        String pix = SurfaceFlingerParser.pixelFormatFromHwc(best.format);
        String codec = null;
        long metricVideoBps = -1L;
        long metricAudioBps = -1L;
        if (fgPid > 0) {
            try {
                String rm = execCmd("dumpsys media.resource_manager 2>/dev/null", 2500);
                codec = parseActiveVideoCodec(rm, fgPid);
            } catch (Throwable ignored) {
            }
        }
        if (!rootRoute || codec == null) {
            try {
                boolean cacheFresh = !rootRoute && codec != null
                        && this.cachedMetrics != null && this.cachedMetricsUid == fgUid
                        && nowMs - this.cachedMetricsAtMs < METRICS_CACHE_MS;
                CodecMetrics cm = cacheFresh ? this.cachedMetrics : null;
                if (cm == null) {
                    String metrics = execCmd("dumpsys media.metrics --all 2>/dev/null", 3500);
                    if (metrics != null) {
                        cm = parseCodecMetrics(metrics, fgUid);
                        if (codec == null) {
                            codec = cm.videoCodec;
                            if (codec == null) {
                                codec = parseVideoCodec(metrics);
                            }
                        }
                        if (!rootRoute) {
                            this.cachedMetrics = cm;
                            this.cachedMetricsUid = fgUid;
                            this.cachedMetricsAtMs = nowMs;
                        }
                    }
                }
                if (cm != null && !rootRoute) {
                    metricVideoBps = cm.videoBitrateBps;
                    metricAudioBps = cm.audioBitrateBps;
                }
            } catch (Throwable ignored) {
            }
        }
        if (!rootRoute && fgPid > 0 && (metricVideoBps <= 0 || metricAudioBps <= 0)) {
            try {
                if (fgPid != this.logBitratePid || !layerKey.equals(this.logBitrateLayerKey)) {
                    this.logBitratePid = fgPid;
                    this.logBitrateLayerKey = layerKey;
                    this.logBitrateFetched = false;
                    this.logBitrateFirstTryAt = 0L;
                    this.logBitrateLastTryAt = 0L;
                    this.logVideoBitrateBps = -1L;
                    this.logAudioBitrateBps = -1L;
                }
                long nowElapsed = SystemClock.elapsedRealtime();
                boolean partial = (this.logVideoBitrateBps > 0) != (this.logAudioBitrateBps > 0);
                boolean retryPartial = this.logBitrateFetched && partial
                        && nowElapsed - this.logBitrateLastTryAt >= 1500
                        && nowElapsed - this.logBitrateFirstTryAt < 15000;
                if (!this.logBitrateFetched || retryPartial) {
                    if (!this.logBitrateFetched) {
                        this.logBitrateFirstTryAt = nowElapsed;
                    }
                    this.logBitrateLastTryAt = nowElapsed;
                    String logs = execCmd("logcat -d -v brief --pid=" + fgPid
                            + " -s MediaCodecRenderer:V CCodecConfig:V CCodec:V 2>/dev/null | tail -300", 1800);
                    if (logs != null) {
                        LogBitrates lb = parseLogBitrates(logs);
                        if (lb.videoBps > 0) {
                            this.logVideoBitrateBps = lb.videoBps;
                        }
                        if (lb.audioBps > 0) {
                            this.logAudioBitrateBps = lb.audioBps;
                        }
                        this.logBitrateFetched = true;
                        android.util.Log.i("TVOverlayTrace", "logcatBitrate pid=" + fgPid
                                + " video=" + this.logVideoBitrateBps + " audio=" + this.logAudioBitrateBps);
                    } else if (!this.logBitrateFetched) {
                        this.logBitrateFetched = true;
                        android.util.Log.i("TVOverlayTrace", "logcatBitrate timeout pid=" + fgPid);
                    }
                }
                if (this.logVideoBitrateBps > 0) {
                    metricVideoBps = this.logVideoBitrateBps;
                }
                if (this.logAudioBitrateBps > 0) {
                    metricAudioBps = this.logAudioBitrateBps;
                }
            } catch (Throwable ignored) {
            }
        }
        if (codec != null && codec.length() > 0) {
            this.lastVideoCodec = codec;
            this.lastVideoCodecKey = layerKey;
        } else if (layerKey.equals(this.lastVideoCodecKey) && this.lastVideoCodec != null) {
            codec = this.lastVideoCodec;
        }
        boolean freshFps = hadValidLatency && lat.fresh && lat.fps > 0f;
        boolean staleFps = hadValidLatency && !lat.fresh && lat.valid && lat.fps > 0f;
        float sfFps = freshFps ? lat.fps : 0f;
        if (freshFps) {
            this.lastVideoFps = sfFps;
            this.lastVideoFpsKey = layerKey;
        } else if (staleFps) {
            sfFps = lat.fps;
            this.lastVideoFps = sfFps;
            this.lastVideoFpsKey = layerKey;
        } else if (layerKey.equals(this.lastVideoFpsKey) && this.lastVideoFps > 0f) {
            sfFps = this.lastVideoFps;
        }
        if (sfFps <= 0f) {
            try {
                SurfaceFlingerParser.DisplayOutput dout = SurfaceFlingerParser.pickDisplayOutput(dump);
                if (dout != null && dout.refreshRate > 0f) {
                    sfFps = dout.refreshRate;
                }
            } catch (Throwable ignored) {
            }
        }
        String videoPkg = (best.pkg != null && best.pkg.length() > 0) ? best.pkg : fg;
        if (videoPkg == null || videoPkg.length() == 0) {
            videoPkg = packageFromLayerName(best.name);
        }
        RootCaptureProbe.setDetectedVideoPackage(videoPkg);
        int videoUid = -1;
        try {
            if (videoPkg != null && videoPkg.length() > 0) {
                videoUid = this.ctx.getPackageManager().getApplicationInfo(videoPkg, 0).uid;
            }
        } catch (Throwable ignored) {
        }
        long shizukuRxBytes = -1L;
        Long rxVal = netRxByUid.get(Integer.valueOf(videoUid));
        if (rxVal != null) {
            shizukuRxBytes = rxVal.longValue();
        }
        long netEstimateBps = -1L;
        if (!rootRoute && this.prefs.specsNetEstimate()
                && videoPkg != null && videoPkg.length() > 0
                && !videoPkg.equals(this.ctx.getPackageName()) && !videoPkg.equals(this.homePackage)) {
            if (metricVideoBps <= 0) {
                netEstimateBps = updateNetEstimate(videoPkg, shizukuRxBytes, SystemClock.elapsedRealtime());
            } else {
                resetNetEstimate();
            }
        } else {
            resetNetEstimate();
        }
        Result r = new Result(best.mode, best.width, best.height,
                sfFps, best.name, codec, depth, pix, System.currentTimeMillis(), false, videoPkg,
                shizukuRxBytes, metricVideoBps, metricAudioBps, netEstimateBps);
        Result prev = lastResult;
        lastResult = r;
        StringBuilder stb = new StringBuilder();
        stb.append("系统 dump：").append(r.summary());
        stb.append(" · ").append(layers.size()).append(" 层 · ").append(cost).append("ms");
        if (!hadValidLatency) {
            stb.append(" · latency无数据");
        } else if (!lat.fresh) {
            stb.append(" · 暂停/缓冲保留");
        }
        lastStatus = stb.toString();
        if (!r.sameAs(prev)) {
            notifyChange();
        }
    }

    static String parseActiveVideoCodec(String dump, int pid) {
        if (dump == null || dump.length() == 0 || pid <= 0) {
            return null;
        }
        try {
            Matcher pm = Pattern.compile("(?ms)^\\s*Pid:\\s*" + pid + "\\s*$(.*?)(?=^\\s*Pid:\\s*\\d+\\s*$|\\z)").matcher(dump);
            if (!pm.find()) {
                return null;
            }
            String block = pm.group(1);
            Matcher nm = Pattern.compile("(?m)^\\s*Name:\\s*(\\S+)").matcher(block);
            while (nm.find()) {
                String label = codecLabelFromName(nm.group(1));
                if (label != null) {
                    return label;
                }
            }
        } catch (Throwable th) {
        }
        return null;
    }

    static String codecLabelFromName(String name) {
        if (name == null || name.length() == 0) {
            return null;
        }
        String lower = name.toLowerCase(Locale.US);
        if (lower.contains("opus") || lower.contains("aac") || lower.contains("mp3") || lower.contains("flac") || lower.contains("ac3") || lower.contains("eac3") || lower.contains("ac4") || lower.contains("vorbis") || lower.contains("raw")) {
            return null;
        }
        if (lower.contains("hevc") || lower.contains("h265") || lower.contains("h.265")) {
            return "HEVC";
        }
        if (lower.contains("avc") || lower.contains("h264") || lower.contains("h.264")) {
            return "H.264";
        }
        if (lower.contains("av1")) {
            return "AV1";
        }
        if (lower.contains("vp9")) {
            return "VP9";
        }
        if (lower.contains("vp8")) {
            return "VP8";
        }
        if (lower.contains("mpeg2")) {
            return "MPEG-2";
        }
        if (!lower.contains("mpeg4") && !lower.contains("mp4v")) {
            return null;
        }
        return "MPEG-4";
    }

    static String parseVideoCodec(String dump) {
        if (dump == null || dump.length() == 0) return null;
        java.util.regex.Pattern mimeP = java.util.regex.Pattern.compile(" mime:(\\S+)");
        java.util.regex.Pattern codecP = java.util.regex.Pattern.compile(" codec:(\\S+)");
        java.util.regex.Pattern tsP = java.util.regex.Pattern.compile(" timestamp_nanos:(\\d+)");
        String last = null;
        long lastTs = -1L;
        for (String line : dump.split("\\r?\\n")) {
            if (!line.contains("mediametrics_codec_reported")) continue;
            if (!line.contains(" mode:video") || !line.contains(" encoder:0")) continue;
            long ts = -1L;
            java.util.regex.Matcher tm = tsP.matcher(line);
            if (tm.find()) {
                try {
                    ts = Long.parseLong(tm.group(1));
                } catch (Throwable ignored) {
                }
            }
            if (ts >= 0L && lastTs >= 0L && ts < lastTs) continue;
            String mime = null;
            String codecName = null;
            java.util.regex.Matcher mm = mimeP.matcher(line);
            if (mm.find()) mime = mm.group(1);
            java.util.regex.Matcher cm = codecP.matcher(line);
            if (cm.find()) codecName = cm.group(1);
            if ((mime == null || mime.length() == 0) && codecName != null) {
                String lower = codecName.toLowerCase(java.util.Locale.US);
                if (lower.contains("hevc") || lower.contains("h265")) mime = "video/hevc";
                else if (lower.contains("avc") || lower.contains("h264")) mime = "video/avc";
                else if (lower.contains("vp9")) mime = "video/x-vnd.on2.vp9";
                else if (lower.contains("av1")) mime = "video/av01";
            }
            String label = FormatLabels.videoCodecLabel(mime == null ? "" : mime,
                    codecName == null ? "" : codecName);
            if (label != null && label.length() > 0 && !label.equals("视频")) {
                last = label;
                if (ts >= 0L) lastTs = ts;
            }
        }
        return last;
    }

    static final class LogBitrates {
        final long videoBps;
        final long audioBps;

        LogBitrates(long videoBps, long audioBps) {
            this.videoBps = videoBps;
            this.audioBps = audioBps;
        }
    }

    static LogBitrates parseLogBitrates(String dump) {
        long videoBps = -1L;
        long audioBps = -1L;
        if (dump == null || dump.length() == 0) {
            return new LogBitrates(videoBps, audioBps);
        }
        Pattern videoP = Pattern.compile("MediaCodecRenderer.*mimeType=video/.*\\bbitrate=(\\d+)");
        Pattern cfgP = Pattern.compile("coded\\.bitrate\\.value\\s*=\\s*(\\d+)");
        Pattern codecP = Pattern.compile("int32_t bitrate\\s*=\\s*(\\d+)");
        for (String line : dump.split("\\r?\\n")) {
            if (line.contains("MediaCodecRenderer") && line.contains("mimeType=video/")) {
                long b = matchLong(videoP, line);
                if (b > 0L) videoBps = b;
            } else if (line.contains("CCodecConfig") || line.contains("CCodec")) {
                long b = matchLong(cfgP, line);
                if (b <= 0L) b = matchLong(codecP, line);
                if (b > 0L) audioBps = b;
            }
        }
        return new LogBitrates(videoBps, audioBps);
    }

    static final class CodecMetrics {
        final long audioBitrateBps;
        final long videoBitrateBps;
        final String videoCodec;

        CodecMetrics(String videoCodec, long videoBitrateBps, long audioBitrateBps) {
            this.videoCodec = videoCodec;
            this.videoBitrateBps = videoBitrateBps;
            this.audioBitrateBps = audioBitrateBps;
        }
    }

    static CodecMetrics parseCodecMetrics(String dump, int uid) {
        if (dump == null || dump.length() == 0) {
            return new CodecMetrics(null, -1L, -1L);
        }
        java.util.regex.Pattern mimeP = java.util.regex.Pattern.compile(" mime:(\\S+)");
        java.util.regex.Pattern codecP = java.util.regex.Pattern.compile(" codec:(\\S+)");
        java.util.regex.Pattern tsP = java.util.regex.Pattern.compile(" timestamp_nanos:(\\d+)");
        java.util.regex.Pattern bitrateP = java.util.regex.Pattern.compile("(?:^|\\s)bitrate:(-?\\d+)");
        java.util.regex.Pattern originalP = java.util.regex.Pattern.compile("(?:^|\\s)original_bitrate:(-?\\d+)");
        java.util.regex.Pattern uidP = java.util.regex.Pattern.compile(" app_uid:(\\d+)");
        String videoLabel = null;
        long videoBps = -1L;
        long audioBps = -1L;
        long lastVideoTs = -1L;
        long lastAudioTs = -1L;
        for (String line : dump.split("\\r?\\n")) {
            if (!line.contains("mediametrics_codec_reported")) continue;
            if (!line.contains(" encoder:0")) continue;
            boolean isVideo = line.contains(" mode:video");
            boolean isAudio = line.contains(" mode:audio");
            if (!isVideo && !isAudio) continue;
            if (uid > 0) {
                java.util.regex.Matcher um = uidP.matcher(line);
                if (um.find()) {
                    try {
                        if (Long.parseLong(um.group(1)) != uid) continue;
                    } catch (Throwable ignored) {
                    }
                }
            }
            long ts = -1L;
            java.util.regex.Matcher tm = tsP.matcher(line);
            if (tm.find()) {
                try {
                    ts = Long.parseLong(tm.group(1));
                } catch (Throwable ignored) {
                }
            }
            if (isVideo) {
                if (ts >= 0L && lastVideoTs >= 0L && ts < lastVideoTs) continue;
                String mime = null;
                String codecName = null;
                java.util.regex.Matcher mm = mimeP.matcher(line);
                if (mm.find()) mime = mm.group(1);
                java.util.regex.Matcher cm = codecP.matcher(line);
                if (cm.find()) codecName = cm.group(1);
                if ((mime == null || mime.length() == 0) && codecName != null) {
                    String lower = codecName.toLowerCase(java.util.Locale.US);
                    if (lower.contains("hevc") || lower.contains("h265")) mime = "video/hevc";
                    else if (lower.contains("avc") || lower.contains("h264")) mime = "video/avc";
                    else if (lower.contains("vp9")) mime = "video/x-vnd.on2.vp9";
                    else if (lower.contains("av1")) mime = "video/av01";
                }
                String label = FormatLabels.videoCodecLabel(mime == null ? "" : mime,
                        codecName == null ? "" : codecName);
                if (label != null && label.length() > 0 && !label.equals("视频")) {
                    videoLabel = label;
                }
                videoBps = extractBitrate(line, bitrateP, originalP);
                if (ts >= 0L) lastVideoTs = ts;
            } else {
                if (ts >= 0L && lastAudioTs >= 0L && ts < lastAudioTs) continue;
                audioBps = extractBitrate(line, bitrateP, originalP);
                if (ts >= 0L) lastAudioTs = ts;
            }
        }
        return new CodecMetrics(videoLabel, videoBps, audioBps);
    }

    private static long extractBitrate(String line, Pattern bitrateP, Pattern originalP) {
        long b = matchLong(bitrateP, line);
        if (b > 0) {
            return b;
        }
        long ob = matchLong(originalP, line);
        if (ob > 0) {
            return ob;
        }
        return -1L;
    }

    private static long matchLong(Pattern p, String line) {
        try {
            Matcher m = p.matcher(line);
            if (m.find()) {
                return Long.parseLong(m.group(1));
            }
            return -1L;
        } catch (Throwable th) {
            return -1L;
        }
    }

    private String execCmd(String script, int timeoutMs) {
        return this.prefs.rootMode() ? execRoot(script, timeoutMs) : ShizukuController.exec(this.ctx, script, timeoutMs);
    }

    private static String execRoot(String command, int timeoutMs) {
        Process p = null;
        final StringBuilder out = new StringBuilder();
        try {
            p = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
            final InputStream is = p.getInputStream();
            Thread reader = new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = is.read(buf)) >= 0) {
                            if (n <= 0) continue;
                            synchronized (out) {
                                if (out.length() < 4 * 1024 * 1024) {
                                    out.append(new String(buf, 0, n, java.nio.charset.Charset.forName("UTF-8")));
                                }
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }, "tvto-root-dump");
            reader.setDaemon(true);
            reader.start();
            long deadline = SystemClock.elapsedRealtime() + Math.max(1000, timeoutMs);
            while (SystemClock.elapsedRealtime() < deadline) {
                try {
                    p.exitValue();
                    reader.join(800L);
                    String text;
                    synchronized (out) {
                        text = out.toString();
                    }
                    return text.length() > 0 ? text : null;
                } catch (IllegalThreadStateException running) {
                    try {
                        Thread.sleep(50L);
                    } catch (InterruptedException ignored) {
                        break;
                    }
                }
            }
        } catch (Throwable t) {
        } finally {
            if (p != null) {
                try {
                    p.destroy();
                    if (Build.VERSION.SDK_INT >= 26) {
                        p.destroyForcibly();
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private String queryTopActivityPackage() {
        String out = execCmd("dumpsys activity activities 2>/dev/null | grep -E 'topResumedActivity=|mResumedActivity:|ResumedActivity:' | head -6", 2000);
        if (out == null || out.length() == 0) {
            return null;
        }
        String[] strArrSplit = out.split("\\r?\\n");
        int length = strArrSplit.length;
        int i = 0;
        int i2 = 0;
        while (i2 < length) {
            String line = strArrSplit[i2];
            if (line != null && line.length() != 0) {
                String[] parts = line.split("\\s+");
                int length2 = parts.length;
                int i3 = 0;
                while (i3 < length2) {
                    String raw = parts[i3];
                    String tok = raw.replace("{", "").replace("}", "");
                    int slash = tok.indexOf(47);
                    if (slash > 1) {
                        String pkg = tok.substring(i, slash);
                        if (pkg.startsWith("u0")) {
                            continue;
                        } else {
                            int dot = pkg.indexOf(46);
                            if (dot > 0 && !pkg.contains("=") && !pkg.contains(":") && !"com.android.systemui".equals(pkg)) {
                                return pkg;
                            }
                        }
                    }
                    i3++;
                    i = 0;
                }
            }
            i2++;
            i = 0;
        }
        return null;
    }

    private boolean isNoisePackage(String pkg) {
        if (pkg == null || pkg.length() == 0 || pkg.equals(this.ctx.getPackageName())) {
            return true;
        }
        if (this.homePackage != null && pkg.equals(this.homePackage)) {
            return true;
        }
        return false;
    }

    private void clearVideoCache() {
        this.lastVideoFps = 0.0f;
        this.lastVideoFpsKey = null;
        this.lastVideoCodec = null;
        this.lastVideoCodecKey = null;
        this.logBitratePid = -1;
        this.logBitrateLayerKey = null;
        this.logBitrateFetched = false;
        this.logBitrateFirstTryAt = 0L;
        this.logBitrateLastTryAt = 0L;
        this.logVideoBitrateBps = -1L;
        this.logAudioBitrateBps = -1L;
    }

    private static String videoLayerKey(String name) {
        return name == null ? "" : name.replaceAll("#\\d+$", "").trim();
    }

    private boolean setDisplayOutputResult(String dump) {
        SurfaceFlingerParser.DisplayOutput d = SurfaceFlingerParser.pickDisplayOutput(dump);
        if (d == null || d.width <= 0 || d.height <= 0) {
            clearResult();
            return false;
        }
        String str = "HDMI";
        if (!d.external && d.name != null && d.name.length() > 0) {
            str = d.name;
        }
        String source = str;
        RootCaptureProbe.setDetectedVideoPackage(null);
        resetNetEstimate();
        Result r = new Result(d.mode, d.width, d.height, d.refreshRate, source, null, 0, "", System.currentTimeMillis(), true, null, -1L, -1L, -1L, -1L);
        Result prev = lastResult;
        lastResult = r;
        lastStatus = "当前显示输出：" + r.summary();
        if (!r.sameAs(prev)) {
            notifyChange();
            return true;
        }
        return true;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void clearResult() {
        RootCaptureProbe.setDetectedVideoPackage(null);
        Result prev = lastResult;
        lastResult = null;
        if (prev != null) {
            notifyChange();
        }
    }

    private static String packageFromLayerName(String name) {
        if (name == null) {
            return null;
        }
        int lb = name.indexOf(91);
        int slash = name.indexOf(47, lb < 0 ? 0 : lb + 1);
        if (lb >= 0 && slash > lb + 1) {
            String pkg = name.substring(lb + 1, slash);
            if (pkg.indexOf(46) > 0 && !pkg.contains(" ")) {
                return pkg;
            }
        }
        return null;
    }

    private void notifyChange() {
        if (this.onChange == null) {
            return;
        }
        if (this.mainHandler != null) {
            this.mainHandler.post(this.onChange);
        } else {
            this.onChange.run();
        }
    }

    private static String shellQuote(String s) {
        return s == null ? "''" : "'" + s.replace("'", "'\\''") + "'";
    }

    private long updateNetEstimate(String pkg, long rxBytes, long elapsed) {
        if (pkg == null || pkg.length() == 0 || rxBytes < 0L) {
            return -1L;
        }
        if (!pkg.equals(this.netEstimatePkg)) {
            resetNetEstimate();
            this.netEstimatePkg = pkg;
        }
        if (!this.netEstimateSamples.isEmpty()) {
            long prevRx = this.netEstimateSamples.peekLast()[1];
            if (rxBytes < prevRx) {
                this.netEstimateSamples.clear();
                this.netEstimateHoldBps = -1L;
                this.netEstimateHoldAt = 0L;
            }
        }
        this.netEstimateSamples.addLast(new long[]{elapsed, rxBytes});
        while (this.netEstimateSamples.size() > 2) {
            java.util.Iterator<long[]> it = this.netEstimateSamples.iterator();
            it.next();
            long[] second = it.next();
            if (elapsed - second[0] >= NET_EST_WINDOW_MS) {
                this.netEstimateSamples.removeFirst();
            } else {
                break;
            }
        }
        long hold = (this.netEstimateHoldBps > 0 && elapsed - this.netEstimateHoldAt <= NET_EST_HOLD_MS) ? this.netEstimateHoldBps : -1L;
        if (this.netEstimateSamples.size() < 2) {
            return hold;
        }
        long firstElapsed = this.netEstimateSamples.peekFirst()[0];
        long firstRx = this.netEstimateSamples.peekFirst()[1];
        long span = elapsed - firstElapsed;
        if (span < NET_EST_MIN_SPAN_MS) {
            return hold;
        }
        long bytes = rxBytes - firstRx;
        if (bytes <= 0L) {
            return hold;
        }
        long bps = Math.round((bytes * 8000.0d) / span);
        if (bps < 50000L || bps > 500000000L) {
            return -1L;
        }
        this.netEstimateHoldBps = bps;
        this.netEstimateHoldAt = elapsed;
        if (this.netEstimateLoggedBps < 0 || Math.abs(bps - this.netEstimateLoggedBps) * 10L > Math.max(1L, this.netEstimateLoggedBps)) {
            this.netEstimateLoggedBps = bps;
            android.util.Log.i("TVOverlayTrace", "netEstimate pkg=" + pkg + " bps=" + bps + " span=" + span + "ms rx=" + rxBytes);
        }
        return bps;
    }

    private void resetNetEstimate() {
        this.netEstimatePkg = null;
        this.netEstimateSamples.clear();
        this.netEstimateHoldBps = -1L;
        this.netEstimateHoldAt = 0L;
        this.netEstimateLoggedBps = -1L;
    }
}
