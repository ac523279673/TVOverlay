package com.tv.overlay;

import android.view.Display;

/* JADX INFO: loaded from: classes.dex */
final class DisplayProbe23 {
    private DisplayProbe23() {
    }

    static int[] mode(Display d) {
        try {
            Display.Mode m = d.getMode();
            if (m == null) {
                return null;
            }
            int w = m.getPhysicalWidth();
            int h = m.getPhysicalHeight();
            float rr = m.getRefreshRate();
            if (w > 0 && h > 0) {
                int milli = rr > 0.0f ? Math.round(1000.0f * rr) : 0;
                return new int[]{w, h, milli};
            }
            return null;
        } catch (Throwable th) {
            return null;
        }
    }
}
