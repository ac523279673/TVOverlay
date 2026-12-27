package com.tv.overlay;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.database.ContentObserver;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/* JADX INFO: loaded from: classes.dex */
public class OverlayAccessibilityService extends AccessibilityService {
    private static final long GUARD_DEBOUNCE_MS = 1200;
    private static final long GUARD_MIN_INTERVAL_MS = 2500;
    private static final long GUARD_REBIND_DELAY_MS = 1500;
    private static final long GUARD_REBIND_INTERVAL_MS = 30000;
    private static final String TAG = "TVOverlay";
    private static Context sGuardApp;
    private static volatile OverlayAccessibilityService sInstance;
    private static ContentObserver sListObserver;
    private String homePackage;
    private String lastWindowPackage;
    private static volatile boolean sFntvPlayerForeground = false;
    private static final Object sGuardLock = new Object();
    private static final Handler sGuardHandler = new Handler(Looper.getMainLooper());
    private static long sLastGuardAt = 0;
    private static long sLastRebindAt = 0;
    private static long sIntentionalRebindUntil = 0;
    private static boolean sRebindInFlight = false;
    private static final Runnable sGuardCheckTask = new Runnable() { // from class: com.tv.overlay.OverlayAccessibilityService.1
        @Override // java.lang.Runnable
        public void run() {
            Context app;
            synchronized (OverlayAccessibilityService.sGuardLock) {
                app = OverlayAccessibilityService.sGuardApp;
            }
            if (app != null) {
                OverlayAccessibilityService.guardNow(app);
            }
        }
    };

    public static OverlayAccessibilityService get() {
        return sInstance;
    }

    static boolean isFntvPlayerForeground() {
        return sFntvPlayerForeground;
    }

    private static void setFntvPlayerForeground(boolean fg) {
        if (sFntvPlayerForeground == fg) {
            return;
        }
        sFntvPlayerForeground = fg;
        RootCaptureProbe.setTargetForeground(fg);
        try {
            OverlayService.requestSpecsRefresh();
        } catch (Throwable th) {
        }
    }

    public static boolean supportsAccessibilityOverlay() {
        return Build.VERSION.SDK_INT >= 23;
    }

    public static boolean isEnabled(Context ctx) {
        if (ctx == null || !supportsAccessibilityOverlay()) {
            return false;
        }
        try {
            if (Settings.Secure.getInt(ctx.getContentResolver(), "accessibility_enabled", 0) != 1) {
                return false;
            }
            String list = Settings.Secure.getString(ctx.getContentResolver(), "enabled_accessibility_services");
            if (TextUtils.isEmpty(list)) {
                return false;
            }
            ComponentName me = new ComponentName(ctx.getPackageName(), OverlayAccessibilityService.class.getName());
            String full = me.flattenToString();
            String shortName = me.flattenToShortString();
            for (String item : list.split(":")) {
                if (full.equalsIgnoreCase(item) || shortName.equalsIgnoreCase(item)) {
                    return true;
                }
            }
        } catch (Throwable th) {
        }
        return false;
    }

    static void watchEnabledList(Context ctx) {
        if (ctx == null || !supportsAccessibilityOverlay()) {
            return;
        }
        final Context app = ctx.getApplicationContext();
        synchronized (sGuardLock) {
            if (sListObserver != null) {
                return;
            }
            try {
                ContentObserver observer = new ContentObserver(sGuardHandler) { // from class: com.tv.overlay.OverlayAccessibilityService.2
                    @Override // android.database.ContentObserver
                    public void onChange(boolean selfChange) {
                        OverlayAccessibilityService.scheduleGuardCheck(app);
                    }
                };
                ContentResolver cr = app.getContentResolver();
                cr.registerContentObserver(Settings.Secure.getUriFor("enabled_accessibility_services"), false, observer);
                cr.registerContentObserver(Settings.Secure.getUriFor("accessibility_enabled"), false, observer);
                sListObserver = observer;
                sGuardApp = app;
            } catch (Throwable t) {
                Log.w(TAG, "a11y guard: watch failed", t);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void scheduleGuardCheck(Context app) {
        sGuardHandler.removeCallbacks(sGuardCheckTask);
        long delay = GUARD_DEBOUNCE_MS;
        long until = sIntentionalRebindUntil - SystemClock.uptimeMillis();
        if (until > GUARD_DEBOUNCE_MS) {
            delay = until + 250;
        }
        sGuardHandler.postDelayed(sGuardCheckTask, Math.max(delay, 200L));
    }

    static void guardNow(Context ctx) {
        if (ctx == null || !supportsAccessibilityOverlay()) {
            return;
        }
        final Context app = ctx.getApplicationContext();
        watchEnabledList(app);
        Prefs prefs = new Prefs(app);
        if (prefs.anyOverlayEnabled() && prefs.accessibilityUsed() && hasWriteSecureSettings(app)) {
            long now = SystemClock.elapsedRealtime();
            synchronized (sGuardLock) {
                if (now - sLastGuardAt < GUARD_MIN_INTERVAL_MS) {
                    return;
                }
                sLastGuardAt = now;
                new Thread(new Runnable() { // from class: com.tv.overlay.OverlayAccessibilityService.3
                    @Override // java.lang.Runnable
                    public void run() {
                        try {
                            OverlayAccessibilityService.guardOnce(app);
                        } catch (Throwable t) {
                            Log.w(OverlayAccessibilityService.TAG, "a11y guard: check failed", t);
                        }
                    }
                }, "a11y-guard").start();
            }
        }
    }

    static void guardOnBackground(Context ctx) {
        if (ctx == null || !supportsAccessibilityOverlay()) {
            return;
        }
        Context app = ctx.getApplicationContext();
        watchEnabledList(app);
        Prefs prefs = new Prefs(app);
        if (prefs.anyOverlayEnabled() && prefs.accessibilityUsed() && hasWriteSecureSettings(app)) {
            try {
                guardOnce(app);
            } catch (Throwable t) {
                Log.w(TAG, "a11y guard: background check failed", t);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void guardOnce(Context app) {
        if (ensureEnabledFromSecureSettings(app)) {
            return;
        }
        rebindIfStalled(app);
    }

    static boolean ensureEnabledFromSecureSettings(Context ctx) {
        if (ctx == null || !supportsAccessibilityOverlay()) return false;
        try {
            Prefs prefs = new Prefs(ctx);
            if (!prefs.anyOverlayEnabled() || !prefs.accessibilityUsed()) return false;
            if (isEnabled(ctx)) return false;
            if (!hasWriteSecureSettings(ctx)) return false;
            ContentResolver cr = ctx.getContentResolver();
            // 刚被系统改写后立刻读可能拿到旧值，稍等一下
            try {
                Thread.sleep(150L);
            } catch (InterruptedException ignored) {
            }
            String list = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            ComponentName me = new ComponentName(ctx.getPackageName(),
                    OverlayAccessibilityService.class.getName());
            String full = me.flattenToString();
            String shortName = me.flattenToShortString();
            boolean present = false;
            if (!TextUtils.isEmpty(list)) {
                for (String item : list.split(":")) {
                    if (full.equalsIgnoreCase(item) || shortName.equalsIgnoreCase(item)) {
                        present = true;
                        break;
                    }
                }
            }
            if (!present) {
                String next = TextUtils.isEmpty(list) ? full : (list + ":" + full);
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, next);
            }
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
            try {
                Thread.sleep(150L);
            } catch (InterruptedException ignored) {
            }
            if (!isEnabled(ctx)) {
                Log.w(TAG, "a11y guard: write-back did not stick");
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Aerial 的 rebindIfStalled：有些电视被杀后系统设置里仍保留本无障碍服务，但不再重新绑定。
     * 此时用 WRITE_SECURE_SETTINGS 把本服务从启用列表摘下，等 1.5 秒再写回，逼系统重新绑定。
     * 两次写入太近会被系统合并成一次、看起来没有变化，所以这里与 Aerial 一样分两次写。
     * 30 秒最多一次，且只在「已开启、此前开过无障碍、当前确实没有绑定」时执行。
     */
    static boolean rebindIfStalled(Context ctx) {
        if (ctx == null || !supportsAccessibilityOverlay()) {
            return false;
        }
        Context app = ctx.getApplicationContext();
        try {
            Prefs prefs = new Prefs(app);
            if (!prefs.anyOverlayEnabled() || !prefs.accessibilityUsed() || sInstance != null || !isEnabled(app) || !hasWriteSecureSettings(app)) {
                return false;
            }
            long now = SystemClock.elapsedRealtime();
            synchronized (sGuardLock) {
                if (sRebindInFlight) {
                    return false;
                }
                if (now - sLastRebindAt < GUARD_REBIND_INTERVAL_MS) {
                    return false;
                }
                sLastRebindAt = now;
                sRebindInFlight = true;
                sIntentionalRebindUntil = SystemClock.uptimeMillis() + GUARD_REBIND_DELAY_MS + 2000;
                final ContentResolver cr = app.getContentResolver();
                ComponentName me = new ComponentName(app.getPackageName(), OverlayAccessibilityService.class.getName());
                final String full = me.flattenToString();
                final String shortName = me.flattenToShortString();
                Settings.Secure.putString(cr, "enabled_accessibility_services", othersWithout(Settings.Secure.getString(cr, "enabled_accessibility_services"), full, shortName));
                sGuardHandler.postDelayed(new Runnable() { // from class: com.tv.overlay.OverlayAccessibilityService.4
                    @Override // java.lang.Runnable
                    public void run() {
                        try {
                            String nowList = Settings.Secure.getString(cr, "enabled_accessibility_services");
                            String rest = OverlayAccessibilityService.othersWithout(nowList, full, shortName);
                            String next = TextUtils.isEmpty(rest) ? full : rest + ":" + full;
                            Settings.Secure.putString(cr, "enabled_accessibility_services", next);
                            Settings.Secure.putInt(cr, "accessibility_enabled", 1);
                            synchronized (OverlayAccessibilityService.sGuardLock) {
                                OverlayAccessibilityService.sRebindInFlight = false;
                                OverlayAccessibilityService.sIntentionalRebindUntil = 0L;
                            }
                        } catch (Throwable t) {
                            try {
                                Log.w(OverlayAccessibilityService.TAG, "a11y guard: rebind restore failed", t);
                            } finally {
                                synchronized (OverlayAccessibilityService.sGuardLock) {
                                    OverlayAccessibilityService.sRebindInFlight = false;
                                    OverlayAccessibilityService.sIntentionalRebindUntil = 0L;
                                }
                            }
                        }
                    }
                }, GUARD_REBIND_DELAY_MS);
                return true;
            }
        } catch (Throwable th) {
            synchronized (sGuardLock) {
                sRebindInFlight = false;
                sIntentionalRebindUntil = 0L;
                return false;
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String othersWithout(String list, String full, String shortName) {
        StringBuilder rest = new StringBuilder();
        if (!TextUtils.isEmpty(list)) {
            for (String item : list.split(":")) {
                if (!item.isEmpty() && !full.equalsIgnoreCase(item) && !shortName.equalsIgnoreCase(item)) {
                    if (rest.length() > 0) {
                        rest.append(':');
                    }
                    rest.append(item);
                }
            }
        }
        return rest.toString();
    }

    private static boolean hasWriteSecureSettings(Context ctx) {
        int granted;
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                granted = ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS");
            } else {
                granted = ctx.checkPermission("android.permission.WRITE_SECURE_SETTINGS", Process.myPid(), Process.myUid());
            }
            return granted == 0;
        } catch (Throwable th) {
            return false;
        }
    }

    public WindowManager overlayWindowManager() {
        return (WindowManager) getSystemService("window");
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        if (supportsAccessibilityOverlay()) {
            watchEnabledList(this);
        }
    }

    @Override // android.accessibilityservice.AccessibilityService
    protected void onServiceConnected() {
        super.onServiceConnected();
        if (supportsAccessibilityOverlay()) {
            sInstance = this;
            synchronized (sGuardLock) {
                sRebindInFlight = false;
                sIntentionalRebindUntil = 0L;
            }
            watchEnabledList(this);
            try {
                new Prefs(this).setAccessibilityUsed(true);
            } catch (Throwable th) {
            }
            resolveHomePackage();
            configureServiceInfo();
            RevivalSetup.ensureSync(this);
            OverlayService.onAccessibilityConnected();
            OverlayService.reviveIfNeeded(this);
        }
    }

    private void resolveHomePackage() {
        try {
            Intent home = new Intent("android.intent.action.MAIN");
            home.addCategory("android.intent.category.HOME");
            ResolveInfo ri = getPackageManager().resolveActivity(home, 65536);
            if (ri != null && ri.activityInfo != null) {
                this.homePackage = ri.activityInfo.packageName;
            }
        } catch (Throwable th) {
        }
    }

    private void configureServiceInfo() {
        AccessibilityServiceInfo info;
        try {
            if (Build.VERSION.SDK_INT < 16 || (info = getServiceInfo()) == null) {
                return;
            }
            info.eventTypes = 32;
            info.notificationTimeout = 300L;
            info.flags = 0;
            setServiceInfo(info);
        } catch (Throwable th) {
        }
    }

    @Override // android.accessibilityservice.AccessibilityService
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (supportsAccessibilityOverlay() && event != null && event.getEventType() == 32) {
            OverlayService.reviveIfNeeded(this);
            CharSequence pcs = event.getPackageName();
            if (pcs == null) {
                return;
            }
            String pkg = pcs.toString();
            if (pkg.length() == 0 || "com.android.systemui".equals(pkg)) {
                return;
            }
            CharSequence clsCs = event.getClassName();
            String cls = clsCs == null ? "" : clsCs.toString();
            if ("com.trim.tv".equals(pkg)) {
                if (cls.contains("PlayerActivity")) {
                    setFntvPlayerForeground(true);
                    this.lastWindowPackage = pkg;
                    SystemCaptureProbe.onForegroundWindowChanged(pkg, false);
                    RootCaptureProbe.onForegroundWindowChanged(pkg, false);
                    return;
                } else {
                    if (cls.contains("Activity")) {
                        setFntvPlayerForeground(false);
                        this.lastWindowPackage = pkg;
                        SystemCaptureProbe.onForegroundWindowChanged(pkg, false);
                        RootCaptureProbe.onForegroundWindowChanged(pkg, false);
                        return;
                    }
                    return;
                }
            }
            boolean homeOrSelf = pkg.equals(getPackageName())
                    || (this.homePackage != null && pkg.equals(this.homePackage));
            setFntvPlayerForeground(false);
            if ((homeOrSelf || cls.contains("Activity")) && !pkg.equals(this.lastWindowPackage)) {
                this.lastWindowPackage = pkg;
                SystemCaptureProbe.onForegroundWindowChanged(pkg, homeOrSelf);
                RootCaptureProbe.onForegroundWindowChanged(pkg, homeOrSelf);
            }
        }
    }

    @Override // android.accessibilityservice.AccessibilityService
    public void onInterrupt() {
    }

    @Override // android.app.Service
    public boolean onUnbind(Intent intent) {
        if (!supportsAccessibilityOverlay()) {
            return super.onUnbind(intent);
        }
        if (sInstance == this) {
            sInstance = null;
        }
        setFntvPlayerForeground(false);
        OverlayService.onAccessibilityDisconnected();
        watchEnabledList(this);
        scheduleGuardCheck(getApplicationContext());
        return super.onUnbind(intent);
    }

    @Override // android.app.Service
    public void onDestroy() {
        if (sInstance == this) {
            sInstance = null;
        }
        setFntvPlayerForeground(false);
        super.onDestroy();
    }
}
