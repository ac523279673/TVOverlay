package com.tv.overlay;

import android.content.Context;
import android.app.LocaleManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small locale helpers for UI text assembled outside resources. */
final class L10n {
    private static final Pattern LAYER_COUNT = Pattern.compile(" · (\\d+) 层 · ");

    private L10n() {
    }

    /** Returns a context whose resources follow the app-specific locale (API 33+). */
    static Context localized(Context ctx) {
        if (ctx == null || Build.VERSION.SDK_INT < 33) {
            return ctx;
        }
        try {
            LocaleManager lm = (LocaleManager) ctx.getSystemService(Context.LOCALE_SERVICE);
            LocaleList ll = lm == null ? null : lm.getApplicationLocales(ctx.getPackageName());
            if (ll == null || ll.isEmpty()) {
                return ctx;
            }
            Configuration c = new Configuration(ctx.getResources().getConfiguration());
            c.setLocales(ll);
            return ctx.createConfigurationContext(c);
        } catch (Throwable ignored) {
            return ctx;
        }
    }

    static boolean isChinese(Context ctx) {
        if (ctx == null) {
            return false;
        }
        Configuration c = ctx.getResources().getConfiguration();
        if (Build.VERSION.SDK_INT >= 24) {
            if (!c.getLocales().isEmpty()) {
                return "zh".equals(c.getLocales().get(0).getLanguage());
            }
        }
        return c.locale != null && "zh".equals(c.locale.getLanguage());
    }

    /** Converts the fixed Chinese probe statuses into English when the app UI is English. */
    static String probeStatus(Context ctx, String s) {
        if (s == null || isChinese(ctx)) {
            return s;
        }
        if ("未启动 root 直读".equals(s)) return "Root direct read not started";
        if ("画面信息已关闭".equals(s)) return "Display info is off";
        if ("未启用 root 直读".equals(s)) return "Root direct read is off";
        if ("等待前台视频画面".equals(s)) return "Waiting for foreground video";
        if ("root 直读无响应，重新启动".equals(s)) return "Root direct read not responding; restarting";
        if ("正在启动 root 直读…".equals(s)) return "Starting root direct read…";
        if ("root 授权被拒绝或失败".equals(s)) return "Root permission denied or failed";
        if ("等待视频应用进程".equals(s)) return "Waiting for video app process";
        if ("root 直读：等待播放信息".equals(s)) return "Root direct: waiting for playback info";
        if ("root 直读：未找到媒体参数".equals(s)) return "Root direct: no media parameters found";
        if ("root 辅助已退出（su 不可用或未授权）".equals(s)) return "Root helper exited (su unavailable or denied)";
        if ("无".equals(s)) return "None";
        if ("未采样".equals(s)) return "Not sampled";
        if ("前台为桌面或本应用，等待显示输出采样".equals(s)) return "Home or this app is in the foreground; waiting for display output";
        if ("系统级采集需要 Android 7.0+".equals(s)) return "System capture requires Android 7.0+";
        if ("显示输出模式（未启用 Shizuku / root）".equals(s)) return "Display output mode (Shizuku / root not enabled)";
        if ("Shizuku 未运行".equals(s)) return "Shizuku is not running";
        if ("Shizuku 已连接但未授权".equals(s)) return "Shizuku connected but not authorized";
        if ("Shizuku 不可用".equals(s)) return "Shizuku unavailable";
        if ("前台为桌面或本应用（未取到当前显示输出）".equals(s)) return "Home or this app is in the foreground (no display output)";
        if ("视频层无新帧（可能已暂停/缓冲）".equals(s)) return "Video layer has no new frames (paused or buffering)";
        if ("SurfaceFlinger --latency 无帧数据，无法确认正在播放".equals(s)) return "SurfaceFlinger --latency has no frame data; cannot confirm playback";

        if (s.startsWith("当前显示输出：")) {
            return "Current display output: " + s.substring("当前显示输出：".length());
        }
        if (s.startsWith("root 直读异常：")) {
            return "Root direct error: " + s.substring("root 直读异常：".length());
        }
        if (s.startsWith("root 直读失败：")) {
            return "Root direct failed: " + s.substring("root 直读失败：".length());
        }
        if (s.startsWith("无法启动 root 直读：")) {
            return "Cannot start root direct read: " + s.substring("无法启动 root 直读：".length());
        }
        if (s.startsWith("root 直读：")) {
            return "Root direct: " + s.substring("root 直读：".length());
        }
        if (s.startsWith("采样异常: ")) {
            return "Sample error: " + s.substring("采样异常: ".length());
        }
        if (s.startsWith("未发现视频 SurfaceView 层 (")) {
            return "No video SurfaceView layer found (" + s.substring("未发现视频 SurfaceView 层 (".length());
        }
        if (s.startsWith("系统 dump：")) {
            String rest = s.substring("系统 dump：".length());
            rest = LAYER_COUNT.matcher(rest).replaceAll(" · $1 layers · ");
            rest = rest.replace(" · latency无数据", " · no latency data")
                    .replace(" · 暂停/缓冲保留", " · paused/buffering (kept)");
            return "System dump: " + rest;
        }
        int dumpFail = s.indexOf(" 执行 dumpsys 超时/失败 (");
        if (dumpFail >= 0) {
            String route = s.substring(0, dumpFail);
            String rest = s.substring(dumpFail + " 执行 dumpsys 超时/失败 (".length());
            rest = rest.replace(" · 连续失败 ", " · consecutive failures: ");
            return route + " dumpsys timeout/failed (" + rest;
        }
        return s;
    }
}