package com.tv.overlay;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

/* JADX INFO: loaded from: classes.dex */
final class UiScale {
    private static final float DESIGN_HEIGHT_DP = 540.0f;
    private static final float DESIGN_WIDTH_DP = 960.0f;

    private UiScale() {
    }

    static Context wrapBaseContext(Context base) {
        if (base != null) {
            try {
                if (Build.VERSION.SDK_INT >= 17) {
                    return Api17.wrap(base);
                }
            } catch (Throwable th) {
                return base;
            }
        }
        return base;
    }

    static void applyImmersive(Activity activity) {
        if (activity == null) {
            return;
        }
        try {
            applyImmersive(activity.getWindow());
        } catch (Throwable th) {
        }
    }

    static void applyImmersive(Window window) {
        if (window == null) {
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                Api28.applyCutout(window);
            }
            if (Build.VERSION.SDK_INT >= 30) {
                Api30.apply(window);
            } else {
                Legacy.hideSystemBars(window);
            }
            if (Build.VERSION.SDK_INT >= 21) {
                Api21.transparentBars(window);
            }
        } catch (Throwable th) {
        }
    }

    private static final class Api17 {
        private Api17() {
        }

        static Context wrap(Context base) {
            Resources baseRes = base.getResources();
            DisplayMetrics baseDm = baseRes.getDisplayMetrics();
            DisplayMetrics real = new DisplayMetrics();
            WindowManager wm = (WindowManager) base.getSystemService("window");
            Display display = wm == null ? null : wm.getDefaultDisplay();
            if (display != null) {
                display.getRealMetrics(real);
            } else {
                real.setTo(baseDm);
            }
            int longSide = Math.max(real.widthPixels, real.heightPixels);
            int shortSide = Math.min(real.widthPixels, real.heightPixels);
            if (longSide <= 0 || shortSide <= 0) {
                return base;
            }
            float scale = Math.min(longSide / UiScale.DESIGN_WIDTH_DP, shortSide / UiScale.DESIGN_HEIGHT_DP);
            if (scale < 0.1f || scale > 8.0f) {
                return base;
            }
            float fontScale = baseDm.density > 0.0f ? baseDm.scaledDensity / baseDm.density : 1.0f;
            int targetDpi = Math.max(1, (int) Math.floor(scale * 160.0f));
            float targetDensity = targetDpi / 160.0f;
            Configuration override = new Configuration(baseRes.getConfiguration());
            override.densityDpi = targetDpi;
            override.screenWidthDp = Math.round(longSide / targetDensity);
            override.screenHeightDp = Math.round(shortSide / targetDensity);
            override.smallestScreenWidthDp = Math.min(override.screenWidthDp, override.screenHeightDp);
            Context scaled = base.createConfigurationContext(override);
            if (scaled == null) {
                return base;
            }
            Resources res = scaled.getResources();
            DisplayMetrics dm = res.getDisplayMetrics();
            dm.widthPixels = longSide;
            dm.heightPixels = shortSide;
            dm.densityDpi = targetDpi;
            dm.density = targetDensity;
            dm.scaledDensity = targetDensity * fontScale;
            return scaled;
        }
    }

    private static final class Api21 {
        private Api21() {
        }

        static void transparentBars(Window window) {
            window.setStatusBarColor(0);
            window.setNavigationBarColor(0);
        }
    }

    private static final class Api28 {
        private Api28() {
        }

        static void applyCutout(Window window) {
            WindowManager.LayoutParams lp = window.getAttributes();
            if (Build.VERSION.SDK_INT >= 30) {
                lp.layoutInDisplayCutoutMode = 3;
            } else {
                lp.layoutInDisplayCutoutMode = 1;
            }
            window.setAttributes(lp);
        }
    }

    private static final class Api30 {
        private Api30() {
        }

        static void apply(Window window) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.setSystemBarsBehavior(2);
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
            }
        }
    }

    private static final class Legacy {
        private Legacy() {
        }

        static void hideSystemBars(Window window) {
            window.setFlags(1024, 1024);
            View decor = window.getDecorView();
            int flags = 256;
            if (Build.VERSION.SDK_INT >= 16) {
                flags = 256 | 1542;
            }
            if (Build.VERSION.SDK_INT >= 19) {
                flags |= 4096;
            }
            decor.setSystemUiVisibility(flags);
        }
    }
}
