package com.tv.overlay;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.net.TrafficStats;
import android.os.Build;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* JADX INFO: loaded from: classes.dex */
public final class AppUsageRepository {
    public static volatile boolean lastFromSystemStats = false;
    private static final Map<String, Drawable> ICON_CACHE = new HashMap();
    private static final Map<String, String> LABEL_CACHE = new HashMap();

    public static class AppUsage {
        public Drawable icon;
        public String label;
        public String packageName;
        public long rx;
        public boolean shared;
        public TrafficSplitTracker.Split split;
        public boolean system;
        public long tx;
        public int uid;

        public long total() {
            return this.rx + this.tx;
        }

        public boolean hasTraffic() {
            return this.rx > 0 || this.tx > 0;
        }
    }

    private AppUsageRepository() {
    }

    public static long bootTimeMillis() {
        return System.currentTimeMillis() - SystemClock.elapsedRealtime();
    }

    public static List<AppUsage> query(Context ctx, long start, long end) {
        Map<Integer, long[]> raw;
        List<ApplicationInfo> apps;
        PackageManager pm = ctx.getPackageManager();
        Map<Integer, long[]> raw2 = queryByUid(ctx, start, end);
        boolean fromSystemStats = !raw2.isEmpty();
        if (fromSystemStats) {
            raw = raw2;
        } else {
            raw = fallbackByUid(ctx);
        }
        lastFromSystemStats = fromSystemStats;
        try {
            apps = pm.getInstalledApplications(0);
        } catch (Throwable th) {
            apps = new ArrayList();
        }
        Map<Integer, Integer> uidCount = new HashMap<>();
        for (ApplicationInfo ai : apps) {
            if (ai != null) {
                Integer c = uidCount.get(Integer.valueOf(ai.uid));
                uidCount.put(Integer.valueOf(ai.uid), Integer.valueOf(c == null ? 1 : c.intValue() + 1));
            }
        }
        List<AppUsage> list = new ArrayList<>(apps.size());
        Set<String> seenPkg = new HashSet<>();
        for (ApplicationInfo ai2 : apps) {
            if (ai2 != null && ai2.packageName != null && ai2.enabled && seenPkg.add(ai2.packageName)) {
                AppUsage u = new AppUsage();
                u.uid = ai2.uid;
                u.packageName = ai2.packageName;
                u.label = labelOf(pm, ai2);
                u.icon = iconOf(pm, ai2);
                u.system = (ai2.flags & 1) != 0;
                Integer c2 = uidCount.get(Integer.valueOf(ai2.uid));
                u.shared = c2 != null && c2.intValue() > 1;
                long[] v = raw.get(Integer.valueOf(ai2.uid));
                if (v != null) {
                    u.rx = v[0];
                    u.tx = v[1];
                }
                u.split = TrafficSplitTracker.getSplit(ctx, ai2.uid);
                list.add(u);
            }
        }
        Collections.sort(list, new Comparator<AppUsage>() { // from class: com.tv.overlay.AppUsageRepository.1
            @Override // java.util.Comparator
            public int compare(AppUsage a, AppUsage b) {
                int c3 = Compat.cmp(b.total(), a.total());
                return c3 != 0 ? c3 : a.label.compareToIgnoreCase(b.label);
            }
        });
        return list;
    }

    private static String labelOf(PackageManager pm, ApplicationInfo ai) {
        String label;
        String cached = LABEL_CACHE.get(ai.packageName);
        if (cached != null) {
            return cached;
        }
        try {
            CharSequence cs = pm.getApplicationLabel(ai);
            label = cs == null ? ai.packageName : cs.toString();
        } catch (Throwable th) {
            label = ai.packageName;
        }
        LABEL_CACHE.put(ai.packageName, label);
        return label;
    }

    private static Drawable iconOf(PackageManager pm, ApplicationInfo ai) {
        Drawable cached = ICON_CACHE.get(ai.packageName);
        if (cached != null) {
            return cached;
        }
        Drawable d = null;
        try {
            d = pm.getApplicationIcon(ai);
        } catch (Throwable th) {
        }
        if (d != null) {
            ICON_CACHE.put(ai.packageName, d);
        }
        return d;
    }

    private static Map<Integer, long[]> queryByUid(Context ctx, long start, long end) {
        if (Build.VERSION.SDK_INT < 23) {
            return new HashMap();
        }
        try {
            return NetworkStatsQuery.query(ctx, start, end);
        } catch (Throwable th) {
            return new HashMap();
        }
    }

    private static Map<Integer, long[]> fallbackByUid(Context ctx) {
        Map<Integer, long[]> map = new HashMap<>();
        PackageManager pm = ctx.getPackageManager();
        try {
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (ApplicationInfo ai : apps) {
                if (ai != null) {
                    long rx = TrafficStats.getUidRxBytes(ai.uid);
                    long tx = TrafficStats.getUidTxBytes(ai.uid);
                    if (rx != -1 && tx != -1 && (rx > 0 || tx > 0)) {
                        long[] v = map.get(Integer.valueOf(ai.uid));
                        if (v == null) {
                            v = new long[2];
                            map.put(Integer.valueOf(ai.uid), v);
                        }
                        v[0] = Math.max(v[0], rx);
                        v[1] = Math.max(v[1], tx);
                    }
                }
            }
            return map;
        } catch (Throwable th) {
            return map;
        }
    }
}
