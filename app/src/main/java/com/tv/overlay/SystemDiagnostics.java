package com.tv.overlay;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Build;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/* JADX INFO: loaded from: classes.dex */
final class SystemDiagnostics {

    static final class Report {
        final String filePath;
        final String fullText;
        final String summary;

        Report(String summary, String fullText, String filePath) {
            this.summary = summary;
            this.fullText = fullText;
            this.filePath = filePath;
        }
    }

    private SystemDiagnostics() {
    }

    static Report run(Context ctx) {
        String[] strArr;
        int i;
        String out;
        Context app = ctx.getApplicationContext();
        Context ui = L10n.localized(ctx);
        Prefs prefs = new Prefs(app);
        StringBuilder sb = new StringBuilder();
        sb.append(ui.getString(R.string.diag_file_title)).append('\n');
        sb.append("time=").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())).append('\n');
        sb.append("device=").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        sb.append("android=").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("package=").append(app.getPackageName()).append('\n');
        sb.append("accessibilityEnabled=").append(OverlayAccessibilityService.isEnabled(app)).append('\n');
        sb.append("specsEnabled=").append(prefs.showSpecs()).append('\n');
        sb.append("rootMode=").append(prefs.rootMode()).append('\n');
        sb.append("systemCapture=").append(prefs.systemCapture()).append('\n');
        sb.append("pendingSpecsEnable=").append(prefs.pendingSpecsEnable()).append('\n');
        sb.append("fntvPlayerForeground=").append(RootCaptureProbe.isTargetForeground()).append('\n');
        sb.append("videoTargetPackage=").append(RootCaptureProbe.getTargetPackage()).append('\n');
        sb.append("trafficMeter=").append(TrafficBitrateMeter.lastDebugText()).append('\n');
        sb.append("rootStatus=").append(RootCaptureProbe.lastStatusText()).append('\n');
        sb.append("rootResult=").append(RootCaptureProbe.lastResultSummary()).append('\n');
        sb.append("shizukuStatus=").append(statusName(ui, ShizukuController.status(app))).append('\n');
        sb.append("shizukuInfo=").append(ShizukuController.info(app)).append('\n');
        String probeStatus = Build.VERSION.SDK_INT >= 24 ? SystemCaptureProbe.lastStatusText() : "unsupported";
        String probeResult = Build.VERSION.SDK_INT >= 24 ? SystemCaptureProbe.lastResultSummary() : "unsupported";
        sb.append("lastProbeStatus=").append(probeStatus).append('\n');
        sb.append("lastProbeResult=").append(probeResult).append('\n');
        try {
            PlayerInfo.Result player = PlayerInfo.readBroadcastReport(app);
            if (player != null) {
                appendResult(sb, "playerActive", player);
            }
        } catch (Throwable th) {
        }
        try {
            DisplayProbe.Result d = DisplayProbe.collect(app);
            sb.append("display=").append(d.hdrLabel).append(' ').append(d.width).append('x').append(d.height).append('@').append(d.refreshRate).append('\n');
        } catch (Throwable t) {
            sb.append("displayError=").append(t).append('\n');
        }
        String homePkg = null;
        try {
            Intent home = new Intent("android.intent.action.MAIN");
            home.addCategory("android.intent.category.HOME");
            ResolveInfo ri = app.getPackageManager().resolveActivity(home, 65536);
            if (ri != null && ri.activityInfo != null) {
                homePkg = ri.activityInfo.packageName;
            }
        } catch (Throwable th2) {
        }
        sb.append("homePackage=").append(homePkg).append('\n');
        String fg = null;
        try {
            if (Build.VERSION.SDK_INT >= 21) {
                fg = new ForegroundAppTracker().update(app, System.currentTimeMillis());
            }
        } catch (Throwable th3) {
        }
        sb.append("foregroundByUsage=").append(fg).append('\n');
        if (ShizukuController.isGranted(app)) {
            sb.append("\n===== SurfaceFlinger raw probe =====\n");
            String out2 = ShizukuController.exec(app, "dumpsys SurfaceFlinger 2>/dev/null; echo '__TVTO_SF_LIST__'; dumpsys SurfaceFlinger --list 2>/dev/null", 6000);
            if (out2 == null) {
                sb.append("exec failed/timeout\n");
            } else {
                int marker = out2.indexOf("__TVTO_SF_LIST__");
                String dump = marker >= 0 ? out2.substring(0, marker) : out2;
                String list = marker >= 0 ? out2.substring("__TVTO_SF_LIST__".length() + marker) : "";
                List<SurfaceFlingerParser.Layer> layers = SurfaceFlingerParser.parseLayers(dump);
                SurfaceFlingerParser.Layer best = SurfaceFlingerParser.pickBest(layers, fg, homePkg, app.getPackageName());
                sb.append("parsedLayers=").append(layers.size()).append('\n');
                sb.append("bestLayer=").append(best == null ? "null" : best.name).append('\n');
                if (best != null) {
                    sb.append("bestLayerPackage=").append(best.pkg).append('\n');
                    sb.append("bestLayerWidth=").append(best.width).append('\n');
                    sb.append("bestLayerHeight=").append(best.height).append('\n');
                    sb.append("bestLayerMode=").append(best.mode).append('\n');
                    sb.append("bestLayerDataspace=").append(best.dataspace).append('\n');
                    sb.append("bestLayerFormat=").append(best.format).append('\n');
                    sb.append("bestLayerBitDepth=").append(SurfaceFlingerParser.bitDepthFromFormat(best.format)).append('\n');
                    sb.append("bestLayerPixelFormat=").append(SurfaceFlingerParser.pixelFormatFromHwc(best.format)).append('\n');
                    sb.append("bestLayerHdrTypes=").append(best.hdrMetadataTypes).append('\n');
                    sb.append("bestLayerSurfaceView=").append(best.surfaceView).append('\n');
                    sb.append("bestLayerProtected=").append(best.protectedContent).append('\n');
                    sb.append("bestLayerYuv=").append(best.yuv).append('\n');
                    String alt = SurfaceFlingerParser.pickLatencyName(best.name, list);
                    if (alt == null || alt.length() <= 0 || alt.equals(best.name)) {
                        i = 0;
                        strArr = new String[]{best.name};
                    } else {
                        strArr = new String[]{best.name, alt};
                        i = 0;
                    }
                    String[] names = strArr;
                    int length = names.length;
                    while (i < length) {
                        String alt2 = alt;
                        String alt3 = names[i];
                        String[] names2 = names;
                        int i2 = length;
                        String lat = ShizukuController.exec(app, "dumpsys SurfaceFlinger --latency " + shellQuote(alt3), 2500);
                        sb.append("\n--- latency name=").append(alt3).append(" ---\n");
                        if (lat == null) {
                            sb.append("null/timeout\n");
                            out = out2;
                        } else {
                            SurfaceFlingerParser.Latency parsed = SurfaceFlingerParser.parseLatency(lat, System.nanoTime());
                            out = out2;
                            sb.append("valid=").append(parsed.valid).append(" fresh=").append(parsed.fresh).append(" fps=").append(parsed.fps).append(" ageMs=").append(parsed.frameAgeMs).append('\n');
                            sb.append(limit(lat, 6000)).append('\n');
                        }
                        i++;
                        layers = layers;
                        marker = marker;
                        alt = alt2;
                        names = names2;
                        length = i2;
                        out2 = out;
                        best = best;
                    }
                }
                sb.append("\n--- layer list ---\n").append(limit(list, 16000)).append('\n');
                sb.append("\n--- SurfaceFlinger dump (truncated) ---\n").append(limit(dump, 160000)).append('\n');
            }
        } else {
            sb.append('\n').append(ui.getString(R.string.diag_file_no_shizuku)).append('\n');
        }
        String path = null;
        try {
            File dir = app.getExternalFilesDir(null);
            File dir2 = dir == null ? app.getFilesDir() : dir;
            if (dir2 != null && !dir2.exists()) {
                dir2.mkdirs();
            }
            File f = new File(dir2, "tvoverlay-system-diag-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt");
            FileOutputStream fos = new FileOutputStream(f);
            try {
                fos.write(sb.toString().getBytes("UTF-8"));
                fos.flush();
            } finally {
                fos.close();
            }
            path = f.getAbsolutePath();
        } catch (Throwable t2) {
            sb.append("\nwriteDiagFileError=").append(t2).append('\n');
        }
        String saved = path != null ? ui.getString(R.string.diag_saved_fmt, path)
                : ui.getString(R.string.diag_save_failed);
        String summary = ui.getString(R.string.diag_summary_fmt,
                Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT,
                statusName(ui, ShizukuController.status(app)),
                ui.getString(prefs.systemCapture() ? R.string.diag_state_on : R.string.diag_state_off),
                L10n.probeStatus(ui, probeStatus),
                L10n.probeStatus(ui, probeResult),
                saved);
        return new Report(summary, sb.toString(), path);
    }

    private static void appendResult(StringBuilder sb, String name, PlayerInfo.Result r) {
        sb.append(name).append("=mode=").append(r.mode).append(" size=").append(r.width).append('x').append(r.height).append(" fps=").append(r.refreshRate).append(" vCodec=").append(r.videoCodec).append(" depth=").append(r.bitDepth).append(" pix=").append(r.pixelFormat).append(" container=").append(r.container).append(" type=").append(r.playbackType).append(" vBitrate=").append(r.bitrateBps).append(" playBitrate=").append(r.playbackBitrateBps).append(" bufferMs=").append(r.bufferDurationMs).append(" fileSize=").append(r.fileSizeBytes).append(" aCodec=").append(r.audioCodec).append(" ch=").append(r.audioChannels).append(" aBitrate=").append(r.audioBitrateBps).append(" sampleRate=").append(r.audioSampleRate).append('\n');
    }

    static String statusName(Context ctx, int status) {
        int res;
        switch (status) {
            case 1:
                res = R.string.diag_status_not_running;
                break;
            case 2:
                res = R.string.diag_status_connected_unauthorized;
                break;
            case 3:
                res = R.string.diag_status_granted;
                break;
            default:
                res = R.string.diag_status_unsupported;
                break;
        }
        return ctx != null ? ctx.getString(res) : "";
    }

    private static String limit(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "\n... [truncated " + (s.length() - max) + " chars]";
    }

    private static String shellQuote(String s) {
        return s == null ? "''" : "'" + s.replace("'", "'\\''") + "'";
    }
}
