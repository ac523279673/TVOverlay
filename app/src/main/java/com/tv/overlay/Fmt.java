package com.tv.overlay;

import java.util.Locale;

/* JADX INFO: loaded from: classes.dex */
public final class Fmt {
    private Fmt() {
    }

    public static String speed(long bytesPerSec) {
        if (bytesPerSec < 0) {
            return "--";
        }
        double v = bytesPerSec;
        if (v < 1024.0d) {
            return String.format(Locale.US, "%d B/s", Long.valueOf((long) v));
        }
        if (v < 1048576.0d) {
            Double.isNaN(v);
            double k = v / 1024.0d;
            return k < 10.0d ? String.format(Locale.US, "%.2f KB/s", Double.valueOf(k)) : String.format(Locale.US, "%.1f KB/s", Double.valueOf(k));
        }
        if (v < 1.073741824E9d) {
            Double.isNaN(v);
            double m = v / 1048576.0d;
            return m < 10.0d ? String.format(Locale.US, "%.2f MB/s", Double.valueOf(m)) : String.format(Locale.US, "%.1f MB/s", Double.valueOf(m));
        }
        Locale locale = Locale.US;
        Double.isNaN(v);
        return String.format(locale, "%.2f GB/s", Double.valueOf(v / 1.073741824E9d));
    }

    public static String volume(long bytes) {
        if (bytes < 0) {
            return "--";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double d = bytes;
        Double.isNaN(d);
        double k = d / 1024.0d;
        if (k < 1024.0d) {
            return String.format(Locale.US, "%.1f KB", Double.valueOf(k));
        }
        double m = k / 1024.0d;
        if (m < 1024.0d) {
            return String.format(Locale.US, "%.1f MB", Double.valueOf(m));
        }
        double g = m / 1024.0d;
        return String.format(Locale.US, "%.2f GB", Double.valueOf(g));
    }

    public static String speedForOverlay(long bytesPerSec) {
        if (bytesPerSec < 0) {
            return "--";
        }
        double v = bytesPerSec;
        if (v < 1024.0d) {
            return Math.round(v) + " B/s";
        }
        if (v < 1048576.0d) {
            Locale locale = Locale.US;
            Double.isNaN(v);
            return String.format(locale, "%.1f KB/s", Double.valueOf(v / 1024.0d));
        }
        if (v < 1.073741824E9d) {
            Locale locale2 = Locale.US;
            Double.isNaN(v);
            return String.format(locale2, "%.1f MB/s", Double.valueOf(v / 1048576.0d));
        }
        Locale locale3 = Locale.US;
        Double.isNaN(v);
        return String.format(locale3, "%.1f GB/s", Double.valueOf(v / 1.073741824E9d));
    }

    public static String bitrateForOverlay(long bitsPerSec) {
        if (bitsPerSec <= 0) {
            return "--";
        }
        if (bitsPerSec < 1000) {
            return bitsPerSec + " bps";
        }
        if (bitsPerSec < 1000000) {
            StringBuilder sb = new StringBuilder();
            double d = bitsPerSec;
            Double.isNaN(d);
            return sb.append(trimNumber(d / 1000.0d, 1)).append(" Kbps").toString();
        }
        double d2 = bitsPerSec;
        Double.isNaN(d2);
        double mbps = d2 / 1000000.0d;
        return trimNumber(mbps, 1) + " Mbps";
    }

    public static String bitrate(long bytesPerSec) {
        if (bytesPerSec < 0) {
            return "--";
        }
        double d = bytesPerSec;
        Double.isNaN(d);
        double mbps = (d * 8.0d) / 1000000.0d;
        return mbps < 100.0d ? String.format(Locale.US, "%.1fMbps", Double.valueOf(mbps)) : String.format(Locale.US, "%.0fMbps", Double.valueOf(mbps));
    }

    public static String bitrateBps(long bitsPerSec) {
        if (bitsPerSec <= 0) {
            return "--";
        }
        if (bitsPerSec < 1000) {
            return bitsPerSec + "bps";
        }
        if (bitsPerSec < 1000000) {
            StringBuilder sb = new StringBuilder();
            double d = bitsPerSec;
            Double.isNaN(d);
            return sb.append(trimNumber(d / 1000.0d, 2)).append("Kbps").toString();
        }
        double d2 = bitsPerSec;
        Double.isNaN(d2);
        double mbps = d2 / 1000000.0d;
        if (mbps < 10.0d) {
            return trimNumber(mbps, 2) + "Mbps";
        }
        return mbps < 100.0d ? trimNumber(mbps, 1) + "Mbps" : String.format(Locale.US, "%.0fMbps", Double.valueOf(mbps));
    }

    public static String durationMs(long ms) {
        if (ms < 0) {
            return "--";
        }
        double d = ms;
        Double.isNaN(d);
        long totalSec = Math.round(d / 1000.0d);
        long h = totalSec / 3600;
        long m = (totalSec % 3600) / 60;
        long s = totalSec % 60;
        if (h > 0) {
            return String.format(Locale.US, "%dh%02dm%02ds", Long.valueOf(h), Long.valueOf(m), Long.valueOf(s));
        }
        return m > 0 ? String.format(Locale.US, "%dm%02ds", Long.valueOf(m), Long.valueOf(s)) : s + "s";
    }

    private static String trimNumber(double v, int maxDecimals) {
        String s = String.format(Locale.US, "%." + maxDecimals + "f", Double.valueOf(v));
        if (s.indexOf(46) >= 0) {
            while (s.endsWith("0")) {
                s = s.substring(0, s.length() - 1);
            }
            return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
        }
        return s;
    }
}
