package com.tv.overlay;

import android.view.Display;

/* JADX INFO: loaded from: classes.dex */
final class DisplayProbe24 {
    private DisplayProbe24() {
    }

    static int[] hdrTypes(Display d) {
        try {
            Display.HdrCapabilities caps = d.getHdrCapabilities();
            if (caps == null) {
                return null;
            }
            return caps.getSupportedHdrTypes();
        } catch (Throwable th) {
            return null;
        }
    }
}
