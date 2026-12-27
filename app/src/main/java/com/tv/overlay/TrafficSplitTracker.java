package com.tv.overlay;

import android.content.ContentResolver;
import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/* JADX INFO: loaded from: classes.dex */
final class TrafficSplitTracker {
    private static final int CLASS_LAN = 0;
    private static final int CLASS_WAN = 1;
    private static final String FILE_NAME = "usage_split.txt";
    private static final long SAMPLE_INTERVAL_MS = 2000;
    private static final long SAVE_INTERVAL_MS = 5000;
    private static final String SOCKET_SCRIPT = "echo @@tcp; cat /proc/net/tcp 2>/dev/null; echo @@tcp6; cat /proc/net/tcp6 2>/dev/null; echo @@udp; cat /proc/net/udp 2>/dev/null; echo @@udp6; cat /proc/net/udp6 2>/dev/null";
    static final int STATUS_IDLE = 0;
    static final int STATUS_NEED_SHIZUKU = 2;
    static final int STATUS_OK = 1;
    static final int STATUS_WAIT = 3;
    private static Context appContext;
    private static boolean dirty;
    private static long lastSaveAt;
    private static boolean loaded;
    private static boolean running;
    private static Thread worker;
    private static final Object LOCK = new Object();
    private static final Map<Integer, Entry> ENTRIES = new HashMap();
    private static volatile int status = 0;

    static final class Split {
        public long lanRx;
        public long lanTx;
        public long wanRx;
        public long wanTx;

        Split() {
        }

        public long lanTotal() {
            return this.lanRx + this.lanTx;
        }

        public long wanTotal() {
            return this.wanRx + this.wanTx;
        }
    }

    private static final class Entry {
        boolean hasLast;
        long lanRx;
        long lanTx;
        int lastClass;
        long lastRx;
        long lastTx;
        long wanRx;
        long wanTx;

        private Entry() {
            this.lastClass = 1;
        }
    }

    private TrafficSplitTracker() {
    }

    static void ensureStarted(Context ctx) {
        if (ctx != null && Build.VERSION.SDK_INT >= 23) {
            synchronized (LOCK) {
                appContext = ctx.getApplicationContext();
                if (!loaded) {
                    ensureLoadedLocked();
                }
                if (running && worker != null && worker.isAlive()) {
                    return;
                }
                running = true;
                worker = new Thread(new Runnable() { // from class: com.tv.overlay.TrafficSplitTracker.1
                    @Override // java.lang.Runnable
                    public void run() {
                        TrafficSplitTracker.loop();
                    }
                }, "tvto-split-tracker");
                worker.setDaemon(true);
                worker.start();
            }
        }
    }

    static void stop() {
        synchronized (LOCK) {
            running = false;
            if (worker != null) {
                worker.interrupt();
            }
            worker = null;
            status = 0;
        }
    }

    static int status() {
        return status;
    }

    static Split getSplit(Context ctx, int uid) {
        if (ctx == null) {
            return null;
        }
        synchronized (LOCK) {
            appContext = ctx.getApplicationContext();
            if (!loaded) {
                ensureLoadedLocked();
            }
            Entry e = ENTRIES.get(Integer.valueOf(uid));
            if (e == null) {
                return null;
            }
            Split s = new Split();
            s.lanRx = e.lanRx;
            s.lanTx = e.lanTx;
            s.wanRx = e.wanRx;
            s.wanTx = e.wanTx;
            return s;
        }
    }

    static boolean hasData(Context ctx) {
        boolean z;
        if (ctx == null) {
            return false;
        }
        synchronized (LOCK) {
            appContext = ctx.getApplicationContext();
            if (!loaded) {
                ensureLoadedLocked();
            }
            z = ENTRIES.isEmpty() ? false : true;
        }
        return z;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void loop() {
        while (true) {
            synchronized (LOCK) {
                if (!running) {
                    return;
                }
            }
            long t0 = SystemClock.elapsedRealtime();
            try {
                sampleOnce();
            } catch (Throwable th) {
                status = 3;
            }
            long elapsed = SystemClock.elapsedRealtime() - t0;
            long sleep = SAMPLE_INTERVAL_MS - elapsed;
            if (sleep < 400) {
                sleep = 400;
            }
            try {
                Thread.sleep(sleep);
            } catch (InterruptedException e) {
                synchronized (LOCK) {
                    if (!running) {
                        return;
                    }
                }
            }
        }
    }

    /* JADX WARN: Code duplicated, block: B:131:0x00bf A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:135:0x0139 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:140:0x008e A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:141:0x0213 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:142:0x00b7 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:144:0x0164 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:145:0x00e6 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:146:0x0143 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:33:0x0076 A[Catch: all -> 0x0261, TryCatch #0 {all -> 0x0261, blocks: (B:23:0x004f, B:30:0x0065, B:31:0x006d, B:33:0x0076, B:36:0x009c), top: B:123:0x004f }] */
    /* JADX WARN: Code duplicated, block: B:36:0x009c A[Catch: all -> 0x0261, TRY_LEAVE, TryCatch #0 {all -> 0x0261, blocks: (B:23:0x004f, B:30:0x0065, B:31:0x006d, B:33:0x0076, B:36:0x009c), top: B:123:0x004f }] */
    /* JADX WARN: Code duplicated, block: B:39:0x00af  */
    /* JADX WARN: Code duplicated, block: B:44:0x00cb  */
    /* JADX WARN: Code duplicated, block: B:45:0x00cd A[Catch: all -> 0x020d, TryCatch #4 {all -> 0x020d, blocks: (B:42:0x00bf, B:49:0x00d6, B:48:0x00d4, B:45:0x00cd), top: B:131:0x00bf }] */
    /* JADX WARN: Code duplicated, block: B:47:0x00d1  */
    /* JADX WARN: Code duplicated, block: B:48:0x00d4 A[Catch: all -> 0x020d, TryCatch #4 {all -> 0x020d, blocks: (B:42:0x00bf, B:49:0x00d6, B:48:0x00d4, B:45:0x00cd), top: B:131:0x00bf }] */
    /* JADX WARN: Code duplicated, block: B:99:0x0240 A[Catch: all -> 0x026e, TryCatch #5 {all -> 0x026e, blocks: (B:63:0x0107, B:111:0x026c, B:66:0x0139, B:68:0x0143, B:69:0x0164, B:71:0x016c, B:92:0x01e3, B:74:0x017c, B:89:0x01bb, B:79:0x0197, B:84:0x01a2, B:86:0x01ae, B:97:0x0231, B:99:0x0240, B:100:0x0242, B:102:0x024a, B:104:0x0252, B:106:0x025c, B:107:0x025f), top: B:133:0x0107 }] */
    private static void sampleOnce() {
        Context ctx;
        boolean changed;
        Iterator<Map.Entry<Integer, long[]>> it;
        int uid;
        long[] tv;
        String out;
        Context ctx2;
        long now;
        long rx;
        long tx;
        int[] c;
        int lanC;
        int i;
        int wanC;
        Entry e;
        int wanC2;
        Map<Integer, long[]> totals;
        Map<Integer, int[]> socketCounts;
        Iterator<Map.Entry<Integer, long[]>> it2;
        synchronized (LOCK) {
            ctx = appContext;
        }
        if (ctx == null) {
            return;
        }
        if (!ShizukuController.isGranted(ctx)) {
            status = 2;
            return;
        }
        String out2 = ShizukuController.exec(ctx, SOCKET_SCRIPT, 1800);
        if (out2 == null || out2.indexOf("@@tcp") < 0) {
            status = 3;
            return;
        }
        Map<Integer, int[]> socketCounts2 = parseSockets(out2);
        long now2 = System.currentTimeMillis();
        Map<Integer, long[]> totals2 = NetworkStatsQuery.query(ctx, (now2 - SystemClock.elapsedRealtime()) - SAMPLE_INTERVAL_MS, now2);
        if (totals2.isEmpty()) {
            status = 3;
            return;
        }
        Throwable outerTh = null;
        synchronized (LOCK) {
            try {
                if (loaded) {
                    changed = false;
                    it = totals2.entrySet().iterator();
                    while (it.hasNext()) {
                        Map.Entry<Integer, long[]> te = it.next();
                        uid = te.getKey().intValue();
                        tv = te.getValue();
                        if (tv == null) {
                            out = out2;
                            ctx2 = ctx;
                            now = now2;
                        } else {
                            rx = tv[0];
                            tx = tv[1];
                            out = out2;
                            ctx2 = ctx;
                            if (rx >= 0) {
                                now = now2;
                                if (tx < 0) {
                                    c = socketCounts2.get(Integer.valueOf(uid));
                                    if (c == null) {
                                        lanC = 0;
                                    } else {
                                        lanC = c[0];
                                    }
                                    if (c == null) {
                                        i = 0;
                                    } else {
                                        i = c[1];
                                    }
                                    wanC = i;
                                    e = ENTRIES.get(Integer.valueOf(uid));
                                    if (e == null) {
                                        if (rx != 0) {
                                        }
                                        wanC2 = wanC;
                                        Map<Integer, int[]> socketCounts3 = socketCounts2;
                                        Map<Integer, long[]> totals3 = totals2;
                                        Entry e2 = new Entry();
                                        attribute(e2, rx, tx, lanC, wanC2);
                                        e2.lastRx = rx;
                                        e2.lastTx = tx;
                                        e2.hasLast = true;
                                        ENTRIES.put(Integer.valueOf(uid), e2);
                                        changed = true;
                                        ctx = ctx2;
                                        out2 = out;
                                        now2 = now;
                                        socketCounts2 = socketCounts3;
                                        totals2 = totals3;
                                    } else {
                                        totals = totals2;
                                        socketCounts = socketCounts2;
                                        if (e.hasLast) {
                                            it2 = it;
                                            if (rx >= e.lastRx) {
                                            }
                                            e.wanTx = 0L;
                                            e.wanRx = 0L;
                                            e.lanTx = 0L;
                                            e.lanRx = 0L;
                                            attribute(e, rx, tx, lanC, wanC);
                                            e.lastRx = rx;
                                            e.lastTx = tx;
                                            changed = true;
                                            ctx = ctx2;
                                            out2 = out;
                                            now2 = now;
                                            socketCounts2 = socketCounts;
                                            totals2 = totals;
                                            it = it2;
                                        } else {
                                            attribute(e, rx, tx, lanC, wanC);
                                            e.lastRx = rx;
                                            e.lastTx = tx;
                                            e.hasLast = true;
                                            changed = true;
                                            ctx = ctx2;
                                            out2 = out;
                                            now2 = now;
                                            socketCounts2 = socketCounts;
                                            totals2 = totals;
                                        }
                                    }
                                }
                            } else {
                                now = now2;
                            }
                        }
                        ctx = ctx2;
                        out2 = out;
                        now2 = now;
                        socketCounts2 = socketCounts2;
                        totals2 = totals2;
                        it = it;
                    }
                    status = 1;
                    if (changed) {
                        dirty = true;
                    }
                    long mono = SystemClock.elapsedRealtime();
                    if (dirty) {
                        saveLocked();
                    }
                    return;
                }
                try {
                    ensureLoadedLocked();
                    changed = false;
                    it = totals2.entrySet().iterator();
                    while (it.hasNext()) {
                        Map.Entry<Integer, long[]> te2 = it.next();
                        uid = te2.getKey().intValue();
                        tv = te2.getValue();
                        if (tv == null) {
                            out = out2;
                            ctx2 = ctx;
                            now = now2;
                        } else {
                            rx = tv[0];
                            tx = tv[1];
                            out = out2;
                            ctx2 = ctx;
                            if (rx >= 0) {
                                now = now2;
                                if (tx < 0) {
                                    try {
                                        c = socketCounts2.get(Integer.valueOf(uid));
                                        if (c == null) {
                                            lanC = 0;
                                        } else {
                                            lanC = c[0];
                                        }
                                        if (c == null) {
                                            i = 0;
                                        } else {
                                            i = c[1];
                                        }
                                        wanC = i;
                                        e = ENTRIES.get(Integer.valueOf(uid));
                                        if (e == null) {
                                            if (rx != 0 && tx == 0 && lanC == 0) {
                                                wanC2 = wanC;
                                                if (wanC2 == 0) {
                                                }
                                            } else {
                                                wanC2 = wanC;
                                            }
                                            Map<Integer, int[]> socketCounts4 = socketCounts2;
                                            try {
                                                Map<Integer, long[]> totals4 = totals2;
                                                try {
                                                    Entry e3 = new Entry();
                                                    attribute(e3, rx, tx, lanC, wanC2);
                                                    e3.lastRx = rx;
                                                    e3.lastTx = tx;
                                                    e3.hasLast = true;
                                                    ENTRIES.put(Integer.valueOf(uid), e3);
                                                    changed = true;
                                                    ctx = ctx2;
                                                    out2 = out;
                                                    now2 = now;
                                                    socketCounts2 = socketCounts4;
                                                    totals2 = totals4;
                                                } catch (Throwable th) {
                                                    th = th;
                                                }
                                            } catch (Throwable th2) {
                                                outerTh = th2;
                                            }
                                        } else {
                                            totals = totals2;
                                            socketCounts = socketCounts2;
                                            if (e.hasLast) {
                                                attribute(e, rx, tx, lanC, wanC);
                                                e.lastRx = rx;
                                                e.lastTx = tx;
                                                e.hasLast = true;
                                                changed = true;
                                                ctx = ctx2;
                                                out2 = out;
                                                now2 = now;
                                                socketCounts2 = socketCounts;
                                                totals2 = totals;
                                            } else {
                                                it2 = it;
                                                if (rx >= e.lastRx || tx < e.lastTx) {
                                                    e.wanTx = 0L;
                                                    e.wanRx = 0L;
                                                    e.lanTx = 0L;
                                                    e.lanRx = 0L;
                                                    attribute(e, rx, tx, lanC, wanC);
                                                    e.lastRx = rx;
                                                    e.lastTx = tx;
                                                    changed = true;
                                                    ctx = ctx2;
                                                    out2 = out;
                                                    now2 = now;
                                                    socketCounts2 = socketCounts;
                                                    totals2 = totals;
                                                    it = it2;
                                                } else {
                                                    long dRx = rx - e.lastRx;
                                                    long dTx = tx - e.lastTx;
                                                    if (dRx > 0 || dTx > 0) {
                                                        attribute(e, dRx, dTx, lanC, wanC);
                                                        e.lastRx = rx;
                                                        e.lastTx = tx;
                                                        changed = true;
                                                    } else if (lanC + wanC > 0) {
                                                        int cls = lanC >= wanC ? 0 : 1;
                                                        it2 = it2;
                                                        if (e.lastClass != cls) {
                                                            e.lastClass = cls;
                                                            changed = true;
                                                        }
                                                    } else {
                                                        it2 = it2;
                                                    }
                                                    ctx = ctx2;
                                                    out2 = out;
                                                    now2 = now;
                                                    socketCounts2 = socketCounts;
                                                    totals2 = totals;
                                                    it = it2;
                                                }
                                            }
                                        }
                                    } catch (Throwable th3) {
                                        outerTh = th3;
                                    }
                                }
                            } else {
                                now = now2;
                            }
                        }
                        ctx = ctx2;
                        out2 = out;
                        now2 = now;
                        socketCounts2 = socketCounts2;
                        totals2 = totals2;
                        it = it;
                    }
                    status = 1;
                    if (changed) {
                        dirty = true;
                    }
                    long mono2 = SystemClock.elapsedRealtime();
                    if (dirty && (lastSaveAt == 0 || mono2 - lastSaveAt >= SAVE_INTERVAL_MS)) {
                        saveLocked();
                    }
                    return;
                } catch (Throwable th4) {
                    outerTh = th4;
                }
            } catch (Throwable th5) {
                outerTh = th5;
            }
        }
    }

    private static void attribute(Entry e, long rx, long tx, int lanC, int wanC) {
        long rx2 = rx < 0 ? 0L : rx;
        long tx2 = tx < 0 ? 0L : tx;
        if (lanC > 0 && wanC <= 0) {
            e.lanRx += rx2;
            e.lanTx += tx2;
            e.lastClass = 0;
            return;
        }
        if (wanC > 0 && lanC <= 0) {
            e.wanRx += rx2;
            e.wanTx += tx2;
            e.lastClass = 1;
            return;
        }
        if (lanC > 0 && wanC > 0) {
            long total = ((long) lanC) + ((long) wanC);
            long lrx = (((long) lanC) * rx2) / total;
            long ltx = (((long) lanC) * tx2) / total;
            e.lanRx += lrx;
            e.lanTx += ltx;
            e.wanRx += rx2 - lrx;
            e.wanTx += tx2 - ltx;
            e.lastClass = lanC >= wanC ? 0 : 1;
            return;
        }
        if (e.lastClass == 0) {
            e.lanRx += rx2;
            e.lanTx += tx2;
        } else {
            e.wanRx += rx2;
            e.wanTx += tx2;
        }
    }

    private static Map<Integer, int[]> parseSockets(String output) {
        Map<Integer, int[]> counts = new HashMap<>();
        boolean ipv6 = false;
        int start = 0;
        int len = output.length();
        while (start <= len) {
            int nl = output.indexOf(10, start);
            int end = nl < 0 ? len : nl;
            String line = output.substring(start, end).trim();
            start = nl < 0 ? len + 1 : nl + 1;
            if (!line.isEmpty()) {
                if (line.charAt(0) == '@') {
                    ipv6 = line.indexOf(54) >= 0;
                } else if (!line.startsWith("sl")) {
                    String[] p = line.split("\\s+");
                    if (p.length >= 8) {
                        int uid = Integer.parseInt(p[7]);
                        int cls = TrafficClassifier.classifyProcNetRemote(p[2], ipv6);
                        if (cls != -1) {
                            int[] c = counts.get(Integer.valueOf(uid));
                            if (c == null) {
                                c = new int[2];
                                counts.put(Integer.valueOf(uid), c);
                            }
                            c[cls] = c[cls] + 1;
                        }
                    }
                }
            }
        }
        return counts;
    }

    private static File storeFile(Context ctx) {
        return new File(ctx.getFilesDir(), FILE_NAME);
    }

    private static String currentBootIdentity(Context ctx) {
        int count;
        try {
            Class<?> sg = Class.forName("android.provider.Settings$Global");
            Method getInt = sg.getMethod("getInt", ContentResolver.class, String.class, Integer.TYPE);
            Object value = getInt.invoke(null, ctx.getContentResolver(), "boot_count", -1);
            if ((value instanceof Integer) && (count = ((Integer) value).intValue()) >= 0) {
                return "bc:" + count;
            }
        } catch (Throwable th) {
        }
        long base = System.currentTimeMillis() - SystemClock.elapsedRealtime();
        return "tb:" + base;
    }

    private static boolean sameBoot(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        if (a.equals(b)) {
            return true;
        }
        if (a.startsWith("tb:") && b.startsWith("tb:")) {
            try {
                long x = Long.parseLong(a.substring(3));
                long y = Long.parseLong(b.substring(3));
                return Math.abs(x - y) <= 900000;
            } catch (Throwable th) {
            }
        }
        return false;
    }

    private static void ensureLoadedLocked() {
        loaded = true;
        ENTRIES.clear();
        if (appContext == null) {
            return;
        }
        File f = storeFile(appContext);
        if (f.exists()) {
            String currentBoot = currentBootIdentity(appContext);
            BufferedReader br = null;
            try {
                try {
                    br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
                    String header = br.readLine();
                    if (header != null && header.startsWith("#key ")) {
                        String storedBoot = header.substring(5).trim();
                        if (!sameBoot(storedBoot, currentBoot)) {
                            try {
                                br.close();
                                return;
                            } catch (Throwable th) {
                                return;
                            }
                        }
                        while (true) {
                            String line = br.readLine();
                            if (line == null) {
                                br.close();
                                return;
                            }
                            String line2 = line.trim();
                            if (!line2.isEmpty() && line2.charAt(0) != '#') {
                                String[] p = line2.split("\\s+");
                                if (p.length >= 7) {
                                    try {
                                        int uid = Integer.parseInt(p[0]);
                                        Entry e = new Entry();
                                        e.lanRx = Long.parseLong(p[1]);
                                        e.lanTx = Long.parseLong(p[2]);
                                        e.wanRx = Long.parseLong(p[3]);
                                        e.wanTx = Long.parseLong(p[4]);
                                        e.lastRx = Long.parseLong(p[5]);
                                        e.lastTx = Long.parseLong(p[6]);
                                        e.lastClass = p.length >= 8 ? Integer.parseInt(p[7]) : 1;
                                        e.hasLast = true;
                                        ENTRIES.put(Integer.valueOf(uid), e);
                                    } catch (Throwable th2) {
                                    }
                                }
                            }
                        }
                    }
                    try {
                        br.close();
                    } catch (Throwable th3) {
                    }
                } catch (Throwable th4) {
                }
            } catch (Throwable th5) {
                try {
                    ENTRIES.clear();
                    if (br != null) {
                        br.close();
                    }
                } catch (Throwable th6) {
                    if (br != null) {
                        try {
                            br.close();
                        } catch (Throwable th7) {
                        }
                    }
                }
            }
        }
    }

    private static void saveLocked() {
        if (appContext == null) {
            return;
        }
        File f = storeFile(appContext);
        File tmp = new File(appContext.getFilesDir(), "usage_split.txt.tmp");
        OutputStreamWriter w = null;
        try {
            OutputStreamWriter w2 = new OutputStreamWriter(new FileOutputStream(tmp), "UTF-8");
            w2.write("#key " + currentBootIdentity(appContext) + "\n");
            Set<Integer> keys = new HashSet<>(ENTRIES.keySet());
            for (Integer uid : keys) {
                Entry e = ENTRIES.get(uid);
                if (e != null) {
                    w2.write(uid + " " + e.lanRx + " " + e.lanTx + " " + e.wanRx + " " + e.wanTx + " " + e.lastRx + " " + e.lastTx + " " + e.lastClass + "\n");
                }
            }
            w2.flush();
            w2.close();
            w = null;
            if (f.exists()) {
                FileInputStream in = null;
                FileOutputStream out = null;
                try {
                    in = new FileInputStream(tmp);
                    out = new FileOutputStream(f, false);
                    byte[] buf = new byte[4096];
                    while (true) {
                        int n = in.read(buf);
                        if (n <= 0) {
                            break;
                        } else {
                            out.write(buf, 0, n);
                        }
                    }
                    out.flush();
                    try {
                        in.close();
                    } catch (Throwable th) {
                    }
                    try {
                        out.close();
                    } catch (Throwable th2) {
                    }
                    tmp.delete();
                } catch (Throwable th3) {
                    if (in != null) {
                        try {
                            in.close();
                        } catch (Throwable th4) {
                        }
                    }
                    if (out == null) {
                        throw th3;
                    }
                    try {
                        out.close();
                        throw th3;
                    } catch (Throwable th5) {
                        throw th3;
                    }
                }
            } else {
                tmp.renameTo(f);
            }
            dirty = false;
            lastSaveAt = SystemClock.elapsedRealtime();
        } catch (Throwable th6) {
            if (w != null) {
                try {
                    w.close();
                } catch (Throwable th7) {
                }
            }
        }
    }
}
