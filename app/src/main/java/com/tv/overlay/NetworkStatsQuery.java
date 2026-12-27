package com.tv.overlay;

import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.os.Build;
import java.util.HashMap;
import java.util.Map;

/* JADX INFO: loaded from: classes.dex */
final class NetworkStatsQuery {
    private NetworkStatsQuery() {
    }

    static Map<Integer, long[]> query(Context ctx, long start, long end) {
        NetworkStatsManager nsm;
        Map<Integer, long[]> map = new HashMap<>();
        if (Build.VERSION.SDK_INT < 23 || (nsm = (NetworkStatsManager) ctx.getSystemService("netstats")) == null) {
            return map;
        }
        int[] types = {1, 0, 9};
        for (int type : types) {
            NetworkStats stats = null;
            try {
                NetworkStats stats2 = nsm.querySummary(type, null, start, end);
                if (stats2 != null) {
                    try {
                        NetworkStats.Bucket bucket = new NetworkStats.Bucket();
                        while (stats2.hasNextBucket()) {
                            stats2.getNextBucket(bucket);
                            int uid = bucket.getUid();
                            long[] v = map.get(Integer.valueOf(uid));
                            if (v == null) {
                                v = new long[2];
                                map.put(Integer.valueOf(uid), v);
                            }
                            v[0] = v[0] + bucket.getRxBytes();
                            v[1] = v[1] + bucket.getTxBytes();
                        }
                        if (stats2 != null) {
                            stats2.close();
                        }
                    } catch (Throwable th) {
                        stats = stats2;
                        if (stats != null) {
                            try {
                                stats.close();
                            } catch (Throwable th2) {
                            }
                        }
                    }
                } else if (stats2 != null) {
                    try {
                        stats2.close();
                    } catch (Throwable th3) {
                    }
                }
            } catch (Throwable th4) {
            }
        }
        return map;
    }
}
