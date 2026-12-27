package com.tv.overlay;

import android.content.Context;
import android.graphics.Point;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.WindowManager;
import java.util.Locale;

/* JADX INFO: loaded from: classes.dex */
final class DisplayProbe {
    private DisplayProbe() {
    }

    static final class Result {
        final String hdrLabel;
        final int height;
        final float refreshRate;
        final int width;

        Result(int width, int height, float refreshRate, String hdrLabel) {
            this.width = width;
            this.height = height;
            this.refreshRate = refreshRate;
            this.hdrLabel = hdrLabel;
        }
    }

    static Result collect(Context ctx) {
        int w = 0;
        int h = 0;
        float rr = 0.0f;
        int[] types = null;
        try {
            WindowManager wm = (WindowManager) ctx.getSystemService("window");
            Display d = wm == null ? null : wm.getDefaultDisplay();
            if (d != null) {
                if (Build.VERSION.SDK_INT >= 23) {
                    try {
                        int[] mode = DisplayProbe23.mode(d);
                        if (mode != null) {
                            w = mode[0];
                            h = mode[1];
                            if (mode[2] > 0) {
                                rr = mode[2] / 1000.0f;
                            }
                        }
                    } catch (Throwable th) {
                    }
                }
                if (w <= 0 || h <= 0) {
                    if (Build.VERSION.SDK_INT >= 17) {
                        Point p = new Point();
                        d.getRealSize(p);
                        w = p.x;
                        h = p.y;
                    } else {
                        DisplayMetrics dm = new DisplayMetrics();
                        d.getMetrics(dm);
                        w = dm.widthPixels;
                        h = dm.heightPixels;
                    }
                }
                if (rr <= 0.0f) {
                    rr = d.getRefreshRate();
                }
                types = hdrTypes(d);
            }
        } catch (Throwable th2) {
        }
        return new Result(w, h, rr, labelFor(types));
    }

    private static int[] hdrTypes(Display d) {
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                return DisplayProbe24.hdrTypes(d);
            } catch (Throwable th) {
                return null;
            }
        }
        return null;
    }

    static String labelFor(int[] types) {
        if (types == null || types.length == 0) {
            return "SDR";
        }
        if (types.length > 1) {
            return "";
        }
        boolean dv = false;
        boolean hdr10 = false;
        boolean hdr10Plus = false;
        boolean hlg = false;
        boolean other = false;
        for (int t : types) {
            switch (t) {
                case 1:
                    dv = true;
                    break;
                case 2:
                    hdr10 = true;
                    break;
                case 3:
                    hlg = true;
                    break;
                case 4:
                    hdr10Plus = true;
                    break;
                default:
                    other = true;
                    break;
            }
        }
        StringBuilder sb = new StringBuilder();
        append(sb, dv, "DV");
        append(sb, hdr10Plus, "HDR10+");
        append(sb, hdr10, "HDR10");
        append(sb, hlg, "HLG");
        if (sb.length() == 0) {
            return other ? "HDR" : "SDR";
        }
        return sb.toString();
    }

    private static void append(StringBuilder sb, boolean on, String name) {
        if (on) {
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(name);
        }
    }

    static String refreshLabel(float rr) {
        if (rr <= 0.0f || Float.isNaN(rr) || Float.isInfinite(rr)) {
            return "";
        }
        double d = rr;
        Double.isNaN(d);
        double dRound = Math.round(d * 1000.0d);
        Double.isNaN(dRound);
        double v = dRound / 1000.0d;
        int nearest = (int) Math.round(v);
        double d2 = nearest;
        Double.isNaN(d2);
        if (Math.abs(v - d2) < 5.0E-4d) {
            return nearest + " Hz";
        }
        String s = String.format(Locale.US, "%.3f", Double.valueOf(v));
        while (s.endsWith("0")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1);
        }
        return s + " Hz";
    }
}
