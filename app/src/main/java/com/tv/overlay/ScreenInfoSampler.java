package com.tv.overlay;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/* JADX INFO: loaded from: classes.dex */
final class ScreenInfoSampler {
    static final int TONE_PRIMARY = 0;
    static final int TONE_SECONDARY = 1;
    private static final long SHIZUKU_STARTUP_GRACE_MS = 4500L;
    private final Context ctx;
    private Object displayWatcher;
    private Snapshot lastSnapshot;
    private final Prefs prefs;
    private RootCaptureProbe rootProbe;
    private SystemCaptureProbe systemProbe;
    private boolean lastShizukuRoute;
    private long shizukuGraceUntilMs;

    ScreenInfoSampler(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.prefs = new Prefs(this.ctx);
    }

    void start(Handler handler, Runnable onChange) {
        if (Build.VERSION.SDK_INT >= 17) {
            try {
                this.displayWatcher = new DisplayWatcher17(this.ctx, handler, onChange);
            } catch (Throwable th) {
            }
        }
        try {
            this.rootProbe = new RootCaptureProbe(this.ctx, onChange);
            this.rootProbe.start();
        } catch (Throwable th2) {
        }
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                this.systemProbe = new SystemCaptureProbe(this.ctx, onChange);
                this.systemProbe.start();
            } catch (Throwable th3) {
            }
        }
    }

    void stop() {
        Object w = this.displayWatcher;
        this.displayWatcher = null;
        if (w != null) {
            try {
                ((DisplayWatcher17) w).stop();
            } catch (Throwable th) {
            }
        }
        RootCaptureProbe rp = this.rootProbe;
        this.rootProbe = null;
        if (rp != null) {
            try {
                rp.stop();
            } catch (Throwable th2) {
            }
        }
        SystemCaptureProbe sp = this.systemProbe;
        this.systemProbe = null;
        if (sp != null) {
            try {
                sp.stop();
            } catch (Throwable th3) {
            }
        }
    }

    String sample(long totalDownBytesPerSec) {
        return sampleData(totalDownBytesPerSec).plain();
    }

    void onSpecsDisabled() {
        this.lastShizukuRoute = false;
        this.shizukuGraceUntilMs = 0L;
        this.lastSnapshot = null;
    }

    SpecsData sampleData(long totalDownBytesPerSec) {
        this.lastSnapshot = null;
        if (!this.prefs.showSpecs()) {
            return new SpecsData();
        }
        boolean rootRoute = this.prefs.rootMode();
        boolean shizukuRoute = Build.VERSION.SDK_INT >= 24 && !rootRoute && this.prefs.systemCapture();
        if (shizukuRoute && !this.lastShizukuRoute) {
            this.shizukuGraceUntilMs = SystemClock.elapsedRealtime() + SHIZUKU_STARTUP_GRACE_MS;
        }
        this.lastShizukuRoute = shizukuRoute;
        boolean sysRoute = Build.VERSION.SDK_INT >= 24 && (this.prefs.systemCapture() || this.prefs.rootMode());
        RootCaptureProbe.Result root = null;
        if (rootRoute) {
            try {
                root = RootCaptureProbe.readFresh(this.ctx);
            } catch (Throwable th) {
            }
        }
        SystemCaptureProbe.Result sys = null;
        if (sysRoute) {
            try {
                sys = SystemCaptureProbe.readFresh(this.ctx);
            } catch (Throwable th2) {
            }
        }
        boolean foregroundNoise = SystemCaptureProbe.isForegroundNoise();
        if (foregroundNoise) {
            // 桌面/本应用在前台时，不沿用旧视频结果，也不读取仍在后台播放的播放器上报
            if (sys != null && !sys.displayOutput) {
                sys = null;
            }
            root = null;
        }
        boolean hasSys = sys != null && sys.hasSpec();
        boolean hasRoot = root != null && root.hasSpec();
        boolean sysVideo = hasSys && !sys.displayOutput;
        long netEstimateBps = (!rootRoute && sysVideo && sys != null && sys.netEstimateBps > 0 && this.prefs.specsNetEstimate()) ? sys.netEstimateBps : -1L;
        android.util.Log.i("TVOverlayTrace", "sample sys=" + (sys == null ? "null" : ("disp=" + sys.displayOutput + " " + sys.width + "x" + sys.height + " " + sys.mode)) + " root=" + (root == null ? "null" : root.summary()));
        if (hasSys && sys.displayOutput) {
            Snapshot s = new Snapshot();
            s.source = this.ctx.getString(R.string.specs_source_hdmi);
            s.mode = sys.mode;
            s.width = sys.width;
            s.height = sys.height;
            s.rateLabel = DisplayProbe.refreshLabel(sys.refreshRate);
            return remember(s);
        }
        PlayerInfo.Result player = foregroundNoise ? null : readPlayerReport();
        if (player != null && player.hasSpec()) {
            PlayerInfo.Builder pb = player.buildUpon();
            if (sysVideo) {
                pb.forceMode(sys.mode);
                pb.forceSize(sys.width, sys.height);
                pb.forceVideoCodec(sys.videoCodec);
            } else {
                pb.clearMode();
            }
            PlayerInfo.Result merged = pb.build();
            if (hasRoot) {
                merged = fillMissingFromRoot(merged, root);
            }
            if (sysVideo) {
                merged = fillMissingFromSystem(merged, sys);
            }
            boolean estimated = false;
            if (netEstimateBps > 0 && merged.bitrateBps <= 0 && merged.playbackBitrateBps <= 0) {
                merged = merged.buildUpon().playbackBitrate(netEstimateBps).build();
                estimated = true;
            }
            Snapshot s = fromPlayer(this.ctx.getString(R.string.specs_source_player), merged);
            s.totalEstimated = estimated;
            return remember(s);
        }
        if (rootRoute && sysVideo) {
            PlayerInfo.Builder b = new PlayerInfo.Builder();
            b.mode(sys.mode);
            if (sys.width > 0 && sys.height > 0) {
                b.size(sys.width, sys.height);
            }
            b.videoCodec(sys.videoCodec);
            boolean rootBitrate = applyRoot(b, root);
            PlayerInfo.Result r = b.build();
            PlayerInfo.Result r2 = fillMissingScalarsFromSystem(r, sys);
            String src = rootBitrate ? this.ctx.getString(R.string.specs_source_direct) : this.ctx.getString(R.string.specs_source_system);
            return remember(fromPlayer(src, r2));
        }
        if (rootRoute && hasRoot) {
            PlayerInfo.Builder b2 = new PlayerInfo.Builder();
            boolean rootBitrate2 = applyRoot(b2, root);
            String src2 = rootBitrate2 ? this.ctx.getString(R.string.specs_source_direct) : this.ctx.getString(R.string.specs_source_system);
            return remember(fromPlayer(src2, b2.build()));
        }
        if (sysVideo) {
            PlayerInfo.Builder b3 = new PlayerInfo.Builder();
            b3.mode(sys.mode);
            if (sys.width > 0 && sys.height > 0) {
                b3.size(sys.width, sys.height);
            }
            b3.fps(sys.refreshRate);
            b3.videoCodec(sys.videoCodec);
            b3.bitDepth(sys.bitDepth);
            b3.pixelFormat(sys.pixelFormat);
            b3.videoBitrate(sys.videoBitrateBps);
            b3.audioBitrate(sys.audioBitrateBps);
            boolean estimated3 = false;
            if (netEstimateBps > 0 && sys.videoBitrateBps <= 0) {
                b3.playbackBitrate(netEstimateBps);
                estimated3 = true;
            }
            Snapshot s3 = fromPlayer(this.ctx.getString(R.string.specs_source_system), b3.build());
            s3.totalEstimated = estimated3;
            return remember(s3);
        }
        if (hasSys && sys.displayOutput) {
            Snapshot s2 = new Snapshot();
            s2.source = this.ctx.getString(R.string.specs_source_hdmi);
            s2.mode = sys.mode;
            s2.width = sys.width;
            s2.height = sys.height;
            s2.rateLabel = DisplayProbe.refreshLabel(sys.refreshRate);
            return remember(s2);
        }
        if (shizukuRoute && SystemClock.elapsedRealtime() < this.shizukuGraceUntilMs) {
            // 刚开启 Shizuku 路线时等待首次系统采样，避免短暂回落到物理分辨率
            return new SpecsData();
        }
        DisplayProbe.Result d = DisplayProbe.collect(this.ctx);
        if (d == null) {
            return new SpecsData();
        }
        if (d.width <= 0 || d.height <= 0) {
            return new SpecsData();
        }
        Snapshot s3 = new Snapshot();
        s3.source = this.ctx.getString(R.string.specs_source_hdmi);
        s3.mode = d.hdrLabel;
        s3.width = d.width;
        s3.height = d.height;
        s3.rateLabel = DisplayProbe.refreshLabel(d.refreshRate);
        return remember(s3);
    }

    private SpecsData remember(Snapshot s) {
        this.lastSnapshot = s;
        return buildSpecs(this.ctx, this.prefs, s);
    }

    Snapshot lastSnapshot() {
        return this.lastSnapshot;
    }

    static final class Snapshot {
        int bitDepth;
        int height;
        String mode;
        String pixelFormat;
        String rateLabel;
        String source;
        String videoCodec;
        int width;
        long totalBitrateBps = -1;
        long videoBitrateBps = -1;
        boolean totalEstimated;
        long audioBitrateBps = -1;

        Snapshot() {
        }
    }

    private Snapshot fromPlayer(String source, PlayerInfo.Result r) {
        Snapshot s = new Snapshot();
        s.source = source;
        if (r == null) {
            return s;
        }
        s.mode = r.mode;
        s.width = r.width;
        s.height = r.height;
        s.rateLabel = fpsLabel(r.refreshRate);
        s.videoCodec = r.videoCodec;
        s.bitDepth = r.bitDepth;
        s.pixelFormat = r.pixelFormat;
        s.videoBitrateBps = r.bitrateBps;
        s.audioBitrateBps = r.audioBitrateBps;
        if (r.playbackBitrateBps > 0) {
            s.totalBitrateBps = r.playbackBitrateBps;
        } else if (r.bitrateBps > 0 && r.audioBitrateBps > 0) {
            s.totalBitrateBps = r.bitrateBps + r.audioBitrateBps;
        }
        return s;
    }

    static final class SpecToken {
        final String label;
        final int tone;
        final String value;

        SpecToken(String label, String value, int tone) {
            this.label = label;
            this.value = value == null ? "" : value;
            this.tone = tone;
        }

        String plain() {
            return (this.label == null || this.label.length() <= 0) ? this.value : this.label + " " + this.value;
        }
    }

    static final class SpecLine {
        final List<SpecToken> tokens = new ArrayList();

        SpecLine() {
        }

        void add(String label, String value, int tone) {
            this.tokens.add(new SpecToken(label, value, tone));
        }

        boolean isEmpty() {
            return this.tokens.isEmpty();
        }

        String plain() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < this.tokens.size(); i++) {
                if (i > 0) {
                    sb.append(" · ");
                }
                sb.append(this.tokens.get(i).plain());
            }
            return sb.toString();
        }
    }

    static final class SpecsData {
        final SpecLine line1 = new SpecLine();
        final SpecLine line2 = new SpecLine();
        final SpecLine line3 = new SpecLine();

        SpecsData() {
        }

        boolean isEmpty() {
            return this.line1.isEmpty() && this.line2.isEmpty() && this.line3.isEmpty();
        }

        String plain() {
            StringBuilder out = new StringBuilder();
            appendLine(out, this.line1);
            appendLine(out, this.line2);
            appendLine(out, this.line3);
            return out.toString();
        }

        private static void appendLine(StringBuilder out, SpecLine line) {
            if (line.isEmpty()) {
                return;
            }
            if (out.length() > 0) {
                out.append('\n');
            }
            out.append(line.plain());
        }
    }

    SpecsData buildSpecs(Snapshot s) {
        return buildSpecs(this.ctx, this.prefs, s);
    }

    static SpecsData buildSpecs(Context ctx, Prefs prefs, Snapshot s) {
        return buildSpecsInternal(ctx, prefs, s, false);
    }

    static SpecsData buildSpecsForPreview(Context ctx, Prefs prefs, Snapshot s) {
        return buildSpecsInternal(ctx, prefs, s, true);
    }

    private static SpecsData buildSpecsInternal(Context ctx, Prefs prefs, Snapshot s, boolean forceLabels) {
        SpecsData data = new SpecsData();
        if (s == null || !prefs.showSpecs()) {
            return data;
        }
        boolean hideEmpty = prefs.specsHideEmpty();
        boolean valuesOnly = !forceLabels && prefs.specsValuesOnly();
        if (prefs.showSpecField(0) && nonEmpty(s.source)) {
            data.line1.add(null, s.source, 1);
        }
        if (prefs.showSpecField(1)) {
            if (nonEmpty(s.mode)) {
                data.line1.add(null, s.mode, 0);
            } else if (!hideEmpty) {
                data.line1.add(null, "----", 0);
            }
        }
        if (prefs.showSpecField(2)) {
            if (s.width > 0 && s.height > 0) {
                data.line1.add(null, s.width + "×" + s.height, 0);
            } else if (!hideEmpty) {
                data.line1.add(null, "----", 0);
            }
        }
        if (prefs.showSpecField(3)) {
            if (nonEmpty(s.rateLabel)) {
                data.line1.add(null, s.rateLabel, 0);
            } else if (!hideEmpty) {
                data.line1.add(null, "--", 0);
            }
        }
        if (prefs.showSpecField(4)) {
            if (s.totalEstimated && s.totalBitrateBps > 0) {
                addMaybe(data.line2, ctx.getString(R.string.spec_lbl_total_est), "≈" + bitrateLabel(s.totalBitrateBps), valuesOnly, hideEmpty);
            } else {
                addMaybe(data.line2, ctx.getString(R.string.spec_lbl_total), s.totalBitrateBps > 0 ? bitrateLabel(s.totalBitrateBps) : null, valuesOnly, hideEmpty);
            }
        }
        if (prefs.showSpecField(5)) {
            addMaybe(data.line2, ctx.getString(R.string.spec_lbl_video), s.videoBitrateBps > 0 ? bitrateLabel(s.videoBitrateBps) : null, valuesOnly, hideEmpty);
        }
        if (prefs.showSpecField(6)) {
            addMaybe(data.line2, ctx.getString(R.string.spec_lbl_audio), s.audioBitrateBps > 0 ? bitrateLabel(s.audioBitrateBps) : null, valuesOnly, hideEmpty);
        }
        if (prefs.showSpecField(7)) {
            addMaybe(data.line3, ctx.getString(R.string.spec_lbl_decoder), nonEmpty(s.videoCodec) ? s.videoCodec : null, valuesOnly, hideEmpty);
        }
        if (prefs.showSpecField(8)) {
            addMaybe(data.line3, ctx.getString(R.string.spec_lbl_depth), s.bitDepth > 0 ? s.bitDepth + " bit" : null, valuesOnly, hideEmpty);
        }
        if (prefs.showSpecField(9)) {
            addMaybe(data.line3, ctx.getString(R.string.spec_lbl_pixfmt), pixelFormatLabel(s.pixelFormat), valuesOnly, hideEmpty);
        }
        return data;
    }

    private static String bitrateLabel(long bps) {
        return bps > 0 ? Fmt.bitrateForOverlay(bps) : "--";
    }

    private static String pixelFormatLabel(String raw) {
        if (nonEmpty(raw)) {
            return raw.trim().toUpperCase(Locale.US);
        }
        return null;
    }

    private static void addMaybe(SpecLine line, String label, String value, boolean valuesOnly, boolean hideEmpty) {
        if (value == null || value.length() == 0) {
            if (hideEmpty) {
                return;
            } else {
                value = "--";
            }
        }
        line.add(valuesOnly ? null : label, value, 0);
    }

    private static boolean applyRoot(PlayerInfo.Builder b, RootCaptureProbe.Result root) {
        if (b == null || root == null) {
            return false;
        }
        long overall = root.bitrateBps > 0 ? root.bitrateBps : root.localBitrateBps;
        if (overall > 0) {
            b.playbackBitrate(overall);
        }
        if (root.videoBitrateBps > 0) {
            b.videoBitrate(root.videoBitrateBps);
        }
        if (root.audioBitrateBps > 0) {
            b.audioBitrate(root.audioBitrateBps);
        }
        if (root.fps > 0.0f) {
            b.fps(root.fps);
        }
        if (root.bitDepth > 0) {
            b.bitDepth(root.bitDepth);
        }
        if (root.pixelFormat != null && root.pixelFormat.length() > 0) {
            b.pixelFormat(root.pixelFormat);
        }
        return overall > 0 || root.videoBitrateBps > 0 || root.audioBitrateBps > 0;
    }

    private static PlayerInfo.Result fillMissingFromRoot(PlayerInfo.Result r, RootCaptureProbe.Result root) {
        if (r == null || root == null) {
            return r;
        }
        PlayerInfo.Builder b = r.buildUpon();
        applyRoot(b, root);
        return b.build();
    }

    private static PlayerInfo.Result fillMissingFromSystem(PlayerInfo.Result r, SystemCaptureProbe.Result sys) {
        if (r == null || sys == null) {
            return r;
        }
        PlayerInfo.Builder b = r.buildUpon();
        b.fps(sys.refreshRate).videoCodec(sys.videoCodec).bitDepth(sys.bitDepth).pixelFormat(sys.pixelFormat).videoBitrate(sys.videoBitrateBps).audioBitrate(sys.audioBitrateBps);
        return b.build();
    }

    private static PlayerInfo.Result fillMissingScalarsFromSystem(PlayerInfo.Result r, SystemCaptureProbe.Result sys) {
        if (r == null || sys == null) {
            return r;
        }
        PlayerInfo.Builder b = r.buildUpon();
        b.fps(sys.refreshRate).bitDepth(sys.bitDepth).pixelFormat(sys.pixelFormat)
                .videoBitrate(sys.videoBitrateBps).audioBitrate(sys.audioBitrateBps);
        return b.build();
    }

    private PlayerInfo.Result readPlayerReport() {
        try {
            PlayerInfo.Result r = PlayerInfo.readBroadcastReport(this.ctx);
            if (r != null && r.hasSpec()) {
                return r;
            }
        } catch (Throwable th) {
        }
        if (Build.VERSION.SDK_INT >= 21) {
            try {
                PlayerInfo.Result r2 = PlayerInfoProbe21.read(this.ctx);
                if (r2 == null || !r2.hasSpec()) {
                    return null;
                }
                return r2;
            } catch (Throwable th2) {
                return null;
            }
        }
        return null;
    }

    static String formatLine(String source, String mode, int width, int height, float refreshRate, String bitrate) {
        return formatLineInternal(source, mode, width, height, DisplayProbe.refreshLabel(refreshRate), bitrate);
    }

    static String formatPlayerLine(String source, String mode, int width, int height, float fps, String bitrate) {
        return formatLineInternal(source, mode, width, height, fpsLabel(fps), bitrate);
    }

    private static String formatLineInternal(String source, String mode, int width, int height, String rateLabel, String bitrate) {
        StringBuilder sb = new StringBuilder();
        if (source != null && source.length() > 0) {
            sb.append(source).append(" · ");
        }
        sb.append((mode == null || mode.length() <= 0) ? "----" : mode);
        sb.append(" · ");
        if (width > 0 && height > 0) {
            sb.append(width).append((char) 215).append(height);
        } else {
            sb.append("----");
        }
        if (rateLabel != null && rateLabel.length() > 0) {
            sb.append('@').append(rateLabel);
        }
        sb.append(" · ").append((bitrate == null || bitrate.length() <= 0) ? "--" : bitrate);
        return sb.toString();
    }

    static String fpsLabel(float fps) {
        if (fps <= 0.0f || Float.isNaN(fps) || Float.isInfinite(fps)) {
            return "";
        }
        double d = fps;
        Double.isNaN(d);
        double dRound = Math.round(d * 1000.0d);
        Double.isNaN(dRound);
        double v = dRound / 1000.0d;
        int nearest = (int) Math.round(v);
        double d2 = nearest;
        Double.isNaN(d2);
        if (Math.abs(v - d2) < 5.0E-4d) {
            return nearest + " fps";
        }
        String s = String.format(Locale.US, "%.3f", Double.valueOf(v));
        while (s.endsWith("0")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1);
        }
        return s + " fps";
    }

    private static String join(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                sb.append(" · ");
            }
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    private static boolean nonEmpty(String s) {
        return s != null && s.length() > 0;
    }
}
