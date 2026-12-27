package com.tv.overlay;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/* JADX INFO: loaded from: classes.dex */
public final class Fonts {
    private static final String ASSET_BOLD = "fonts/MiSans-DemiBold.ttf";
    private static final String ASSET_REGULAR = "fonts/MiSans-Regular.ttf";
    private static Typeface sBold;
    private static Typeface sRegular;

    private Fonts() {
    }

    public static Typeface regular(Context ctx) {
        if (sRegular == null) {
            try {
                sRegular = Typeface.createFromAsset(ctx.getAssets(), ASSET_REGULAR);
            } catch (Throwable th) {
                sRegular = Typeface.SANS_SERIF;
            }
        }
        return sRegular;
    }

    public static Typeface bold(Context ctx) {
        if (sBold == null) {
            try {
                sBold = Typeface.createFromAsset(ctx.getAssets(), ASSET_BOLD);
            } catch (Throwable th) {
                sBold = Typeface.create(regular(ctx), 1);
            }
        }
        return sBold;
    }

    public static void apply(Context ctx, View root) {
        if (root == null) {
            return;
        }
        if (root instanceof TextView) {
            TextView tv = (TextView) root;
            Typeface tf = tv.getTypeface();
            boolean isBold = tf != null && tf.isBold();
            if ("mono".equals(tv.getTag())) {
                tv.setTypeface(Typeface.create(Typeface.MONOSPACE, isBold ? 1 : 0));
            } else {
                tv.setTypeface(isBold ? bold(ctx) : regular(ctx));
            }
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                apply(ctx, group.getChildAt(i));
            }
        }
    }
}
