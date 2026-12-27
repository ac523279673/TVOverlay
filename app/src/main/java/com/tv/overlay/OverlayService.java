package com.tv.overlay;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/* JADX INFO: loaded from: classes.dex */
public class OverlayService extends Service {
    public static final String ACTION_START = "com.tv.overlay.START";
    public static final String ACTION_STOP = "com.tv.overlay.STOP";
    private static final long BOOT_FIRST_DELAY_MS = 8000;
    private static final long BOOT_WINDOW_MS = 180000;
    private static final int CARD_FILL = -871689958;
    private static final int CARD_PAD_H_DP = 12;
    private static final int CARD_PAD_V_DP = 6;
    private static final int CARD_RADIUS_DP = 12;
    private static final int CARD_STROKE = 654311423;
    private static final String CHANNEL_ID = "overlay_channel";
    private static final String EXTRA_DELAY = "delay_start";
    private static final String EXTRA_FROM_USER = "from_user";
    private static final int MAX_RETRY = 40;
    private static final int NOTI_ID = 1001;
    private static final long PERMISSION_GRACE_DELAY_MS = 2000;
    private static final int PERMISSION_GRACE_MAX = 6;
    private static final long RETRY_MAX_DELAY_MS = 15000;
    private static final long RETRY_MIN_DELAY_MS = 4000;
    private static final long REVIVE_INTERVAL_MS = 8000;
    private static final long SCREEN_ON_GRACE_MS = 450;
    private static final long UI_LEAVE_GRACE_MS = 700;
    private static OverlayService sInstance;
    private static volatile String sLiveDownRate;
    private static volatile Runnable sLivePreviewListener;
    private static volatile ScreenInfoSampler.Snapshot sLiveSnapshot;
    private static volatile ScreenInfoSampler.SpecsData sLiveSpecsData;
    private static volatile String sLiveUpRate;
    private static IBinder sUiHostToken;
    private static WindowManager sUiHostWm;
    private LinearLayout container;
    private View detachedView;
    private float downRawX;
    private float downRawY;
    private int downX;
    private int downY;
    private boolean dragging;
    private IBinder hostToken;
    private WindowManager hostWm;
    private ScreenInfoSampler.SpecsData lastSpecsData;
    private float lockedDownRawX;
    private float lockedDownRawY;
    private boolean lockedTouchHintShown;
    private WindowManager.LayoutParams lp;
    private Prefs prefs;
    private LinearLayout row;
    private TextView[] specRows;
    private LinearLayout specsContainer;
    private float specsDownRawX;
    private float specsDownRawY;
    private int specsDownX;
    private int specsDownY;
    private boolean specsDragging;
    private WindowManager.LayoutParams specsLp;
    private ScreenInfoSampler specsSampler;
    private TextView tvDown;
    private TextView tvUp;
    private WindowManager wm;
    public static volatile boolean running = false;
    private static long sLastReviveAt = 0;
    private static final Handler sSuppressHandler = new Handler(Looper.getMainLooper());
    private static boolean sScreenOffHold = false;
    private static long sSuppressGraceUntil = 0;
    private static final Runnable sRestoreAfterSuppressTask = new Runnable() { // from class: com.tv.overlay.OverlayService.1
        @Override // java.lang.Runnable
        public void run() {
            if (OverlayService.isWindowSuppressed()) {
                return;
            }
            OverlayService.restoreAfterSuppressNow();
        }
    };
    private boolean usingAccessibility = false;
    private boolean usingUiHost = false;
    private String lastSpecsKey = "";
    private float specsFreeXR = -1.0f;
    private float specsFreeYR = -1.0f;
    private boolean freeStackLinked = false;
    private float freeStackBottomRatio = -1.0f;
    private float freeStackCenterXRatio = -1.0f;
    private float freeStackGapDp = 0.0f;
    private boolean applyingFreeAnchor = false;
    private boolean pendingForceAnchorCapture = false;
    private boolean specsLayoutValid = false;
    private int lastSpecsLayoutW = 0;
    private int lastSpecsLayoutH = 0;
    private int specsSampleFailures = 0;
    private volatile boolean specsRefreshQueued = false;
    private int trafficOriginX = 0;
    private int trafficOriginY = 0;
    private int specsOriginX = 0;
    private int specsOriginY = 0;
    private long lastRxRate = -1;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TrafficSampler sampler = new TrafficSampler();
    private final BroadcastReceiver screenStateReceiver = new BroadcastReceiver() { // from class: com.tv.overlay.OverlayService.3
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) {
                return;
            }
            String action = intent.getAction();
            if ("android.intent.action.SCREEN_OFF".equals(action)) {
                OverlayService.onScreenOffForSuppress();
            } else if ("android.intent.action.SCREEN_ON".equals(action) || "android.intent.action.USER_PRESENT".equals(action)) {
                OverlayService.onScreenOnForSuppress();
            }
        }
    };
    private int lastCorner = -999;
    private int lastTextSize = -1;
    private boolean lastShowBg = false;
    private int lastColorDown = 0;
    private int lastColorUp = 0;
    private int lastSpecsTextSize = -1;
    private int lastSpecsColor = 0;
    private boolean lastSpecsShowBg = false;
    private boolean stackReflowing = false;
    private int trafficColW = 0;
    private long lastLockToastAt = 0;
    private int screenW = 0;
    private int screenH = 0;
    private float freeXR = -1.0f;
    private float freeYR = -1.0f;
    private int touchSlop = 12;
    private boolean userStart = false;
    private boolean startPending = false;
    private int retryCount = 0;
    private int permissionGraceRetries = 0;
    private final Runnable startOverlayTask = new Runnable() { // from class: com.tv.overlay.OverlayService.4
        @Override // java.lang.Runnable
        public void run() {
            OverlayService.this.startPending = false;
            if (OverlayService.running) {
                return;
            }
            if (!OverlayService.this.prefs.anyOverlayEnabled()) {
                OverlayService.this.stopSelf();
                return;
            }
            if (!Compat.canShowOverlay(OverlayService.this) && !OverlayService.hasUiHost()) {
                if (!OverlayService.this.userStart && OverlayAccessibilityService.supportsAccessibilityOverlay() && OverlayService.this.prefs.accessibilityUsed() && OverlayService.this.permissionGraceRetries < 6) {
                    OverlayService.this.permissionGraceRetries++;
                    OverlayService.this.scheduleStart(OverlayService.PERMISSION_GRACE_DELAY_MS);
                    return;
                } else {
                    OverlayService.this.prefs.setEnabled(false);
                    OverlayService.this.prefs.setShowSpecs(false);
                    OverlayService.this.stopSelf();
                    return;
                }
            }
            OverlayService.this.permissionGraceRetries = 0;
            if (OverlayService.this.addOverlay()) {
                OverlayService.running = true;
                OverlayService.this.userStart = false;
                OverlayService.this.retryCount = 0;
                if (OverlayService.this.prefs.enabled()) {
                    OverlayService.this.sampler.reset();
                }
                OverlayService.this.handler.removeCallbacks(OverlayService.this.ticker);
                OverlayService.this.handler.postDelayed(OverlayService.this.ticker, 1000L);
                return;
            }
            if (!OverlayService.this.userStart) {
                OverlayService.this.handleStartFailure();
            } else if (!OverlayService.this.hasAccessibilityHost()) {
                OverlayService.this.prefs.setEnabled(false);
                OverlayService.this.prefs.setShowSpecs(false);
                OverlayService.this.stopSelf();
            }
        }
    };
    private final Runnable ticker = new Runnable() { // from class: com.tv.overlay.OverlayService.5
        @Override // java.lang.Runnable
        public void run() {
            if (OverlayService.running) {
                if (!OverlayService.this.prefs.anyOverlayEnabled()) {
                    OverlayService.this.stopSelf();
                    return;
                }
                if (OverlayService.isWindowSuppressed()) {
                    if (OverlayService.this.container != null || OverlayService.this.specsContainer != null || OverlayService.this.hostWm != null) {
                        OverlayService.this.detachAllOverlays();
                    }
                } else if (OverlayService.this.hostWm == null) {
                    OverlayService.this.rebuildOverlay();
                } else {
                    OverlayService.this.syncAllNow();
                }
                if (OverlayService.running) {
                    OverlayService.this.handler.removeCallbacks(this);
                    OverlayService.this.handler.postDelayed(this, 1000L);
                }
            }
        }
    };
    private final Runnable reattachTask = new Runnable() { // from class: com.tv.overlay.OverlayService.6
        @Override // java.lang.Runnable
        public void run() {
            if (!OverlayService.running || OverlayService.this.detachedView == null) {
                return;
            }
            if (OverlayService.this.detachedView.getWindowToken() != null) {
                OverlayService.this.detachedView = null;
            } else {
                OverlayService.this.detachedView = null;
                OverlayService.this.rebuildOverlay();
            }
        }
    };
    private final Runnable stackReflowTask = new Runnable() { // from class: com.tv.overlay.OverlayService.7
        @Override // java.lang.Runnable
        public void run() {
            int corner;
            if (OverlayService.this.prefs == null || !OverlayService.running || OverlayService.this.stackReflowing || (corner = OverlayService.this.prefs.stackCorner()) < 0 || OverlayService.this.container == null || OverlayService.this.lp == null || OverlayService.this.specsContainer == null || OverlayService.this.specsLp == null) {
                return;
            }
            OverlayService.this.layoutStackedBlock(corner, false);
        }
    };
    private final Runnable freeAnchorTask = new Runnable() { // from class: com.tv.overlay.OverlayService.8
        @Override // java.lang.Runnable
        public void run() {
            OverlayService.this.applyFreeStackAnchor();
        }
    };
    private final Runnable captureFreeAnchorTask = new Runnable() { // from class: com.tv.overlay.OverlayService.9
        @Override // java.lang.Runnable
        public void run() {
            boolean force = OverlayService.this.pendingForceAnchorCapture;
            OverlayService.this.pendingForceAnchorCapture = false;
            if (OverlayService.this.prefs == null || OverlayService.this.prefs.corner() != -1 || OverlayService.this.prefs.stackCorner() >= 0) {
                return;
            }
            if (force || !OverlayService.this.freeStackLinked) {
                OverlayService.this.maybeCaptureFreeStackAnchor(force);
            }
        }
    };

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean hasUiHost() {
        return (sUiHostWm == null || sUiHostToken == null || !sUiHostToken.isBinderAlive()) ? false : true;
    }

    static void attachUiHost(Context ctx, WindowManager hostWm, IBinder token) {
        if (hostWm == null || token == null) {
            return;
        }
        sUiHostWm = hostWm;
        sUiHostToken = token;
        sSuppressHandler.removeCallbacks(sRestoreAfterSuppressTask);
        sSuppressGraceUntil = 0L;
        OverlayService s = sInstance;
        if (s != null) {
            if (s.prefs == null || !s.prefs.anyOverlayEnabled()) {
                return;
            }
            if (running) {
                if (isWindowSuppressed()) {
                    return;
                }
                if (s.usingUiHost && s.hostWm == hostWm && s.hostToken == token) {
                    return;
                }
                s.rebuildOverlay();
                Log.d("TVOverlay", "attachUiHost rebuild as panel");
                return;
            }
            s.handler.removeCallbacks(s.startOverlayTask);
            s.startPending = false;
            s.retryCount = 0;
            s.permissionGraceRetries = 0;
        } else if (ctx == null || !new Prefs(ctx.getApplicationContext()).anyOverlayEnabled()) {
            return;
        }
        if (ctx != null) {
            start(ctx);
        }
    }

    static void detachUiHost() {
        sUiHostWm = null;
        sUiHostToken = null;
        OverlayService s = sInstance;
        if (s == null || !running) {
            return;
        }
        sSuppressHandler.removeCallbacks(sRestoreAfterSuppressTask);
        detachForSuppressionNow();
        scheduleSuppressRestore(UI_LEAVE_GRACE_MS);
        Log.d("TVOverlay", "detachUiHost restore after grace");
    }

    static boolean isWindowSuppressed() {
        return sScreenOffHold || SystemClock.uptimeMillis() < sSuppressGraceUntil;
    }

    private static void scheduleSuppressRestore(long delayMs) {
        sSuppressGraceUntil = SystemClock.uptimeMillis() + Math.max(0L, delayMs);
        sSuppressHandler.removeCallbacks(sRestoreAfterSuppressTask);
        sSuppressHandler.postDelayed(sRestoreAfterSuppressTask, Math.max(0L, delayMs));
    }

    static void onScreenOffForSuppress() {
        sScreenOffHold = true;
        sSuppressHandler.removeCallbacks(sRestoreAfterSuppressTask);
        detachForSuppressionNow();
    }

    static void onScreenOnForSuppress() {
        if (sScreenOffHold) {
            sScreenOffHold = false;
            scheduleSuppressRestore(SCREEN_ON_GRACE_MS);
        }
    }

    private static void detachForSuppressionNow() {
        OverlayService s = sInstance;
        if (s == null) {
            return;
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            s.detachAllOverlays();
        } else {
            s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.2
                @Override // java.lang.Runnable
                public void run() {
                    if (OverlayService.sInstance == s) {
                        s.detachAllOverlays();
                    }
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void restoreAfterSuppressNow() {
        OverlayService s = sInstance;
        if (s == null || s.prefs == null) {
            return;
        }
        if (!s.prefs.anyOverlayEnabled()) {
            if (running) {
                s.stopSelf();
            }
        } else if (!running) {
            s.retryCount = 0;
            s.startOverlayTask.run();
        } else if (s.hostWm == null || ((s.prefs.enabled() && s.container == null) || (s.prefs.showSpecs() && s.specsContainer == null))) {
            s.rebuildOverlay();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void scheduleStackReflow() {
        if (this.prefs == null || this.prefs.stackCorner() < 0 || this.container == null || this.lp == null || this.specsContainer == null || this.specsLp == null) {
            return;
        }
        this.handler.removeCallbacks(this.stackReflowTask);
        this.handler.postDelayed(this.stackReflowTask, 40L);
    }

    private void scheduleFreeStackAnchor(long delayMs) {
        if (this.handler == null || this.prefs == null || !this.freeStackLinked || this.prefs.corner() != -1 || this.prefs.stackCorner() >= 0) {
            return;
        }
        this.handler.removeCallbacks(this.freeAnchorTask);
        this.handler.postDelayed(this.freeAnchorTask, delayMs);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void scheduleCaptureFreeStackAnchor(boolean force) {
        if (this.handler == null || this.prefs == null || this.prefs.corner() != -1 || this.prefs.stackCorner() >= 0) {
            return;
        }
        if (force) {
            this.pendingForceAnchorCapture = true;
        }
        this.handler.removeCallbacks(this.captureFreeAnchorTask);
        this.handler.postDelayed(this.captureFreeAnchorTask, 60L);
    }

    private void loadFreeStackAnchor() {
        this.freeStackLinked = this.prefs != null && this.prefs.corner() == -1 && this.prefs.stackCorner() < 0 && this.prefs.hasFreeStackAnchor();
        if (this.freeStackLinked) {
            this.freeStackBottomRatio = this.prefs.freeStackBottomRatio();
            this.freeStackCenterXRatio = this.prefs.freeStackCenterXRatio();
            this.freeStackGapDp = this.prefs.freeStackGapDp();
            if (this.freeStackBottomRatio < 0.0f || this.freeStackCenterXRatio < 0.0f) {
                this.freeStackLinked = false;
            }
        }
        this.pendingForceAnchorCapture = false;
    }

    private void clearFreeStackAnchor(boolean persist) {
        this.freeStackLinked = false;
        this.freeStackBottomRatio = -1.0f;
        this.freeStackCenterXRatio = -1.0f;
        this.freeStackGapDp = 0.0f;
        this.pendingForceAnchorCapture = false;
        if (this.handler != null) {
            this.handler.removeCallbacks(this.freeAnchorTask);
            this.handler.removeCallbacks(this.captureFreeAnchorTask);
        }
        if (!persist || this.prefs == null) {
            return;
        }
        this.prefs.clearFreeStackAnchor();
    }

    private static int viewWidth(View v) {
        if (v == null) {
            return 0;
        }
        int w = v.getWidth();
        return w <= 0 ? v.getMeasuredWidth() : w;
    }

    private static int viewHeight(View v) {
        if (v == null) {
            return 0;
        }
        int h = v.getHeight();
        return h <= 0 ? v.getMeasuredHeight() : h;
    }

    private static int clampScreenPos(int v, int size, int screen) {
        return Math.max(0, Math.min(v, Math.max(0, screen - size)));
    }

    private boolean isSpecsContentComplete() {
        if (this.lastSpecsData == null || this.specRows == null || this.specRows.length < 3 || this.specRows[1] == null || this.specRows[2] == null || this.specRows[1].getVisibility() != 0 || this.specRows[2].getVisibility() != 0) {
            return false;
        }
        boolean hasBitrate = (this.lastSpecsData.line2 == null || this.lastSpecsData.line2.isEmpty()) ? false : true;
        boolean hasCodec = (this.lastSpecsData.line3 == null || this.lastSpecsData.line3.isEmpty()) ? false : true;
        return hasBitrate && hasCodec;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void maybeCaptureFreeStackAnchor(boolean force) {
        if (this.prefs == null || this.prefs.corner() != -1 || this.prefs.stackCorner() >= 0 || this.container == null || this.lp == null || this.specsContainer == null || this.specsLp == null || this.container.getVisibility() != 0 || this.specsContainer.getVisibility() != 0) {
            return;
        }
        if (force || isSpecsContentComplete()) {
            int mainW = viewWidth(this.container);
            int mainH = viewHeight(this.container);
            int specW = viewWidth(this.specsContainer);
            int specH = viewHeight(this.specsContainer);
            int sw = screenWidth();
            int ush = usableHeight();
            if (mainW <= 0 || mainH <= 0 || specW <= 0 || specH <= 0 || sw <= 0 || ush <= 0) {
                return;
            }
            int mainSx = this.lp.x + this.trafficOriginX;
            int mainSy = this.lp.y + this.trafficOriginY;
            int specSx = this.specsLp.x + this.specsOriginX;
            int specSy = this.specsLp.y + this.specsOriginY;
            int gap = specSy - (mainSy + mainH);
            if (gap < (-dp(8.0f)) || gap > dp(36.0f)) {
                return;
            }
            float mainCx = mainSx + (mainW / 2.0f);
            float specCx = specSx + (specW / 2.0f);
            float tol = Math.max(dp(16.0f), sw * 0.04f);
            if (Math.abs(mainCx - specCx) > tol) {
                return;
            }
            float density = getResources().getDisplayMetrics().density;
            if (density <= 0.0f) {
                density = 1.0f;
            }
            this.freeStackLinked = true;
            this.freeStackBottomRatio = clamp01((specSy + specH) / (float) ush);
            this.freeStackCenterXRatio = clamp01(((mainCx + specCx) / 2.0f) / sw);
            this.freeStackGapDp = gap / density;
            this.prefs.setFreeStackAnchor(this.freeStackBottomRatio, this.freeStackCenterXRatio, this.freeStackGapDp);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyFreeStackAnchor() {
        if (!this.freeStackLinked || this.applyingFreeAnchor || this.prefs == null || this.prefs.corner() != -1 || this.prefs.stackCorner() >= 0 || this.container == null || this.lp == null) {
            return;
        }
        int sw = screenWidth();
        int sh = screenHeight();
        int ush = usableHeight();
        int mainW = viewWidth(this.container);
        int mainH = viewHeight(this.container);
        if (sw <= 0 || sh <= 0 || ush <= 0 || mainW <= 0 || mainH <= 0) {
            return;
        }
        boolean specVisible = (this.specsContainer == null || this.specsLp == null || this.specsContainer.getVisibility() != 0) ? false : true;
        int specW = 0;
        int specH = 0;
        if (specVisible) {
            specW = viewWidth(this.specsContainer);
            specH = viewHeight(this.specsContainer);
            if (specW <= 0 || specH <= 0) {
                return;
            }
        }
        int bottom = Math.round(this.freeStackBottomRatio * ush);
        bottom = Math.max(0, Math.min(bottom, ush));
        int cx = Math.round(this.freeStackCenterXRatio * sw);
        float density = getResources().getDisplayMetrics().density;
        if (density <= 0.0f) {
            density = 1.0f;
        }
        int gap = Math.round(this.freeStackGapDp * density);
        int trafficY = bottom - mainH;
        int specX = 0;
        int specY = 0;
        if (specVisible) {
            int specY2 = bottom - specH;
            trafficY = (specY2 - gap) - mainH;
            specY = specY2;
        }
        int trafficX = clampScreenX(Math.round(cx - (mainW / 2.0f)), mainW);
        int trafficY2 = clampScreenY(trafficY, mainH);
        if (specVisible) {
            specX = clampScreenX(Math.round(cx - (specW / 2.0f)), specW);
            specY = clampScreenY(specY, specH);
        }
        int newMainLpX = trafficX - this.trafficOriginX;
        int newMainLpY = trafficY2 - this.trafficOriginY;
        int newSpecLpX = specX - this.specsOriginX;
        int newSpecLpY = specY - this.specsOriginY;
        boolean mainChanged = (this.lp.x == newMainLpX && this.lp.y == newMainLpY) ? false : true;
        boolean specChanged = specVisible && !(this.specsLp.x == newSpecLpX && this.specsLp.y == newSpecLpY);
        this.applyingFreeAnchor = true;
        try {
            if (mainChanged) {
                this.lp.gravity = 8388659;
                this.lp.x = newMainLpX;
                this.lp.y = newMainLpY;
                pushLayout();
            }
            if (specChanged) {
                this.specsLp.gravity = 8388659;
                this.specsLp.x = newSpecLpX;
                this.specsLp.y = newSpecLpY;
                pushSpecsLayout();
            }
        } catch (Throwable th) {
            this.applyingFreeAnchor = false;
            throw th;
        }
        this.applyingFreeAnchor = false;
        if (sw > 0 && ush > 0) {
            this.freeXR = clamp01(trafficX / (float) sw);
            this.freeYR = clamp01(trafficY2 / (float) ush);
            if (specVisible) {
                this.specsFreeXR = clamp01(specX / (float) sw);
                this.specsFreeYR = clamp01(specY / (float) ush);
            }
        }
        if (mainChanged || specChanged) {
            updateTrafficAlignment();
            updateSpecsAlignment();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void clearStackMode() {
        if (this.prefs != null) {
            if (this.prefs.stackCorner() >= 0) {
                this.prefs.setStackCorner(-1);
                this.handler.removeCallbacks(this.stackReflowTask);
            }
            clearFreeStackAnchor(true);
        }
    }

    public static void start(Context ctx) {
        startInternal(ctx, false, true);
    }

    public static void start(Context ctx, boolean delayAfterBoot) {
        startInternal(ctx, delayAfterBoot, false);
    }

    private static void startInternal(Context ctx, boolean delayAfterBoot, boolean fromUser) {
        Intent i = new Intent(ctx, (Class<?>) OverlayService.class);
        i.setAction(ACTION_START);
        i.putExtra(EXTRA_DELAY, delayAfterBoot);
        i.putExtra(EXTRA_FROM_USER, fromUser);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                ctx.startForegroundService(i);
                return;
            } catch (Throwable th) {
            }
        }
        try {
            ctx.startService(i);
        } catch (Throwable th2) {
        }
    }

    public static void stop(Context ctx) {
        if (running || sInstance != null) {
            Intent i = new Intent(ctx, (Class<?>) OverlayService.class);
            i.setAction(ACTION_STOP);
            ctx.startService(i);
        }
    }

    static boolean hasInstance() {
        return sInstance != null;
    }

    static String liveUpRate() {
        return sLiveUpRate;
    }

    static String liveDownRate() {
        return sLiveDownRate;
    }

    static ScreenInfoSampler.SpecsData liveSpecsData() {
        return sLiveSpecsData;
    }

    static ScreenInfoSampler.Snapshot liveSpecsSnapshot() {
        return sLiveSnapshot;
    }

    static void setLivePreviewListener(Runnable listener) {
        sLivePreviewListener = listener;
    }

    private static void notifyLivePreview() {
        Runnable listener = sLivePreviewListener;
        if (listener != null) {
            listener.run();
        }
    }

    static void reviveIfNeeded(Context ctx) {
        if (ctx == null || !RevivalSetup.supportsKeepAlive() || running || sInstance != null) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (now - sLastReviveAt < 8000) {
            return;
        }
        Prefs p = new Prefs(ctx);
        if (!p.anyOverlayEnabled() || !Compat.canShowOverlay(ctx)) {
            return;
        }
        if (p.autoStart() || now >= BOOT_WINDOW_MS) {
            sLastReviveAt = now;
            try {
                start(ctx, true);
            } catch (Throwable th) {
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean hasAccessibilityHost() {
        return OverlayAccessibilityService.isEnabled(this) && OverlayAccessibilityService.supportsAccessibilityOverlay();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleStartFailure() {
        if (!this.prefs.anyOverlayEnabled()) {
            stopSelf();
            return;
        }
        if (this.retryCount < MAX_RETRY) {
            this.retryCount++;
            scheduleStart(Math.min(RETRY_MAX_DELAY_MS, (((long) (this.retryCount - 1)) * 1000) + RETRY_MIN_DELAY_MS));
        } else {
            if (!hasAccessibilityHost()) {
                this.prefs.setEnabled(false);
                this.prefs.setShowSpecs(false);
            }
            stopSelf();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void scheduleStart(long delayMs) {
        this.handler.removeCallbacks(this.startOverlayTask);
        this.startPending = true;
        this.handler.postDelayed(this.startOverlayTask, delayMs);
    }

    public static boolean nudgeByDp(final int dxDp, final int dyDp) {
        OverlayService s = sInstance;
        if (s == null || s.container == null) {
            return false;
        }
        s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.10
            @Override // java.lang.Runnable
            public void run() {
                if (s.prefs == null || s.prefs.locked()) {
                    return;
                }
                s.moveBy(s.dp(dxDp), s.dp(dyDp));
            }
        });
        return true;
    }

    static void applyCornerNow(final int corner) {
        OverlayService s = sInstance;
        if (s == null || s.container == null) {
            return;
        }
        s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.11
            @Override // java.lang.Runnable
            public void run() {
                if (s.container == null || s.prefs == null || s.prefs.locked()) {
                    return;
                }
                s.clearStackMode();
                s.lastCorner = corner;
                s.applyPositionParams();
                s.pushLayout();
            }
        });
    }

    public static boolean moveToCenter() {
        OverlayService s = sInstance;
        if (s == null || s.container == null) {
            return false;
        }
        s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.12
            @Override // java.lang.Runnable
            public void run() {
                if (s.prefs == null || s.prefs.locked()) {
                    return;
                }
                s.centerOnScreen();
            }
        });
        return true;
    }

    public static boolean nudgeSpecsByDp(final int dxDp, final int dyDp) {
        OverlayService s = sInstance;
        if (s == null || s.specsContainer == null || s.specsLp == null) {
            return false;
        }
        s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.13
            @Override // java.lang.Runnable
            public void run() {
                if (s.specsContainer == null || s.specsLp == null || s.prefs == null || s.prefs.locked()) {
                    return;
                }
                s.moveSpecsBy(s.dp(dxDp), s.dp(dyDp));
            }
        });
        return true;
    }

    public static boolean moveSpecsToCorner(final int corner) {
        OverlayService s = sInstance;
        if (s == null || s.specsContainer == null || s.specsLp == null) {
            return false;
        }
        s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.14
            @Override // java.lang.Runnable
            public void run() {
                if (s.specsContainer == null || s.specsLp == null || s.prefs == null || s.prefs.locked()) {
                    return;
                }
                s.snapSpecsToCorner(corner);
            }
        });
        return true;
    }

    public static boolean moveSpecsToCenter() {
        OverlayService s = sInstance;
        if (s == null || s.specsContainer == null || s.specsLp == null) {
            return false;
        }
        s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.15
            @Override // java.lang.Runnable
            public void run() {
                if (s.specsContainer == null || s.specsLp == null || s.prefs == null || s.prefs.locked()) {
                    return;
                }
                s.centerSpecsOnScreen();
            }
        });
        return true;
    }

    public static boolean smartArrangeSpecs() {
        OverlayService s = sInstance;
        if (s == null || s.container == null || s.specsContainer == null) {
            return false;
        }
        s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.16
            @Override // java.lang.Runnable
            public void run() {
                if (s.container == null || s.specsContainer == null || s.specsLp == null || s.prefs == null || s.prefs.locked()) {
                    return;
                }
                s.arrangeSpecsSmart();
            }
        });
        return true;
    }

    static void requestSpecsRefresh() {
        OverlayService s = sInstance;
        if (s == null) {
            return;
        }
        if (s.specsRefreshQueued) {
            return;
        }
        s.specsRefreshQueued = true;
        s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.17
            @Override // java.lang.Runnable
            public void run() {
                s.specsRefreshQueued = false;
                if (OverlayService.sInstance != s || s.prefs == null || !running) {
                    return;
                }
                s.syncAllNow();
            }
        });
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        this.prefs = new Prefs(this);
        loadFreeStackAnchor();
        ShizukuController.init(this);
        TrafficSplitTracker.ensureStarted(this);
        this.specsSampler = new ScreenInfoSampler(this);
        this.specsSampler.start(this.handler, new Runnable() { // from class: com.tv.overlay.OverlayService.18
            @Override // java.lang.Runnable
            public void run() {
                OverlayService.requestSpecsRefresh();
            }
        });
        this.wm = (WindowManager) getSystemService("window");
        this.touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        refreshScreenSize();
        startAsForeground();
        RevivalSetup.ensureSync(this);
        OverlayAccessibilityService.watchEnabledList(this);
        try {
            IntentFilter sf = new IntentFilter();
            sf.addAction("android.intent.action.SCREEN_OFF");
            sf.addAction("android.intent.action.SCREEN_ON");
            sf.addAction("android.intent.action.USER_PRESENT");
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(this.screenStateReceiver, sf, 4);
            } else {
                registerReceiver(this.screenStateReceiver, sf);
            }
        } catch (Throwable th) {
        }
    }

    @Override // android.app.Service
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            this.startPending = false;
            this.handler.removeCallbacks(this.startOverlayTask);
            stopSelf();
            return 2;
        }
        if (!this.prefs.anyOverlayEnabled()) {
            stopSelf();
            return 2;
        }
        boolean delayed = intent != null && intent.getBooleanExtra(EXTRA_DELAY, false);
        this.userStart = intent != null && intent.getBooleanExtra(EXTRA_FROM_USER, false);
        if (!running) {
            if (this.userStart) {
                this.handler.removeCallbacks(this.startOverlayTask);
                this.startPending = false;
                this.retryCount = 0;
                this.startOverlayTask.run();
                if (!running && !this.startPending) {
                    return 2;
                }
            } else if (delayed) {
                if (!this.startPending) {
                    this.retryCount = 0;
                    scheduleStart(8000L);
                }
            } else if (!this.startPending) {
                this.startOverlayTask.run();
                if (!running && !this.startPending) {
                    return 2;
                }
            }
        } else {
            syncAllNow();
        }
        return 1;
    }

    @Override // android.app.Service
    public void onDestroy() {
        running = false;
        this.startPending = false;
        this.detachedView = null;
        if (this.specsSampler != null) {
            this.specsSampler.stop();
        }
        if (!AppUsageActivity.isActive) {
            TrafficSplitTracker.stop();
        }
        try {
            unregisterReceiver(this.screenStateReceiver);
        } catch (Throwable th) {
        }
        this.handler.removeCallbacksAndMessages(null);
        if (sInstance == this) {
            sInstance = null;
        }
        WindowManager w = this.hostWm != null ? this.hostWm : this.wm;
        if (this.container != null && w != null) {
            try {
                w.removeView(this.container);
            } catch (Throwable th2) {
            }
            this.container = null;
        }
        if (this.specsContainer != null && w != null) {
            try {
                w.removeView(this.specsContainer);
            } catch (Throwable th3) {
            }
        }
        this.specsContainer = null;
        this.specsLp = null;
        this.specRows = null;
        this.lastSpecsData = null;
        this.lastSpecsKey = "";
        sLiveUpRate = null;
        sLiveDownRate = null;
        sLiveSpecsData = null;
        sLiveSnapshot = null;
        this.hostWm = null;
        this.usingAccessibility = false;
        super.onDestroy();
    }

    static void onAccessibilityConnected() {
        OverlayService s = sInstance;
        if (s == null) {
            return;
        }
        s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.19
            @Override // java.lang.Runnable
            public void run() {
                if (OverlayService.sInstance != s) {
                    return;
                }
                if (!OverlayService.running) {
                    if (s.prefs.anyOverlayEnabled()) {
                        s.retryCount = 0;
                        s.scheduleStart(300L);
                        return;
                    }
                    return;
                }
                if ((s.container != null || s.specsContainer != null) && !s.usingAccessibility) {
                    s.rebuildOverlay();
                }
            }
        });
    }

    static void onAccessibilityDisconnected() {
        OverlayService s = sInstance;
        if (s == null) {
            return;
        }
        s.handler.post(new Runnable() { // from class: com.tv.overlay.OverlayService.20
            @Override // java.lang.Runnable
            public void run() {
                if (OverlayService.sInstance != s || !OverlayService.running) {
                    return;
                }
                if (!(s.container == null && s.specsContainer == null) && s.usingAccessibility) {
                    if (!Compat.canDrawOverlays(s)) {
                        s.stopSelf();
                    } else {
                        s.rebuildOverlay();
                    }
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void rebuildOverlay() {
        WindowManager w = this.hostWm != null ? this.hostWm : this.wm;
        if (this.container != null && w != null) {
            removeViewNow(w, this.container);
        }
        if (this.specsContainer != null && w != null) {
            removeViewNow(w, this.specsContainer);
        }
        this.handler.removeCallbacks(this.reattachTask);
        this.handler.removeCallbacks(this.stackReflowTask);
        this.handler.removeCallbacks(this.freeAnchorTask);
        this.handler.removeCallbacks(this.captureFreeAnchorTask);
        this.detachedView = null;
        this.container = null;
        this.row = null;
        this.lp = null;
        this.tvDown = null;
        this.tvUp = null;
        this.specsContainer = null;
        this.specsLp = null;
        this.specRows = null;
        this.lastSpecsData = null;
        this.lastSpecsKey = "";
        this.specsLayoutValid = false;
        this.lastSpecsLayoutW = 0;
        this.lastSpecsLayoutH = 0;
        this.specsSampleFailures = 0;
        this.specsRefreshQueued = false;
        this.trafficOriginX = 0;
        this.trafficOriginY = 0;
        this.specsOriginX = 0;
        this.specsOriginY = 0;
        this.stackReflowing = false;
        this.applyingFreeAnchor = false;
        this.hostWm = null;
        this.usingAccessibility = false;
        this.usingUiHost = false;
        this.hostToken = null;
        if (!addOverlay()) {
            running = false;
            this.handler.removeCallbacks(this.ticker);
            handleStartFailure();
        }
    }

    @Override // android.app.Service, android.content.ComponentCallbacks
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        refreshScreenSize();
        forceRefresh();
        this.handler.postDelayed(new Runnable() { // from class: com.tv.overlay.OverlayService.21
            @Override // java.lang.Runnable
            public void run() {
                if (OverlayService.this.prefs == null) {
                    return;
                }
                boolean stacked = (OverlayService.this.prefs.stackCorner() < 0 || OverlayService.this.container == null || OverlayService.this.lp == null || OverlayService.this.specsContainer == null || OverlayService.this.specsLp == null) ? false : true;
                if (stacked) {
                    OverlayService.this.scheduleStackReflow();
                    return;
                }
                if (OverlayService.this.prefs.enabled() && OverlayService.this.container != null && OverlayService.this.lp != null) {
                    OverlayService.this.applyPositionParams();
                    OverlayService.this.pushLayout();
                }
                if (OverlayService.this.prefs.showSpecs() && OverlayService.this.specsContainer != null && OverlayService.this.specsLp != null) {
                    OverlayService.this.applySpecsPosition();
                    OverlayService.this.pushSpecsLayout();
                }
            }
        }, 200L);
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void refreshScreenSize() {
        DisplayMetrics dm = new DisplayMetrics();
        boolean ok = false;
        if (Build.VERSION.SDK_INT >= 30 && this.wm != null) {
            try {
                Rect b = this.wm.getMaximumWindowMetrics().getBounds();
                if (b.width() > 0 && b.height() > 0) {
                    dm.widthPixels = b.width();
                    dm.heightPixels = b.height();
                    ok = true;
                }
            } catch (Throwable th) {
            }
        }
        if (!ok && this.wm != null) {
            try {
                Display d = this.wm.getDefaultDisplay();
                if (d != null) {
                    if (Build.VERSION.SDK_INT >= 17) {
                        d.getRealMetrics(dm);
                    } else {
                        d.getMetrics(dm);
                    }
                    ok = dm.widthPixels > 0 && dm.heightPixels > 0;
                }
            } catch (Throwable th2) {
            }
        }
        if (!ok) {
            dm = getResources().getDisplayMetrics();
        }
        this.screenW = dm.widthPixels;
        this.screenH = dm.heightPixels;
    }

    private int screenWidth() {
        if (this.screenW <= 0) {
            refreshScreenSize();
        }
        if (this.screenW <= 0) {
            this.screenW = getResources().getDisplayMetrics().widthPixels;
        }
        return this.screenW;
    }

    private int screenHeight() {
        if (this.screenH <= 0) {
            refreshScreenSize();
        }
        if (this.screenH <= 0) {
            this.screenH = getResources().getDisplayMetrics().heightPixels;
        }
        return this.screenH;
    }

    private int usableHeight() {
        return Math.max(1, screenHeight());
    }

    

    private int clampScreenX(int x, int w) {
        return Math.max(0, Math.min(x, Math.max(0, screenWidth() - w)));
    }

    private int clampScreenY(int y, int h) {
        return Math.max(0, Math.min(y, Math.max(0, usableHeight() - h)));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dp(float v) {
        return Math.round(TypedValue.applyDimension(1, v, getResources().getDisplayMetrics()));
    }

    private static int applicationOverlayType() {
        if (Build.VERSION.SDK_INT >= 26) {
            return 2038;
        }
        return 2002;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean addOverlay() {
        if (isWindowSuppressed()) {
            this.hostWm = null;
            this.usingAccessibility = false;
            this.usingUiHost = false;
            this.hostToken = null;
            return this.prefs.enabled() || this.prefs.showSpecs();
        }
        if (hasUiHost()) {
            if (addOverlayOn(sUiHostWm, 1000, false, true, sUiHostToken)) {
                return true;
            }
            sUiHostWm = null;
            sUiHostToken = null;
        }
        OverlayAccessibilityService acc = OverlayAccessibilityService.get();
        boolean accMode = acc != null && OverlayAccessibilityService.supportsAccessibilityOverlay();
        WindowManager target = accMode ? acc.overlayWindowManager() : this.wm;
        if (target == null) {
            return false;
        }
        int type = accMode ? 2032 : applicationOverlayType();
        return addOverlayOn(target, type, accMode, false, null);
    }

    private boolean addOverlayOn(WindowManager target, int type, boolean accMode, boolean uiHost, IBinder token) {
        this.hostWm = target;
        this.usingAccessibility = accMode;
        this.usingUiHost = uiHost;
        this.hostToken = token;
        boolean added = this.prefs.enabled() ? false | addTrafficOverlay(type) : false;
        if (this.prefs.showSpecs()) {
            added |= addSpecsOverlay(type);
        }
        if (!added) {
            this.hostWm = null;
            this.usingAccessibility = false;
            this.usingUiHost = false;
            this.hostToken = null;
            return false;
        }
        if (this.container != null) {
            this.lastCorner = this.prefs.corner();
            this.lastTextSize = this.prefs.textSizeSp();
            this.lastShowBg = this.prefs.showBackground();
            renderInitialRates();
        }
        if (this.prefs.showSpecs()) {
            updateSpecs();
            return true;
        }
        return true;
    }

    private boolean addTrafficOverlay(int type) {
        WindowManager target = this.hostWm != null ? this.hostWm : this.wm;
        if (target == null || this.container != null) {
            return false;
        }
        this.container = new LinearLayout(this);
        this.container.setOrientation(1);
        this.container.setGravity(1);
        this.container.setPadding(dp(10.0f), dp(6.0f), dp(10.0f), dp(6.0f));
        this.row = new LinearLayout(this);
        this.row.setOrientation(0);
        this.row.setGravity(16);
        this.tvDown = buildTextView();
        this.tvUp = buildTextView();
        this.trafficColW = 0;
        LinearLayout.LayoutParams upLp = new LinearLayout.LayoutParams(-2, -2);
        LinearLayout.LayoutParams downLp = new LinearLayout.LayoutParams(-2, -2);
        downLp.leftMargin = dp(10.0f);
        this.row.addView(this.tvUp, upLp);
        this.row.addView(this.tvDown, downLp);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-2, -2);
        this.container.addView(this.row, rowLp);
        this.lp = newOverlayLayoutParams(type);
        this.container.setOnTouchListener(new View.OnTouchListener() { // from class: com.tv.overlay.OverlayService.22
            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View v, MotionEvent event) {
                return OverlayService.this.handleTouch(event);
            }
        });
        this.container.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { // from class: com.tv.overlay.OverlayService.23
            @Override // android.view.View.OnLayoutChangeListener
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (OverlayService.this.container == null || OverlayService.this.lp == null) {
                    return;
                }
                int[] loc = new int[2];
                v.getLocationOnScreen(loc);
                OverlayService.this.trafficOriginX = loc[0] - OverlayService.this.lp.x;
                OverlayService.this.trafficOriginY = loc[1] - OverlayService.this.lp.y;
                if (OverlayService.this.prefs != null && OverlayService.this.prefs.stackCorner() >= 0) {
                    if (!OverlayService.this.stackReflowing) {
                        OverlayService.this.scheduleStackReflow();
                        return;
                    }
                    return;
                }
                boolean sizeChanged = (r - l == or - ol && b - t == ob - ot) ? false : true;
                if (OverlayService.this.prefs.corner() != -1) {
                    if (sizeChanged) {
                        OverlayService.this.applyPositionParams();
                        OverlayService.this.pushLayout();
                        return;
                    }
                    return;
                }
                if (OverlayService.this.freeStackLinked && sizeChanged && !OverlayService.this.applyingFreeAnchor) {
                    OverlayService.this.applyFreeStackAnchor();
                    return;
                }
                int nx = OverlayService.this.clampX(OverlayService.this.lp.x);
                int ny = OverlayService.this.clampY(OverlayService.this.lp.y);
                if (nx != OverlayService.this.lp.x || ny != OverlayService.this.lp.y) {
                    OverlayService.this.lp.x = nx;
                    OverlayService.this.lp.y = ny;
                    OverlayService.this.syncFreeRatioFromLp();
                    OverlayService.this.pushLayout();
                }
                if (sizeChanged) {
                    OverlayService.this.scheduleCaptureFreeStackAnchor(false);
                }
            }
        });
        this.container.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() { // from class: com.tv.overlay.OverlayService.24
            @Override // android.view.View.OnAttachStateChangeListener
            public void onViewAttachedToWindow(View v) {
                if (v == OverlayService.this.detachedView) {
                    OverlayService.this.detachedView = null;
                }
            }

            @Override // android.view.View.OnAttachStateChangeListener
            public void onViewDetachedFromWindow(View v) {
                if (v != OverlayService.this.container || !OverlayService.running || !OverlayService.this.prefs.enabled()) {
                    return;
                }
                OverlayService.this.detachedView = v;
                OverlayService.this.handler.removeCallbacks(OverlayService.this.reattachTask);
                OverlayService.this.handler.postDelayed(OverlayService.this.reattachTask, 1000L);
            }
        });
        this.freeXR = this.prefs.posXRatio();
        this.freeYR = this.prefs.posYRatio();
        this.trafficOriginX = 0;
        this.trafficOriginY = 0;
        refreshScreenSize();
        applyPositionParams();
        applyStyleParams();
        try {
            target.addView(this.container, this.lp);
            this.sampler.reset();
            this.container.post(new Runnable() { // from class: com.tv.overlay.OverlayService.25
                @Override // java.lang.Runnable
                public void run() {
                    if (OverlayService.this.container == null) {
                        return;
                    }
                    if (OverlayService.this.prefs != null && OverlayService.this.prefs.stackCorner() >= 0 && OverlayService.this.specsContainer != null && OverlayService.this.specsLp != null) {
                        OverlayService.this.scheduleStackReflow();
                        return;
                    }
                    if (OverlayService.this.freeStackLinked && OverlayService.this.prefs != null && OverlayService.this.prefs.corner() == -1 && OverlayService.this.specsContainer != null) {
                        OverlayService.this.applyFreeStackAnchor();
                        return;
                    }
                    OverlayService.this.applyPositionParams();
                    OverlayService.this.pushLayout();
                    if (OverlayService.this.specsContainer != null) {
                        OverlayService.this.applySpecsPosition();
                        OverlayService.this.pushSpecsLayout();
                    }
                }
            });
            return true;
        } catch (Throwable t) {
            Log.d("TVOverlay", "traffic add failed type=" + type + " uiHost=" + this.usingUiHost + ": " + t);
            this.container = null;
            this.row = null;
            this.lp = null;
            this.tvDown = null;
            this.tvUp = null;
            this.detachedView = null;
            return false;
        }
    }

    private WindowManager.LayoutParams newOverlayLayoutParams(int type) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-2, -2, type, 808, -3);
        p.gravity = 8388659;
        if (this.usingUiHost && this.hostToken != null) {
            p.token = this.hostToken;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            p.layoutInDisplayCutoutMode = 3;
        } else if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = 1;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            p.setFitInsetsTypes(0);
        }
        return p;
    }

    private boolean addSpecsOverlay(int type) {
        WindowManager target = this.hostWm != null ? this.hostWm : this.wm;
        if (target == null || this.specsContainer != null) {
            return false;
        }
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(1);
        c.setGravity(1);
        TextView[] rows = new TextView[3];
        for (int i = 0; i < rows.length; i++) {
            TextView tv = buildTextView();
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) {
                rowLp.topMargin = dp(4.0f);
            }
            if (i == 0) {
                tv.setText(R.string.specs_placeholder);
            } else {
                tv.setVisibility(8);
            }
            c.addView(tv, rowLp);
            rows[i] = tv;
        }
        this.specRows = rows;
        c.setOnTouchListener(new View.OnTouchListener() { // from class: com.tv.overlay.OverlayService.26
            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View v, MotionEvent event) {
                return OverlayService.this.handleSpecsTouch(event);
            }
        });
        c.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { // from class: com.tv.overlay.OverlayService.27
            @Override // android.view.View.OnLayoutChangeListener
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (v != OverlayService.this.specsContainer || OverlayService.this.specsLp == null) {
                    return;
                }
                int[] loc = new int[2];
                v.getLocationOnScreen(loc);
                OverlayService.this.specsOriginX = loc[0] - OverlayService.this.specsLp.x;
                OverlayService.this.specsOriginY = loc[1] - OverlayService.this.specsLp.y;
                int nw = r - l;
                int nh = b - t;
                boolean wasLaidOut = OverlayService.this.specsLayoutValid && OverlayService.this.lastSpecsLayoutW > 0 && OverlayService.this.lastSpecsLayoutH > 0;
                boolean sizeChanged = wasLaidOut && nw > 0 && nh > 0 && !(nw == OverlayService.this.lastSpecsLayoutW && nh == OverlayService.this.lastSpecsLayoutH);
                if (nw > 0 && nh > 0) {
                    OverlayService.this.lastSpecsLayoutW = nw;
                    OverlayService.this.lastSpecsLayoutH = nh;
                    OverlayService.this.specsLayoutValid = true;
                }
                if (OverlayService.this.prefs == null || OverlayService.this.prefs.stackCorner() < 0) {
                    if (nw <= 0 || nh <= 0 || OverlayService.this.prefs == null || OverlayService.this.prefs.corner() != -1 || !OverlayService.this.freeStackLinked || OverlayService.this.applyingFreeAnchor || (!sizeChanged && wasLaidOut)) {
                        int nx = OverlayService.this.clampSpecsX(OverlayService.this.specsLp.x);
                        int ny = OverlayService.this.clampSpecsY(OverlayService.this.specsLp.y);
                        if (nx != OverlayService.this.specsLp.x || ny != OverlayService.this.specsLp.y) {
                            OverlayService.this.specsLp.x = nx;
                            OverlayService.this.specsLp.y = ny;
                            OverlayService.this.syncSpecsRatioFromLp();
                            OverlayService.this.pushSpecsLayout();
                        }
                        OverlayService.this.updateSpecsAlignment();
                        if (nw <= 0 || nh <= 0 || OverlayService.this.prefs == null || OverlayService.this.prefs.corner() != -1 || OverlayService.this.freeStackLinked || OverlayService.this.applyingFreeAnchor) {
                            return;
                        }
                        if (sizeChanged || !wasLaidOut) {
                            OverlayService.this.maybeCaptureFreeStackAnchor(false);
                            return;
                        }
                        return;
                    }
                    OverlayService.this.applyFreeStackAnchor();
                    return;
                }
                if (!OverlayService.this.stackReflowing) {
                    OverlayService.this.scheduleStackReflow();
                }
            }
        });
        c.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() { // from class: com.tv.overlay.OverlayService.28
            @Override // android.view.View.OnAttachStateChangeListener
            public void onViewAttachedToWindow(View v) {
                if (v == OverlayService.this.detachedView) {
                    OverlayService.this.detachedView = null;
                }
            }

            @Override // android.view.View.OnAttachStateChangeListener
            public void onViewDetachedFromWindow(View v) {
                if (v != OverlayService.this.specsContainer || !OverlayService.running || !OverlayService.this.prefs.showSpecs()) {
                    return;
                }
                OverlayService.this.detachedView = v;
                OverlayService.this.handler.removeCallbacks(OverlayService.this.reattachTask);
                OverlayService.this.handler.postDelayed(OverlayService.this.reattachTask, 1000L);
            }
        });
        this.specsContainer = c;
        this.lastSpecsData = null;
        this.lastSpecsKey = "";
        this.specsOriginX = 0;
        this.specsOriginY = 0;
        final boolean firstPlacement = !this.prefs.hasSpecsPosition();
        this.specsFreeXR = this.prefs.specsPosXRatio();
        this.specsFreeYR = this.prefs.specsPosYRatio();
        this.specsLp = newOverlayLayoutParams(type);
        applySpecsStyle();
        applySpecsPosition();
        try {
            target.addView(c, this.specsLp);
            c.post(new Runnable() { // from class: com.tv.overlay.OverlayService.29
                @Override // java.lang.Runnable
                public void run() {
                    int corner;
                    if (OverlayService.this.specsContainer == null) {
                        return;
                    }
                    OverlayService.this.applySpecsStyle();
                    if (firstPlacement && OverlayService.this.container != null && OverlayService.this.lp != null && (corner = OverlayService.this.prefs.corner()) != -1) {
                        boolean laidOut = OverlayService.this.layoutStackedBlock(corner, true);
                        OverlayService.this.prefs.setStackCorner(corner);
                        OverlayService.this.handler.removeCallbacks(OverlayService.this.stackReflowTask);
                        if (laidOut) {
                            return;
                        }
                        OverlayService.this.scheduleStackReflow();
                        return;
                    }
                    if (OverlayService.this.prefs.stackCorner() >= 0 && OverlayService.this.container != null && OverlayService.this.lp != null) {
                        OverlayService.this.scheduleStackReflow();
                        return;
                    }
                    if (OverlayService.this.freeStackLinked && OverlayService.this.prefs.corner() == -1 && OverlayService.this.container != null && OverlayService.this.lp != null) {
                        OverlayService.this.applyFreeStackAnchor();
                    } else {
                        OverlayService.this.applySpecsPosition();
                        OverlayService.this.pushSpecsLayout();
                    }
                }
            });
            return true;
        } catch (Throwable t) {
            Log.d("TVOverlay", "specs add failed type=" + type + " uiHost=" + this.usingUiHost + ": " + t);
            this.specsContainer = null;
            this.specsLp = null;
            this.specRows = null;
            this.lastSpecsData = null;
            this.lastSpecsKey = "";
            return false;
        }
    }

    private static void removeViewNow(WindowManager w, View v) {
        if (w == null || v == null) {
            return;
        }
        try {
            w.removeViewImmediate(v);
        } catch (Throwable th) {
            try {
                w.removeView(v);
            } catch (Throwable th2) {
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void detachAllOverlays() {
        removeTrafficOverlay();
        removeSpecsOverlay();
        this.handler.removeCallbacks(this.reattachTask);
        this.handler.removeCallbacks(this.stackReflowTask);
        this.handler.removeCallbacks(this.freeAnchorTask);
        this.handler.removeCallbacks(this.captureFreeAnchorTask);
        this.detachedView = null;
        this.container = null;
        this.row = null;
        this.lp = null;
        this.tvDown = null;
        this.tvUp = null;
        this.specsContainer = null;
        this.specsLp = null;
        this.specRows = null;
        this.lastSpecsData = null;
        this.lastSpecsKey = "";
        this.specsLayoutValid = false;
        this.lastSpecsLayoutW = 0;
        this.lastSpecsLayoutH = 0;
        this.specsSampleFailures = 0;
        this.specsRefreshQueued = false;
        this.trafficOriginX = 0;
        this.trafficOriginY = 0;
        this.specsOriginX = 0;
        this.specsOriginY = 0;
        this.stackReflowing = false;
        this.applyingFreeAnchor = false;
        this.hostWm = null;
        this.usingAccessibility = false;
        this.usingUiHost = false;
        this.hostToken = null;
    }

    private void removeSpecsOverlay() {
        View old = this.specsContainer;
        if (old == null) {
            return;
        }
        boolean keepStack = this.prefs != null && this.prefs.stackCorner() >= 0;
        this.specsContainer = null;
        this.specsLp = null;
        this.specRows = null;
        this.lastSpecsData = null;
        this.lastSpecsKey = "";
        this.specsLayoutValid = false;
        this.lastSpecsLayoutW = 0;
        this.lastSpecsLayoutH = 0;
        this.specsSampleFailures = 0;
        this.specsOriginX = 0;
        this.specsOriginY = 0;
        this.handler.removeCallbacks(this.freeAnchorTask);
        this.handler.removeCallbacks(this.captureFreeAnchorTask);
        if (this.detachedView == old) {
            this.detachedView = null;
            this.handler.removeCallbacks(this.reattachTask);
        }
        WindowManager w = this.hostWm != null ? this.hostWm : this.wm;
        if (w != null) {
            removeViewNow(w, old);
        }
        if (keepStack && this.container != null && this.lp != null) {
            applyPositionParams();
            pushLayout();
        } else if (this.freeStackLinked && this.container != null && this.lp != null && this.prefs != null && this.prefs.corner() == -1) {
            applyFreeStackAnchor();
        }
    }

    private void removeTrafficOverlay() {
        View old = this.container;
        if (old == null) {
            return;
        }
        this.container = null;
        this.row = null;
        this.lp = null;
        this.tvDown = null;
        this.tvUp = null;
        this.trafficColW = 0;
        this.trafficOriginX = 0;
        this.trafficOriginY = 0;
        if (this.detachedView == old) {
            this.detachedView = null;
            this.handler.removeCallbacks(this.reattachTask);
        }
        WindowManager w = this.hostWm != null ? this.hostWm : this.wm;
        if (w != null) {
            removeViewNow(w, old);
        }
    }

    private void syncVisibility() {
        int type;
        if (this.prefs == null || !running) {
            return;
        }
        if (isWindowSuppressed()) {
            if (this.container != null || this.specsContainer != null || this.hostWm != null) {
                detachAllOverlays();
                return;
            }
            return;
        }
        if (this.hostWm == null) {
            return;
        }
        if (this.usingUiHost && this.hostWm != null) {
            type = 1000;
        } else if (this.usingAccessibility) {
            type = 2032;
        } else {
            type = applicationOverlayType();
        }
        if (this.prefs.enabled()) {
            if (this.container == null) {
                addTrafficOverlay(type);
            }
        } else {
            removeTrafficOverlay();
        }
        if (this.prefs.showSpecs()) {
            if (this.specsContainer == null) {
                addSpecsOverlay(type);
                return;
            }
            return;
        }
        removeSpecsOverlay();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void syncAllNow() {
        if (!running || this.prefs == null) {
            return;
        }
        syncVisibility();
        syncIfChanged();
        if (this.prefs.enabled()) {
            updateRates();
        } else if (sLiveUpRate != null || sLiveDownRate != null) {
            sLiveUpRate = null;
            sLiveDownRate = null;
            notifyLivePreview();
        }
        if (this.prefs.showSpecs()) {
            updateSpecs();
        } else {
            if (this.specsSampler != null) {
                this.specsSampler.onSpecsDisabled();
            }
            if (sLiveSpecsData != null || sLiveSnapshot != null) {
                sLiveSpecsData = null;
                sLiveSnapshot = null;
                notifyLivePreview();
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applySpecsStyle() {
        int specSize = this.prefs.specsTextSizeSp();
        int color = this.prefs.specsColor();
        this.lastSpecsTextSize = specSize;
        this.lastSpecsColor = color;
        if (this.specsContainer == null || this.specRows == null) {
            return;
        }
        int maxWidth = Math.max(dp(120.0f), screenWidth() - dp(48.0f));
        for (int i = 0; i < this.specRows.length; i++) {
            TextView row = this.specRows[i];
            if (row != null) {
                row.setTextSize(2, rowTextSizeSp(specSize, i));
                row.setTextColor(color);
                row.setShadowLayer(dp(3.0f), 0.0f, dp(1.0f), shadowFor(color));
                row.setGravity(17);
                row.setMaxWidth(maxWidth);
            }
        }
        this.lastSpecsShowBg = this.prefs.showBackground();
        applyOverlayChrome(this.specsContainer.getVisibility() == 0);
        updateSpecsAlignment();
        if (this.lastSpecsData != null) {
            renderSpecsRows(this.lastSpecsData, true);
        }
    }

    private static int rowTextSizeSp(int baseSizeSp, int rowIndex) {
        float scale;
        if (rowIndex == 0) {
            scale = 1.0f;
        } else {
            scale = rowIndex == 1 ? 0.94f : 0.86f;
        }
        return Math.max(8, Math.round(baseSizeSp * scale));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateSpecsAlignment() {
        if (this.specsContainer == null) {
            return;
        }
        this.specsContainer.setGravity(1);
        if (this.specRows == null) {
            return;
        }
        for (TextView row : this.specRows) {
            if (row != null) {
                row.setGravity(17);
            }
        }
    }

    private void renderSpecsRows(ScreenInfoSampler.SpecsData data, boolean force) {
        if (this.specRows == null || data == null) {
            return;
        }
        renderSpecRow(this.specRows[0], data.line1, 0, force);
        renderSpecRow(this.specRows[1], data.line2, 1, force);
        renderSpecRow(this.specRows[2], data.line3, 2, force);
        if (this.prefs == null || this.prefs.stackCorner() < 0) {
            return;
        }
        scheduleStackReflow();
    }

    private void renderSpecRow(TextView tv, ScreenInfoSampler.SpecLine line, int rowIndex, boolean force) {
        if (tv == null) {
            return;
        }
        if (line == null || line.isEmpty()) {
            tv.setVisibility(8);
            if (tv.getText() == null || tv.getText().length() <= 0) {
                return;
            }
            tv.setText("");
            return;
        }
        String plain = line.plain();
        tv.setVisibility(0);
        if (force || tv.getText() == null || !plain.equals(tv.getText().toString())) {
            tv.setText(buildSpecRow(line, rowIndex));
        }
    }

    private CharSequence buildSpecRow(ScreenInfoSampler.SpecLine line, int rowIndex) {
        int i;
        ScreenInfoSampler.SpecLine specLine = line;
        int baseSize = this.prefs.specsTextSizeSp();
        int baseColor = this.prefs.specsColor();
        float rowBaseSp = rowTextSizeSp(baseSize, rowIndex);
        float basePx = TypedValue.applyDimension(2, rowBaseSp, getResources().getDisplayMetrics());
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int n = specLine.tokens.size();
        int i2 = 0;
        while (i2 < n) {
            ScreenInfoSampler.SpecToken token = specLine.tokens.get(i2);
            if (i2 > 0) {
                int s = sb.length();
                sb.append((CharSequence) "  ·  ");
                int e = sb.length();
                sb.setSpan(new AbsoluteSizeSpan(Math.max(1, Math.round(basePx * 0.78f))), s, e, 33);
                sb.setSpan(new ForegroundColorSpan(withAlpha(baseColor, 0.34f)), s, e, 33);
            }
            if (token.label != null && token.label.length() > 0) {
                int s2 = sb.length();
                sb.append((CharSequence) token.label).append(' ');
                int e2 = sb.length();
                sb.setSpan(new AbsoluteSizeSpan(Math.max(1, Math.round(0.78f * basePx))), s2, e2, 33);
                sb.setSpan(new ForegroundColorSpan(withAlpha(baseColor, 0.62f)), s2, e2, 33);
            }
            int s3 = sb.length();
            sb.append((CharSequence) token.value);
            int e3 = sb.length();
            float scale = 1.0f;
            float alpha = 1.0f;
            if (token.tone == 1) {
                scale = 0.9f;
                alpha = 0.72f;
            } else if (rowIndex == 2) {
                alpha = 0.88f;
            } else if (rowIndex == 1) {
                alpha = 0.96f;
            }
            if (scale >= 0.999f) {
                i = 33;
            } else {
                i = 33;
                sb.setSpan(new AbsoluteSizeSpan(Math.max(1, Math.round(basePx * scale))), s3, e3, 33);
            }
            if (alpha < 0.999f) {
                sb.setSpan(new ForegroundColorSpan(withAlpha(baseColor, alpha)), s3, e3, i);
            }
            i2++;
            specLine = line;
        }
        return sb;
    }

    private static int withAlpha(int color, float alpha) {
        int a = Math.round(((color >>> 24) & 255) * alpha);
        return (a << 24) | (16777215 & color);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applySpecsPosition() {
        if (this.specsContainer == null || this.specsLp == null) {
            return;
        }
        if (this.freeStackLinked && this.prefs != null && this.prefs.corner() == -1 && this.prefs.stackCorner() < 0 && viewWidth(this.specsContainer) > 0 && viewHeight(this.specsContainer) > 0 && this.container != null && this.lp != null && viewWidth(this.container) > 0 && viewHeight(this.container) > 0) {
            applyFreeStackAnchor();
            return;
        }
        int sw = screenWidth();
        int ush = usableHeight();
        if (sw <= 0 || ush <= 0) {
            return;
        }
        float xr = this.specsFreeXR >= 0.0f ? this.specsFreeXR : this.prefs.specsPosXRatio();
        float yr = this.specsFreeYR >= 0.0f ? this.specsFreeYR : this.prefs.specsPosYRatio();
        this.specsFreeXR = clamp01(xr);
        this.specsFreeYR = clamp01(yr);
        int sx = clampScreenX(Math.round(this.specsFreeXR * sw), specsWidthPx());
        int sy = clampScreenY(Math.round(this.specsFreeYR * ush), specsHeightPx());
        this.specsLp.gravity = 8388659;
        this.specsLp.x = sx - this.specsOriginX;
        this.specsLp.y = sy - this.specsOriginY;
        updateSpecsAlignment();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void arrangeSpecsSmart() {
        if (this.container == null || this.lp == null || this.specsContainer == null || this.specsLp == null) {
            return;
        }
        if (layoutStackedBlock(2, true)) {
            clearFreeStackAnchor(true);
            this.prefs.setCorner(2);
            this.lastCorner = 2;
            this.prefs.setStackCorner(2);
            this.handler.removeCallbacks(this.stackReflowTask);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean layoutStackedBlock(int corner, boolean save) {
        if (this.container == null || this.lp == null || this.specsContainer == null || this.specsLp == null) {
            return false;
        }
        int mainW = viewWidth(this.container);
        int mainH = viewHeight(this.container);
        boolean specVisible = this.specsContainer.getVisibility() == 0;
        int specW = specVisible ? viewWidth(this.specsContainer) : 0;
        int specH = specVisible ? viewHeight(this.specsContainer) : 0;
        if (mainW <= 0 || mainH <= 0) {
            return false;
        }
        if (specVisible && (specW <= 0 || specH <= 0)) {
            return false;
        }
        int sw = screenWidth();
        int ush = usableHeight();
        if (sw <= 0 || ush <= 0) {
            return false;
        }
        int gap = specVisible ? (this.prefs.showBackground() ? dp(2.0f) : -dp(2.0f)) : 0;
        int blockW = Math.max(mainW, specW);
        int blockH = mainH + (specVisible ? gap + specH : 0);
        int blockLeft;
        int blockTop;
        switch (corner) {
            case 0:
                blockLeft = 0;
                blockTop = 0;
                break;
            case 1:
                blockLeft = sw - blockW;
                blockTop = 0;
                break;
            case 2:
            default:
                blockLeft = sw - blockW;
                blockTop = ush - blockH;
                break;
            case 3:
                blockLeft = 0;
                blockTop = ush - blockH;
                break;
        }
        int blockLeft2 = Math.max(0, Math.min(blockLeft, Math.max(0, sw - blockW)));
        int blockTop2 = Math.max(0, Math.min(blockTop, Math.max(0, ush - blockH)));
        int blockCenter = blockLeft2 + (blockW / 2);
        int mainX = blockCenter - (mainW / 2);
        int specX = blockCenter - (specW / 2);
        int specY = blockTop2 + mainH + gap;
        updateTrafficAlignment();
        int newMainLpX = mainX - this.trafficOriginX;
        int newMainLpY = blockTop2 - this.trafficOriginY;
        boolean mainChanged = !(this.lp.gravity == 8388659 && this.lp.x == newMainLpX && this.lp.y == newMainLpY);
        this.lp.gravity = 8388659;
        this.lp.x = newMainLpX;
        this.lp.y = newMainLpY;
        boolean specChanged = false;
        if (specVisible) {
            int newSpecLpX = specX - this.specsOriginX;
            int newSpecLpY = specY - this.specsOriginY;
            specChanged = !(this.specsLp.gravity == 8388659 && this.specsLp.x == newSpecLpX && this.specsLp.y == newSpecLpY);
            this.specsLp.gravity = 8388659;
            this.specsLp.x = newSpecLpX;
            this.specsLp.y = newSpecLpY;
            this.specsFreeXR = clamp01(specX / (float) sw);
            this.specsFreeYR = clamp01(specY / (float) ush);
            updateSpecsAlignment();
        }
        this.stackReflowing = true;
        try {
            if (mainChanged) {
                pushLayout();
            }
            if (specVisible && (specChanged || save)) {
                this.prefs.setSpecsPosition(this.specsFreeXR, this.specsFreeYR);
                pushSpecsLayout();
            }
        } finally {
            this.stackReflowing = false;
        }
        return true;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int clampSpecsX(int x) {
        int w = specsWidthPx();
        return clampScreenX(x + this.specsOriginX, w) - this.specsOriginX;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int clampSpecsY(int y) {
        int h = specsHeightPx();
        return clampScreenY(y + this.specsOriginY, h) - this.specsOriginY;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void syncSpecsRatioFromLp() {
        if (this.specsLp == null) {
            return;
        }
        int sw = screenWidth();
        int ush = usableHeight();
        if (sw <= 0 || ush <= 0) {
            return;
        }
        this.specsFreeXR = clamp01((this.specsLp.x + this.specsOriginX) / (float) sw);
        this.specsFreeYR = clamp01((this.specsLp.y + this.specsOriginY) / (float) ush);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void pushSpecsLayout() {
        WindowManager w = this.hostWm != null ? this.hostWm : this.wm;
        if (this.specsContainer == null || this.specsLp == null || w == null) {
            return;
        }
        try {
            w.updateViewLayout(this.specsContainer, this.specsLp);
        } catch (Throwable th) {
        }
    }

    private int specsWidthPx() {
        if (this.specsContainer == null) {
            return 0;
        }
        int w = this.specsContainer.getWidth();
        return w <= 0 ? this.specsContainer.getMeasuredWidth() : w;
    }

    private int specsHeightPx() {
        if (this.specsContainer == null) {
            return 0;
        }
        int h = this.specsContainer.getHeight();
        return h <= 0 ? this.specsContainer.getMeasuredHeight() : h;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void moveSpecsBy(int dx, int dy) {
        if (this.specsLp == null) {
            return;
        }
        clearStackMode();
        int w = specsWidthPx();
        int h = specsHeightPx();
        int sw = screenWidth();
        int ush = usableHeight();
        if (w <= 0 || h <= 0 || sw <= 0 || ush <= 0) {
            return;
        }
        this.specsLp.gravity = 8388659;
        this.specsLp.x = clampSpecsX(this.specsLp.x + dx);
        this.specsLp.y = clampSpecsY(this.specsLp.y + dy);
        syncSpecsRatioFromLp();
        this.prefs.setSpecsPosition(this.specsFreeXR, this.specsFreeYR);
        updateSpecsAlignment();
        pushSpecsLayout();
        scheduleCaptureFreeStackAnchor(true);
    }

    private void placeSpecsOnScreen(int x, int y) {
        if (this.specsContainer == null || this.specsLp == null) {
            return;
        }
        clearStackMode();
        int w = specsWidthPx();
        int h = specsHeightPx();
        int sw = screenWidth();
        int ush = usableHeight();
        if (w <= 0 || h <= 0 || sw <= 0 || ush <= 0) {
            return;
        }
        int sx = clampScreenX(x, w);
        int sy = clampScreenY(y, h);
        this.specsLp.gravity = 8388659;
        this.specsLp.x = sx - this.specsOriginX;
        this.specsLp.y = sy - this.specsOriginY;
        this.specsFreeXR = clamp01(sx / (float) sw);
        this.specsFreeYR = clamp01(sy / (float) ush);
        this.prefs.setSpecsPosition(this.specsFreeXR, this.specsFreeYR);
        updateSpecsAlignment();
        pushSpecsLayout();
        scheduleCaptureFreeStackAnchor(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void snapSpecsToCorner(int corner) {
        int x;
        int y;
        int w = specsWidthPx();
        int h = specsHeightPx();
        int sw = screenWidth();
        int ush = usableHeight();
        if (w <= 0 || h <= 0 || sw <= 0 || ush <= 0) {
            return;
        }
        int maxX = Math.max(0, sw - w);
        int maxY = Math.max(0, ush - h);
        switch (corner) {
            case 0:
                x = 0;
                y = 0;
                break;
            case 1:
                x = maxX;
                y = 0;
                break;
            case 2:
            default:
                x = maxX;
                y = maxY;
                break;
            case 3:
                x = 0;
                y = maxY;
                break;
        }
        placeSpecsOnScreen(x, y);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void centerSpecsOnScreen() {
        int w = specsWidthPx();
        int h = specsHeightPx();
        int sw = screenWidth();
        int ush = usableHeight();
        if (w <= 0 || h <= 0 || sw <= 0 || ush <= 0) {
            return;
        }
        placeSpecsOnScreen((sw - w) / 2, (ush - h) / 2);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean handleSpecsTouch(MotionEvent event) {
        if (this.specsContainer == null || this.specsLp == null) {
            return false;
        }
        if (this.prefs.locked()) {
            return handleLockedTouch(event);
        }
        switch (event.getActionMasked()) {
            case 0:
                this.specsDownRawX = event.getRawX();
                this.specsDownRawY = event.getRawY();
                this.specsDownX = this.specsLp.x;
                this.specsDownY = this.specsLp.y;
                this.specsDragging = false;
                return true;
            case 1:
                if (this.specsDragging) {
                    syncSpecsRatioFromLp();
                    this.prefs.setSpecsPosition(this.specsFreeXR, this.specsFreeYR);
                    scheduleCaptureFreeStackAnchor(true);
                }
                this.specsDragging = false;
                return true;
            case 2:
                float dx = event.getRawX() - this.specsDownRawX;
                float dy = event.getRawY() - this.specsDownRawY;
                if (!this.specsDragging && Math.hypot(dx, dy) > this.touchSlop) {
                    this.specsDragging = true;
                    clearStackMode();
                }
                if (this.specsDragging) {
                    this.specsLp.gravity = 8388659;
                    this.specsLp.x = clampSpecsX(this.specsDownX + ((int) dx));
                    this.specsLp.y = clampSpecsY(this.specsDownY + ((int) dy));
                    syncSpecsRatioFromLp();
                    updateSpecsAlignment();
                    pushSpecsLayout();
                }
                return true;
            case 3:
                if (this.specsDragging) {
                    syncSpecsRatioFromLp();
                    this.prefs.setSpecsPosition(this.specsFreeXR, this.specsFreeYR);
                    scheduleCaptureFreeStackAnchor(true);
                }
                this.specsDragging = false;
                return true;
            default:
                return false;
        }
    }

    private TextView buildTextView() {
        TextView tv = new TextView(this);
        tv.setText("--");
        tv.setTypeface(Fonts.bold(this));
        tv.setIncludeFontPadding(false);
        tv.setSingleLine(true);
        return tv;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyPositionParams() {
        int targetX;
        int targetY;
        if (this.lp == null) {
            return;
        }
        int sw = screenWidth();
        int ush = usableHeight();
        if (sw <= 0 || ush <= 0) {
            return;
        }
        int corner = this.prefs.corner();
        if (corner == -1) {
            if (this.freeStackLinked && this.prefs.stackCorner() < 0 && this.container != null && this.specsContainer != null && viewWidth(this.container) > 0 && viewHeight(this.container) > 0 && viewWidth(this.specsContainer) > 0 && viewHeight(this.specsContainer) > 0) {
                applyFreeStackAnchor();
                return;
            }
            this.lp.gravity = 8388659;
            float xr = this.freeXR >= 0.0f ? this.freeXR : this.prefs.posXRatio();
            float yr = this.freeYR >= 0.0f ? this.freeYR : this.prefs.posYRatio();
            if (xr >= 0.0f && yr >= 0.0f) {
                this.freeXR = xr;
                this.freeYR = yr;
                int sx = clampScreenX(Math.round(sw * xr), viewWidth(this.container));
                int sy = clampScreenY(Math.round(ush * yr), viewHeight(this.container));
                this.lp.x = sx - this.trafficOriginX;
                this.lp.y = sy - this.trafficOriginY;
            } else {
                this.lp.x = clampX(this.lp.x);
                this.lp.y = clampY(this.lp.y);
            }
            updateTrafficAlignment();
            return;
        }
        int w = viewWidth(this.container);
        int h = viewHeight(this.container);
        int maxX = Math.max(0, sw - w);
        int maxY = Math.max(0, ush - h);
        switch (corner) {
            case 0:
                targetX = 0;
                targetY = 0;
                break;
            case 1:
            default:
                targetX = maxX;
                targetY = 0;
                break;
            case 2:
                targetX = maxX;
                targetY = maxY;
                break;
            case 3:
                targetX = 0;
                targetY = maxY;
                break;
        }
        this.lp.gravity = 8388659;
        this.lp.x = targetX - this.trafficOriginX;
        this.lp.y = targetY - this.trafficOriginY;
        updateTrafficAlignment();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int clampX(int x) {
        int w = viewWidth(this.container);
        return clampScreenX(x + this.trafficOriginX, w) - this.trafficOriginX;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int clampY(int y) {
        int h = viewHeight(this.container);
        return clampScreenY(y + this.trafficOriginY, h) - this.trafficOriginY;
    }

    private static float clamp01(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    private void applyStyleParams() {
        if (this.container == null) {
            return;
        }
        int size = this.prefs.textSizeSp();
        boolean showBg = this.prefs.showBackground();
        boolean sizeChanged = size != this.lastTextSize;
        this.tvDown.setTextSize(2, size);
        this.tvUp.setTextSize(2, size);
        this.lastTextSize = size;
        if (sizeChanged) {
            this.trafficColW = 0;
        }
        this.tvDown.setVisibility(this.prefs.showDown() ? 0 : 8);
        this.tvUp.setVisibility(this.prefs.showUp() ? 0 : 8);
        int colorDown = this.prefs.colorDown();
        int colorUp = this.prefs.colorUp();
        this.tvDown.setTextColor(colorDown);
        this.tvUp.setTextColor(colorUp);
        this.tvDown.setShadowLayer(dp(3.0f), 0.0f, dp(1.0f), shadowFor(colorDown));
        this.tvUp.setShadowLayer(dp(3.0f), 0.0f, dp(1.0f), shadowFor(colorUp));
        this.lastColorDown = colorDown;
        this.lastColorUp = colorUp;
        lockWidth();
        if (showBg) {
            this.container.setPadding(dp(10.0f), dp(6.0f), dp(10.0f), dp(6.0f));
        } else {
            this.container.setPadding(dp(2.0f), dp(2.0f), dp(2.0f), dp(2.0f));
        }
        if (showBg) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(-1946157056);
            g.setCornerRadius(dp(8.0f));
            Compat.setBg(this.container, g);
        } else {
            Compat.setBg(this.container, null);
        }
        this.lastShowBg = showBg;
    }

    private void applyOverlayChrome(boolean specVisible) {
        if (this.prefs != null && specVisible && this.specsContainer != null) {
            styleOverlayChrome(this.specsContainer, this.prefs.showBackground());
        }
    }

    private void styleOverlayChrome(View v, boolean showBg) {
        if (v == null) {
            return;
        }
        if (!showBg) {
            Compat.setBg(v, null);
            v.setPadding(dp(2.0f), dp(2.0f), dp(2.0f), dp(2.0f));
            return;
        }
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD_FILL);
        g.setCornerRadius(dp(12.0f));
        g.setStroke(Math.max(1, dp(1.0f)), CARD_STROKE);
        Compat.setBg(v, g);
        v.setPadding(dp(12.0f), dp(6.0f), dp(12.0f), dp(6.0f));
    }

    private int shadowFor(int color) {
        int r = (color >> 16) & 255;
        int g = (color >> 8) & 255;
        int b = color & 255;
        double d = r;
        Double.isNaN(d);
        double d2 = g;
        Double.isNaN(d2);
        double d3 = (d * 0.299d) + (d2 * 0.587d);
        double d4 = b;
        Double.isNaN(d4);
        double lum = (d3 + (d4 * 0.114d)) / 255.0d;
        return lum < 0.35d ? -419430401 : -436207616;
    }

    private void lockWidth() {
        if (this.tvDown == null || this.tvUp == null) {
            return;
        }
        int w = this.trafficColW;
        if (this.tvUp.getVisibility() == 0) {
            w = Math.max(w, measureTrafficWidth(this.tvUp));
        }
        if (this.tvDown.getVisibility() == 0) {
            w = Math.max(w, measureTrafficWidth(this.tvDown));
        }
        if (w <= 0) {
            w = dp(24.0f);
        }
        this.trafficColW = w;
        LinearLayout.LayoutParams p1 = (LinearLayout.LayoutParams) this.tvUp.getLayoutParams();
        if (p1 != null && p1.width != w) {
            p1.width = w;
            this.tvUp.setLayoutParams(p1);
        }
        LinearLayout.LayoutParams p2 = (LinearLayout.LayoutParams) this.tvDown.getLayoutParams();
        if (p2 != null && p2.width != w) {
            p2.width = w;
            this.tvDown.setLayoutParams(p2);
        }
        updateTrafficAlignment();
    }

    private int measureTrafficWidth(TextView tv) {
        CharSequence text = tv.getText();
        if (text == null || text.length() == 0) {
            return 0;
        }
        float width = Layout.getDesiredWidth(text, tv.getPaint());
        return ((int) Math.ceil(width)) + dp(1.0f);
    }

    private void updateTrafficAlignment() {
        if (this.prefs == null || this.container == null || this.row == null || this.tvUp == null || this.tvDown == null) {
            return;
        }
        this.tvUp.setGravity(17);
        this.tvDown.setGravity(17);
        this.row.setGravity(16);
        this.container.setGravity(1);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void pushLayout() {
        WindowManager w = this.hostWm != null ? this.hostWm : this.wm;
        if (this.container == null || this.lp == null || w == null) {
            return;
        }
        try {
            w.updateViewLayout(this.container, this.lp);
        } catch (Throwable th) {
        }
    }

    private boolean handleLockedTouch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case 0:
                this.lockedDownRawX = event.getRawX();
                this.lockedDownRawY = event.getRawY();
                this.lockedTouchHintShown = false;
                return true;
            case 1:
            case 3:
                this.lockedTouchHintShown = false;
                return true;
            case 2:
                if (!this.lockedTouchHintShown && Math.hypot(event.getRawX() - this.lockedDownRawX, event.getRawY() - this.lockedDownRawY) > this.touchSlop) {
                    this.lockedTouchHintShown = true;
                    toastPositionLocked();
                }
                return true;
            default:
                return false;
        }
    }

    private void toastPositionLocked() {
        long now = SystemClock.elapsedRealtime();
        if (now - this.lastLockToastAt < 900) {
            return;
        }
        this.lastLockToastAt = now;
        Toast.makeText(getApplicationContext(), R.string.toast_position_locked, 0).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean handleTouch(MotionEvent event) {
        if (this.container == null || this.lp == null) {
            return false;
        }
        if (this.prefs.locked()) {
            return handleLockedTouch(event);
        }
        switch (event.getActionMasked()) {
            case 0:
                this.downRawX = event.getRawX();
                this.downRawY = event.getRawY();
                this.downX = this.lp.x;
                this.downY = this.lp.y;
                this.dragging = false;
                return true;
            case 1:
                if (this.dragging) {
                    saveFreePosition();
                    scheduleCaptureFreeStackAnchor(true);
                }
                this.dragging = false;
                return true;
            case 2:
                float dx = event.getRawX() - this.downRawX;
                float dy = event.getRawY() - this.downRawY;
                if (!this.dragging && Math.hypot(dx, dy) > this.touchSlop) {
                    this.dragging = true;
                    clearStackMode();
                    ensureFreePosition();
                    this.downRawX = event.getRawX();
                    this.downRawY = event.getRawY();
                    this.downX = this.lp.x;
                    this.downY = this.lp.y;
                    dx = 0.0f;
                    dy = 0.0f;
                }
                if (this.dragging) {
                    this.lp.x = clampX(this.downX + ((int) dx));
                    this.lp.y = clampY(this.downY + ((int) dy));
                    syncFreeRatioFromLp();
                    pushLayout();
                }
                return true;
            case 3:
                if (this.dragging) {
                    saveFreePosition();
                    scheduleCaptureFreeStackAnchor(true);
                }
                this.dragging = false;
                return true;
            default:
                return false;
        }
    }

    private void ensureFreePosition() {
        if (this.container == null || this.lp == null) {
            return;
        }
        if (this.prefs.corner() != -1) {
            captureCurrentLocation();
            this.prefs.setFreePosition(this.freeXR, this.freeYR);
            this.lastCorner = -1;
            return;
        }
        if (this.freeXR < 0.0f || this.freeYR < 0.0f) {
            this.freeXR = this.prefs.posXRatio();
            this.freeYR = this.prefs.posYRatio();
        }
        if (this.freeXR < 0.0f || this.freeYR < 0.0f) {
            captureCurrentLocation();
        }
    }

    private void captureCurrentLocation() {
        int w = viewWidth(this.container);
        int h = viewHeight(this.container);
        int sx;
        int sy;
        if (isLaidOutCompat(this.container)) {
            int[] loc = new int[2];
            this.container.getLocationOnScreen(loc);
            this.trafficOriginX = loc[0] - this.lp.x;
            this.trafficOriginY = loc[1] - this.lp.y;
            sx = clampScreenX(loc[0], w);
            sy = clampScreenY(loc[1], h);
        } else {
            sx = clampScreenX(this.lp.x + this.trafficOriginX, w);
            sy = clampScreenY(this.lp.y + this.trafficOriginY, h);
        }
        this.lp.gravity = 8388659;
        this.lp.x = sx - this.trafficOriginX;
        this.lp.y = sy - this.trafficOriginY;
        int sw = screenWidth();
        int ush = usableHeight();
        if (sw > 0 && ush > 0) {
            this.freeXR = clamp01(sx / (float) sw);
            this.freeYR = clamp01(sy / (float) ush);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void moveBy(int dx, int dy) {
        if (this.container == null || this.lp == null || this.prefs.locked()) {
            return;
        }
        clearStackMode();
        ensureFreePosition();
        this.lp.gravity = 8388659;
        this.lp.x = clampX(this.lp.x + dx);
        this.lp.y = clampY(this.lp.y + dy);
        syncFreeRatioFromLp();
        pushLayout();
        this.prefs.setFreePosition(this.freeXR, this.freeYR);
        this.lastCorner = -1;
        scheduleCaptureFreeStackAnchor(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void centerOnScreen() {
        if (this.container == null || this.lp == null || this.prefs.locked()) {
            return;
        }
        clearStackMode();
        int w = viewWidth(this.container);
        int h = viewHeight(this.container);
        int sw = screenWidth();
        int ush = usableHeight();
        if (w <= 0 || h <= 0 || sw <= 0 || ush <= 0) {
            return;
        }
        int sx = Math.max(0, (sw - w) / 2);
        int sy = Math.max(0, (ush - h) / 2);
        this.lp.gravity = 8388659;
        this.lp.x = sx - this.trafficOriginX;
        this.lp.y = sy - this.trafficOriginY;
        this.freeXR = clamp01(sx / (float) sw);
        this.freeYR = clamp01(sy / (float) ush);
        this.prefs.setFreePosition(this.freeXR, this.freeYR);
        this.lastCorner = -1;
        pushLayout();
        scheduleCaptureFreeStackAnchor(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void syncFreeRatioFromLp() {
        if (this.lp == null) {
            return;
        }
        int sw = screenWidth();
        int ush = usableHeight();
        if (sw <= 0 || ush <= 0) {
            return;
        }
        this.freeXR = clamp01((this.lp.x + this.trafficOriginX) / (float) sw);
        this.freeYR = clamp01((this.lp.y + this.trafficOriginY) / (float) ush);
    }

    private void saveFreePosition() {
        if (this.lp == null) {
            return;
        }
        syncFreeRatioFromLp();
        if (this.freeXR < 0.0f || this.freeYR < 0.0f) {
            return;
        }
        this.prefs.setFreePosition(this.freeXR, this.freeYR);
        this.lastCorner = -1;
    }

    private void forceRefresh() {
        if (this.prefs == null) {
            return;
        }
        boolean stacked = (this.prefs.stackCorner() < 0 || this.container == null || this.lp == null || this.specsContainer == null || this.specsLp == null) ? false : true;
        if (this.prefs.enabled() && this.container != null && this.lp != null) {
            if (!stacked) {
                applyPositionParams();
                pushLayout();
            }
            applyStyleParams();
        }
        if (this.specsContainer != null && this.specsLp != null) {
            applySpecsStyle();
            if (!stacked) {
                applySpecsPosition();
                pushSpecsLayout();
            }
        }
        if (this.prefs.showSpecs()) {
            updateSpecs();
        }
        if (stacked) {
            scheduleStackReflow();
        }
    }

    private void syncIfChanged() {
        if (this.prefs == null) {
            return;
        }
        boolean stacked = (this.prefs.stackCorner() < 0 || this.container == null || this.lp == null || this.specsContainer == null || this.specsLp == null) ? false : true;
        if (this.prefs.enabled() && this.container != null && this.lp != null) {
            if (this.prefs.corner() != this.lastCorner) {
                this.lastCorner = this.prefs.corner();
                if (this.prefs.corner() == -1) {
                    this.freeXR = this.prefs.posXRatio();
                    this.freeYR = this.prefs.posYRatio();
                } else {
                    clearFreeStackAnchor(true);
                }
                if (!stacked) {
                    applyPositionParams();
                    pushLayout();
                }
            }
            if (this.prefs.textSizeSp() != this.lastTextSize || this.prefs.showBackground() != this.lastShowBg || this.prefs.colorDown() != this.lastColorDown || this.prefs.colorUp() != this.lastColorUp) {
                applyStyleParams();
                if (stacked) {
                    scheduleStackReflow();
                } else {
                    pushLayout();
                }
            }
        }
        if (this.prefs.showSpecs() && this.specsContainer != null) {
            if (this.prefs.specsTextSizeSp() != this.lastSpecsTextSize || this.prefs.specsColor() != this.lastSpecsColor || this.prefs.showBackground() != this.lastSpecsShowBg) {
                applySpecsStyle();
                if (stacked) {
                    scheduleStackReflow();
                } else {
                    applySpecsPosition();
                    pushSpecsLayout();
                }
            }
        }
    }

    private void renderInitialRates() {
        if (this.container == null || this.tvDown == null || this.tvUp == null || this.prefs == null) {
            return;
        }
        if (sLiveDownRate != null && sLiveUpRate != null) {
            this.tvDown.setText(buildTrafficText("↓", sLiveDownRate, this.prefs.colorDown()));
            this.tvUp.setText(buildTrafficText("↑", sLiveUpRate, this.prefs.colorUp()));
            lockWidth();
            notifyLivePreview();
            return;
        }
        updateRates();
    }

    private void updateRates() {
        if (this.container == null) {
            return;
        }
        long[] r = this.sampler.sample();
        this.lastRxRate = r[0];
        String down = Fmt.speedForOverlay(r[0]);
        String up = Fmt.speedForOverlay(r[1]);
        sLiveDownRate = down;
        sLiveUpRate = up;
        this.tvDown.setText(buildTrafficText("↓", down, this.prefs.colorDown()));
        this.tvUp.setText(buildTrafficText("↑", up, this.prefs.colorUp()));
        lockWidth();
        notifyLivePreview();
    }

    private CharSequence buildTrafficText(String arrow, String value, int color) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        sb.append((CharSequence) arrow);
        int end = sb.length();
        float basePx = TypedValue.applyDimension(2, this.prefs.textSizeSp(), getResources().getDisplayMetrics());
        sb.setSpan(new AbsoluteSizeSpan(Math.max(1, Math.round(0.82f * basePx))), 0, end, 33);
        sb.setSpan(new ForegroundColorSpan(withAlpha(color, 0.62f)), 0, end, 33);
        sb.append(' ').append((CharSequence) value);
        return sb;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateSpecs() {
        ScreenInfoSampler.SpecsData data;
        boolean visibilityChanged;
        if (!this.prefs.showSpecs()) {
            this.specsSampleFailures = 0;
            if (sLiveSpecsData != null || sLiveSnapshot != null) {
                sLiveSpecsData = null;
                sLiveSnapshot = null;
                notifyLivePreview();
                return;
            }
            return;
        }
        if (this.specsContainer == null || this.specRows == null || this.specsSampler == null) {
            return;
        }
        try {
            data = this.specsSampler.sampleData(this.lastRxRate);
        } catch (Throwable th) {
            data = null;
        }
        if (data == null) {
            if (this.specsSampleFailures < 3) {
                this.specsSampleFailures++;
            }
            if (this.specsSampleFailures < 3) {
                // 单次采样失败保留上一次有效内容，避免悬浮窗闪烁/清空
                return;
            }
            data = new ScreenInfoSampler.SpecsData();
        } else {
            this.specsSampleFailures = 0;
        }
        sLiveSnapshot = this.specsSampler.lastSnapshot();
        sLiveSpecsData = data;
        notifyLivePreview();
        boolean hideEmpty = this.prefs.specsHideEmpty();
        if (!data.isEmpty()) {
            if (this.specsContainer.getVisibility() != 0) {
                this.specsContainer.setVisibility(0);
                this.specsLayoutValid = false;
                this.lastSpecsLayoutW = 0;
                this.lastSpecsLayoutH = 0;
                scheduleStackReflow();
            }
            String key = data.plain();
            if (this.lastSpecsData == null || !key.equals(this.lastSpecsKey)) {
                this.lastSpecsKey = key;
                this.lastSpecsData = data;
                renderSpecsRows(data, false);
                scheduleFreeStackAnchor(30L);
                scheduleCaptureFreeStackAnchor(false);
                return;
            }
            return;
        }
        if (hideEmpty) {
            visibilityChanged = this.specsContainer.getVisibility() != 8;
            if (visibilityChanged) {
                this.specsContainer.setVisibility(8);
                this.specsLayoutValid = false;
                this.lastSpecsLayoutW = 0;
                this.lastSpecsLayoutH = 0;
            }
            if (this.specRows[0] != null && this.specRows[0].getText().length() > 0) {
                for (TextView row : this.specRows) {
                    if (row != null) {
                        row.setText("");
                        row.setVisibility(8);
                    }
                }
            }
            this.lastSpecsData = null;
            this.lastSpecsKey = "";
            scheduleStackReflow();
            scheduleFreeStackAnchor(20L);
            return;
        }
        visibilityChanged = this.specsContainer.getVisibility() != 0;
        if (visibilityChanged) {
            this.specsContainer.setVisibility(0);
            this.specsLayoutValid = false;
            this.lastSpecsLayoutW = 0;
            this.lastSpecsLayoutH = 0;
        }
        this.lastSpecsData = null;
        this.lastSpecsKey = "";
        TextView first = this.specRows[0];
        if (first != null) {
            first.setVisibility(0);
            String ph = getString(R.string.specs_placeholder);
            if (first.getText() == null || !ph.equals(first.getText().toString())) {
                first.setText(ph);
            }
        }
        for (int i = 1; i < this.specRows.length; i++) {
            TextView row2 = this.specRows[i];
            if (row2 != null) {
                row2.setVisibility(8);
                if (row2.getText() != null && row2.getText().length() > 0) {
                    row2.setText("");
                }
            }
        }
        scheduleStackReflow();
        scheduleFreeStackAnchor(30L);
    }

    private void startAsForeground() {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotiCompat.ensure(this, CHANNEL_ID, getString(R.string.noti_channel));
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, (Class<?>) MainActivity.class), Build.VERSION.SDK_INT >= 23 ? 67108864 : 0);
        if (Build.VERSION.SDK_INT >= 26) {
            b = new Notification.Builder(this, CHANNEL_ID);
        } else {
            b = new Notification.Builder(this);
        }
        b.setContentTitle(getString(R.string.app_name)).setContentText(getString(R.string.noti_text)).setSmallIcon(android.R.drawable.stat_sys_download_done).setContentIntent(pi).setOngoing(true);
        if (Build.VERSION.SDK_INT >= 16) {
            b.setPriority(-2);
        }
        if (Build.VERSION.SDK_INT >= 17) {
            b.setShowWhen(false);
        }
        try {
            Notification n = Build.VERSION.SDK_INT >= 16 ? b.build() : b.getNotification();
            startForeground(NOTI_ID, n);
        } catch (Throwable th) {
            stopSelf();
        }
    }

    private static boolean isLaidOutCompat(View v) {
        if (v == null) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= 19) {
            return Api19.isLaidOut(v);
        }
        return v.getWidth() > 0 && v.getHeight() > 0;
    }

    private static final class Api19 {
        private Api19() {
        }

        static boolean isLaidOut(View v) {
            return v.isLaidOut();
        }
    }
}
