package com.tv.overlay;

import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.Build;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* JADX INFO: loaded from: classes.dex */
public final class RootMemProbe {
    private static final int PAGE = 4096;
    private static final Pattern P_MODE = Pattern.compile("(?<![A-Za-z0-9_])(SDR|sdr|HDR10\\+|HDR10|hdr10\\+|hdr10|HLG|hlg|HDR|hdr|DV|DOVI|Dolby\\s*Vision|DolbyVision)(?![A-Za-z0-9_])");
    private static final Pattern P_CODEC = Pattern.compile("(?<![A-Za-z0-9_])(HEVC|H265|H\\.265|H264|H\\.264|AVC|AV1|VP9|MPEG4|VP8)(?![A-Za-z0-9_])", 2);
    private static final Pattern P_RES = Pattern.compile("(\\d{3,5})\\s*[xX]\\s*(\\d{3,5})");
    private static final Pattern P_FPS = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(?:fps|FPS)");
    private static final Pattern P_YUV = Pattern.compile("(?<![A-Za-z0-9_])(yuv[A-Za-z0-9_]{2,20}|nv12|nv21|nv16|nv61|p010le|p016le)(?![A-Za-z0-9_])", 2);
    private static final HashMap<String, long[]> LOCAL_CACHE = new HashMap<>();

    private static final class Ctx {
        String bit;
        long bitrateBps;
        String codec;
        String fps;
        String mode;
        long off;
        String pix;
        String res;
        int score;

        private Ctx() {
            this.bitrateBps = -1L;
        }
    }

    private static final class FmtCand {
        long addr;
        boolean audio;
        int bitrate;
        float fps;
        int height;
        int refs;
        int width;

        private FmtCand() {
        }
    }

    private static final class FmtGroup {
        boolean audio;
        int bitrate;
        int count;
        float fps;
        int height;
        long maxAddr;
        int refs;
        int width;

        private FmtGroup() {
        }
    }

    private RootMemProbe() {
    }

    public static void main(String[] args) {
        try {
            if (args != null && args.length > 0 && "--watch".equals(args[0])) {
                if (args.length < 2) {
                    System.out.println("usage: --watch <package> [intervalMs] [--stdin]");
                    return;
                }
                String pkg = args[1];
                long intervalMs = 1500;
                boolean stdinWatch = false;
                for (int i = 2; i < args.length; i++) {
                    if ("--stdin".equals(args[i])) {
                        stdinWatch = true;
                    } else {
                        try {
                            intervalMs = Math.max(500L, Long.parseLong(args[i]));
                        } catch (Throwable ignored) {
                        }
                    }
                }
                if (stdinWatch) {
                    startStdinWatchdog();
                }
                watchLoop(pkg, intervalMs);
                return;
            }
            String pkg2 = null;
            int pid = 0;
            if (args != null && args.length > 0) {
                String a = args[0];
                if ("--once".equals(a) && args.length > 1) {
                    pkg2 = args[1];
                } else if (a.matches("\\d+")) {
                    pid = Integer.parseInt(a);
                } else {
                    pkg2 = a;
                }
            }
            if (pid <= 0 && pkg2 != null) {
                pid = findPid(pkg2);
            }
            if (pid <= 0) {
                System.out.println("state=nopid");
                return;
            }
            System.out.println(scanPid(pid));
        } catch (Throwable t) {
            System.out.println("state=error msg=" + sanitize(String.valueOf(t)));
        }
    }


    private static void startStdinWatchdog() {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    while (System.in.read() != -1) {
                        // ignore
                    }
                } catch (Throwable ignored) {
                }
                Runtime.getRuntime().halt(0);
            }
        }, "tvto-root-stdin");
        t.setDaemon(true);
        t.start();
    }

    private static void watchLoop(String pkg, long intervalMs) {
        while (true) {
            long t0 = System.currentTimeMillis();
            try {
                int pid = findPid(pkg);
                if (pid <= 0) {
                    emit("state=nopid");
                } else {
                    emit(scanPid(pid));
                }
            } catch (Throwable t) {
                emit("state=error msg=" + sanitize(String.valueOf(t)));
            }
            long cost = System.currentTimeMillis() - t0;
            long sleep = intervalMs - cost;
            if (sleep > 0) {
                try {
                    Thread.sleep(sleep);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private static void emit(String line) {
        synchronized (System.out) {
            System.out.println(line);
            System.out.flush();
        }
    }

    private static String scanPid(int pid) throws IOException {
        long t0 = System.currentTimeMillis();
        List<long[]> regions = new ArrayList<long[]>();
        BufferedReader br = new BufferedReader(new FileReader("/proc/" + pid + "/maps"));
        String line;
        try {
            while ((line = br.readLine()) != null) {
                if (!line.contains("dalvik-main space")) continue;
                String[] p = line.split("\\s+");
                if (p.length == 0) continue;
                String[] rng = p[0].split("-");
                if (rng.length != 2) continue;
                regions.add(new long[]{Long.parseLong(rng[0], 16), Long.parseLong(rng[1], 16)});
            }
        } finally {
            try {
                br.close();
            } catch (Throwable ignored) {
            }
        }
        if (regions.isEmpty()) return "state=empty reason=no_heap scanMs=" + (System.currentTimeMillis() - t0);

        List<Ctx> bitCtxs = new ArrayList<Ctx>();
        List<Ctx> pixCtxs = new ArrayList<Ctx>();
        List<Ctx> yuvCtxs = new ArrayList<Ctx>();
        List<FmtCand> fmtCands = new ArrayList<FmtCand>();
        HashSet<Long> fmtSeen = new HashSet<Long>();
        long[] scanStats = new long[4]; // [0]=present bytes read, [1]=run count, [2]=format scan bytes, [3]=present pages
        RandomAccessFile pm = new RandomAccessFile("/proc/" + pid + "/pagemap", "r");
        byte[] pbuf = new byte[64 * 8];
        RandomAccessFile mem = new RandomAccessFile("/proc/" + pid + "/mem", "r");
        List<long[]> presentRuns = new ArrayList<long[]>();
        try {
            for (long[] r : regions) {
                long pstart = r[0] & ~4095L;
                long pend = (r[1] + 4095L) & ~4095L;
                long npages = (pend - pstart) / PAGE;
                long runStart = -1L;
                for (long bpage = 0; bpage < npages; bpage += 64) {
                    int batch = (int) Math.min(64, npages - bpage);
                    long entAddr = (pstart / PAGE + bpage) * 8L;
                    int wantBytes = batch * 8;
                    int got = 0;
                    try {
                        pm.seek(entAddr);
                        while (got < wantBytes) {
                            int rr = pm.read(pbuf, got, wantBytes - got);
                            if (rr <= 0) break;
                            got += rr;
                        }
                    } catch (Throwable t) {
                        break;
                    }
                    if (got <= 0) break;
                    int entries = got / 8;
                    for (int i = 0; i < entries; i++) {
                        long ent = getLongLE(pbuf, i * 8);
                        long pageAddr = pstart + (bpage + i) * PAGE;
                        boolean present = (ent & (1L << 63)) != 0;
                        if (present) {
                            scanStats[3]++;
                            if (runStart < 0) runStart = pageAddr;
                        } else if (runStart >= 0) {
                            scanRun(mem, runStart, pageAddr, bitCtxs, pixCtxs, yuvCtxs, fmtCands, fmtSeen, scanStats);
                            presentRuns.add(new long[]{runStart, pageAddr});
                            runStart = -1L;
                        }
                    }
                }
                if (runStart >= 0) {
                    scanRun(mem, runStart, pend, bitCtxs, pixCtxs, yuvCtxs, fmtCands, fmtSeen, scanStats);
                    presentRuns.add(new long[]{runStart, pend});
                }
            }
        } finally {
            try {
                mem.close();
            } catch (Throwable ignored) {
            }
            try {
                pm.close();
            } catch (Throwable ignored) {
            }
        }

        Ctx bestBit = null;
        for (Ctx c : bitCtxs) {
            int s = 0;
            if (c.codec != null) s += 6;
            if (c.fps != null) s += 4;
            if (c.res != null) s += 2;
            if (c.mode != null) s += 2;
            if (c.bitrateBps > 0L) s += 1;
            c.score = s;
            // 任意应用内存里都可能出现 "100 Mbps" 之类文本；必须有足够强的媒体元数据上下文才算真实码率
            if (s < 10) continue;
            if (bestBit == null || c.score > bestBit.score
                    || (c.score == bestBit.score && c.off > bestBit.off)) {
                bestBit = c;
            }
        }
        // 同一部片源的隐藏面板文本与 VideoStream 元数据块在堆里位置相近；
        // 旧片源残留的字符串通常远在其他区域，用与当前视频码率块的地址距离排除。
        long bitOff = bestBit != null ? bestBit.off : -1L;
        Ctx bestMeta = null;
        Ctx bestPix = null;
        if (bestBit != null) {
            for (Ctx c : yuvCtxs) {
                int s = 0;
                if (c.mode != null) s += 4;
                if (c.codec != null) s += 6;
                if (c.fps != null) s += 2;
                if (bitDepthFromPixelFormat(c.pix) > 8) s += 1;
                if (bitOff > 0L) s += proximityScore(c.off, bitOff);
                c.score = s;
                if (bestMeta == null || c.score > bestMeta.score
                        || (c.score == bestMeta.score && c.off < bestMeta.off)) {
                    bestMeta = c;
                }
            }
            long metaOff = bestMeta != null ? bestMeta.off : bitOff;
            for (Ctx c : pixCtxs) {
                int s = (c.pix != null ? 8 : 0);
                if (bitDepthFromPixelFormat(c.pix) > 8) s += 2;
                if (metaOff > 0L) s += proximityScore(c.off, metaOff);
                c.score = s;
                if (bestPix == null || c.score > bestPix.score
                        || (c.score == bestPix.score && c.off < bestPix.off)) {
                    bestPix = c;
                }
            }
        }

        // 本地播放兜底：从进程打开的 fd 找到正在播放的本地视频文件，按 文件大小/时长 求整体码率。
        long localBps = findLocalBitrate(pid);
        // 当前应用真实接收字节数：Android 15 对其它 uid 隐藏 TrafficStats，改由 root 读 dumpsys netstats。
        long rxBytes = readAppRxBytes(pid);

        // v1.13：Media3/ExoPlayer Format 直读。很多应用（如红果短剧）播放已缓存/预加载的流，
        // 网络字节不增长，但播放器进程内存里有当前轨道 Format（bitrate/width/height/fps）。
        // 结构匹配不依赖固定类地址；按分辨率+帧率+码率聚合，并保留对象地址供上层选择当前轨道。
        List<FmtGroup> fmtGroups = aggregateFormats(fmtCands);
        if (needsRefSelection(fmtGroups)) {
            countFormatRefs(pid, fmtCands, presentRuns);
            fmtGroups = aggregateFormats(fmtCands);
        }
        FmtGroup bestFmt = pickFmtGroup(fmtGroups, 0, 0, false);
        FmtGroup bestAudio = pickFmtGroup(fmtGroups, 0, 0, true);

        // v1.13：没有可信码率时不再输出堆里的旧 fps/位深/像素格式残留，避免把上一部片源当成当前画面。
        if (bestBit == null && localBps <= 0L && bestFmt == null) {
            return "state=empty trafficRxBytes=" + rxBytes + " scanMs=" + (System.currentTimeMillis() - t0);
        }

        String pix = firstNonNull(
                bestMeta != null ? bestMeta.pix : null,
                bestPix != null ? bestPix.pix : null);
        String fps = firstNonNull(
                bestBit != null ? bestBit.fps : null,
                bestMeta != null ? bestMeta.fps : null);
        if (fps == null && bestFmt != null) fps = trimFloat(bestFmt.fps);
        long videoBps = bestFmt != null ? bestFmt.bitrate : (bestBit != null ? bestBit.bitrateBps : -1L);
        long audioBps = -1L;
        Ctx totalCtx = null;
        if (bestAudio != null) {
            audioBps = bestAudio.bitrate;
        } else if (bestBit != null) {
            totalCtx = pickTotal(bitCtxs, bestBit);
            audioBps = pickAudio(bitCtxs, bestBit, totalCtx);
        }
        long bps;
        if (bestBit != null) {
            bps = totalCtx != null ? totalCtx.bitrateBps : bestBit.bitrateBps;
        } else if (videoBps > 0L) {
            bps = videoBps + Math.max(0L, audioBps);
        } else {
            bps = -1L;
        }
        int bitDepth = bitDepthFromPixelFormat(pix);
        StringBuilder sb = new StringBuilder();
        sb.append("state=ok");
        sb.append(" fps=").append(safe(fps));
        sb.append(" bitrateBps=").append(bps);
        sb.append(" videoBitrateBps=").append(videoBps);
        sb.append(" audioBitrateBps=").append(audioBps);
        sb.append(" localBitrateBps=").append(localBps);
        sb.append(" trafficRxBytes=").append(rxBytes);
        sb.append(" bitDepth=").append(bitDepth);
        sb.append(" pix=").append(safe(pix));
        sb.append(" scanMs=").append(System.currentTimeMillis() - t0);
        return sb.toString();
    }

    private static boolean needsRefSelection(List<FmtGroup> groups) {
        if (groups == null || groups.isEmpty()) {
            return false;
        }
        int video = 0;
        int audio = 0;
        for (FmtGroup g : groups) {
            if (g.audio) {
                audio++;
            } else {
                video++;
            }
        }
        return video > 1 || audio > 1;
    }

    private static void countFormatRefs(int pid, List<FmtCand> cands, List<long[]> runs) {
        Iterator<long[]> it;
        int CHUNK;
        if (cands == null || cands.isEmpty() || runs == null) {
            return;
        }
        if (runs.isEmpty()) {
            return;
        }
        int nc = cands.size();
        int cap = 16;
        while (cap < nc * 4) {
            cap <<= 1;
        }
        int mask = cap - 1;
        int[] keys = new int[cap];
        int[] slots = new int[cap];
        FmtCand[] arr = new FmtCand[nc];
        for (int j = 0; j < nc; j++) {
            FmtCand c = cands.get(j);
            arr[j] = c;
            int v = (int) c.addr;
            int h = ((-1640531535) * v) & mask;
            while (keys[h] != 0 && keys[h] != v) {
                h = (h + 1) & mask;
            }
            keys[h] = v;
            slots[h] = j;
        }
        int CHUNK2 = 262144;
        byte[] buf = new byte[262144];
        RandomAccessFile mem = null;
        try {
            try {
                try {
                    mem = new RandomAccessFile("/proc/" + pid + "/mem", "r");
                    Iterator<long[]> it2 = runs.iterator();
                    while (it2.hasNext()) {
                        long[] r = it2.next();
                        long pos = r[0];
                        long end = r[1];
                        while (true) {
                            if (pos >= end) {
                                it = it2;
                                CHUNK = CHUNK2;
                                break;
                            }
                            CHUNK = CHUNK2;
                            it = it2;
                            try {
                                int want = (int) Math.min(262144L, end - pos);
                                mem.seek(pos);
                                int n = 0;
                                while (n < want) {
                                    try {
                                        int got = mem.read(buf, n, want - n);
                                        if (got <= 0) {
                                            break;
                                        } else {
                                            n += got;
                                        }
                                    } catch (Throwable th) {
                                    }
                                }
                                if (n <= 0) {
                                    break;
                                }
                                int i = 0;
                                while (i + 4 <= n) {
                                    int i2 = buf[i] & 255;
                                    int n2 = n;
                                    int n3 = buf[i + 1];
                                    int v2 = ((n3 & 255) << 8) | i2 | ((buf[i + 2] & 255) << 16) | ((buf[i + 3] & 255) << 24);
                                    int h2 = (v2 * (-1640531535)) & mask;
                                    while (true) {
                                        int k = keys[h2];
                                        if (k == 0) {
                                            break;
                                        }
                                        if (k == v2) {
                                            try {
                                                arr[slots[h2]].refs++;
                                                break;
                                            } catch (Throwable th2) {
                                            }
                                        } else {
                                            h2 = (h2 + 1) & mask;
                                            v2 = v2;
                                        }
                                    }
                                    i += 4;
                                    n = n2;
                                    nc = nc;
                                }
                                pos += (long) want;
                                CHUNK2 = CHUNK;
                                it2 = it;
                            } catch (Throwable th3) {
                            }
                            if (mem != null) {
                                mem.close();
                            }
                            return;
                        }
                        CHUNK2 = CHUNK;
                        it2 = it;
                        nc = nc;
                    }
                    mem.close();
                } catch (Throwable th4) {
                }
            } catch (Throwable th5) {
            }
        } catch (Throwable th6) {
        }
    }

    private static List<FmtGroup> aggregateFormats(List<FmtCand> cands) {
        HashMap<String, FmtGroup> map = new HashMap<>();
        for (FmtCand c : cands) {
            String key = (c.audio ? "a:" : "v:") + c.width + "x" + c.height + "@" + Math.round(c.fps * 10.0f) + ":" + c.bitrate;
            FmtGroup g = map.get(key);
            if (g == null) {
                g = new FmtGroup();
                g.bitrate = c.bitrate;
                g.width = c.width;
                g.height = c.height;
                g.fps = c.fps;
                g.count = 0;
                g.maxAddr = 0L;
                g.refs = 0;
                g.audio = c.audio;
                map.put(key, g);
            }
            g.count++;
            g.refs += c.refs;
            if (c.addr > g.maxAddr) {
                g.maxAddr = c.addr;
            }
        }
        List<FmtGroup> out = new ArrayList<>(map.values());
        Collections.sort(out, new Comparator<FmtGroup>() { // from class: com.tv.overlay.RootMemProbe.2
            @Override // java.util.Comparator
            public int compare(FmtGroup a, FmtGroup b) {
                if (a.audio != b.audio) {
                    return a.audio ? 1 : -1;
                }
                if (a.refs != b.refs) {
                    return a.refs > b.refs ? -1 : 1;
                }
                if (a.maxAddr != b.maxAddr) {
                    return a.maxAddr > b.maxAddr ? -1 : 1;
                }
                if (a.width != b.width) {
                    return a.width > b.width ? -1 : 1;
                }
                if (a.bitrate > b.bitrate) {
                    return -1;
                }
                return a.bitrate < b.bitrate ? 1 : 0;
            }
        });
        return out;
    }

    private static FmtGroup pickFmtGroup(List<FmtGroup> groups, int wantW, int wantH, boolean audio) {
        if (groups == null || groups.isEmpty()) {
            return null;
        }
        FmtGroup best = null;
        FmtGroup bestRes = null;
        for (FmtGroup g : groups) {
            if (g.audio == audio) {
                if (best == null || betterFmt(g, best)) {
                    best = g;
                }
                if (wantW > 0 && wantH > 0 && ((g.width == wantW && g.height == wantH) || (g.width == wantH && g.height == wantW))) {
                    if (bestRes == null || betterFmt(g, bestRes)) {
                        bestRes = g;
                    }
                }
            }
        }
        return bestRes != null ? bestRes : best;
    }

    private static boolean betterFmt(FmtGroup a, FmtGroup b) {
        if (b == null) {
            return true;
        }
        if (a.refs != b.refs) {
            return a.refs > b.refs;
        }
        if (a.maxAddr != b.maxAddr) {
            return a.maxAddr > b.maxAddr;
        }
        return a.bitrate > b.bitrate;
    }

    private static String trimFloat(float v) {
        return Math.abs(v - ((float) Math.round(v))) < 0.05f ? String.valueOf(Math.round(v)) : String.format(Locale.US, "%.2f", Float.valueOf(v));
    }

    private static long readAppRxBytes(int pid) {
        if (pid <= 0) {
            return -1L;
        }
        int uid = -1;
        try {
            BufferedReader r = new BufferedReader(new FileReader("/proc/" + pid + "/status"));
            while (true) {
                try {
                    String line = r.readLine();
                    if (line == null) {
                        break;
                    }
                    if (line.startsWith("Uid:")) {
                        String[] parts = line.substring(4).trim().split("\\s+");
                        if (parts.length <= 0) {
                            break;
                        }
                        uid = parseIntSafe(parts[0], -1);
                        break;
                    }
                } catch (Throwable th) {
                    r.close();
                    throw th;
                }
            }
            r.close();
            if (uid < 0) {
                return -1L;
            }
            Process p = new ProcessBuilder("/system/bin/dumpsys", "netstats").redirectErrorStream(true).start();
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()), 8192);
            long rx = -1;
            String target = String.valueOf(uid);
            boolean inMap = false;
            while (true) {
                try {
                    String line2 = br.readLine();
                    if (line2 == null) {
                        break;
                    }
                    String t = line2.trim();
                    if (!inMap) {
                        if (t.equals("mAppUidStatsMap:")) {
                            inMap = true;
                        }
                    } else if (t.length() != 0 && !t.startsWith("uid ") && !t.startsWith("m")) {
                        String[] parts2 = t.split("\\s+");
                        if (parts2.length >= 2 && target.equals(parts2[0])) {
                            rx = parseLongSafe(parts2[1], -1L);
                            break;
                        }
                        if (parts2.length < 2 || parseIntSafe(parts2[0], -1) < 0) {
                            break;
                        }
                    }
                } catch (Throwable th2) {
                    br.close();
                    try {
                        p.waitFor();
                        throw th2;
                    } catch (Throwable th3) {
                        throw th2;
                    }
                }
            }
            br.close();
            try {
                p.waitFor();
            } catch (Throwable th4) {
            }
            return rx;
        } catch (Throwable th5) {
            return -1L;
        }
    }

    private static int parseIntSafe(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (Throwable th) {
            return def;
        }
    }

    private static long parseLongSafe(String s, long def) {
        try {
            return Long.parseLong(s);
        } catch (Throwable th) {
            return def;
        }
    }

    private static long findLocalBitrate(int pid) {
        if (pid <= 0) {
            return -1L;
        }
        try {
            File[] fds = new File("/proc/" + pid + "/fd").listFiles();
            if (fds != null && fds.length != 0) {
                HashSet<String> seen = new HashSet<>();
                double bestSize = 0.0d;
                File best = null;
                for (File fd : fds) {
                    try {
                        String path = fd.getCanonicalPath();
                        if (path != null && path.length() != 0 && seen.add(path) && !path.endsWith(" (deleted)") && !path.startsWith("/proc/") && !path.startsWith("/system/") && !path.startsWith("/apex/") && !path.startsWith("/data/app/") && !path.startsWith("/product/")) {
                            String lower = path.toLowerCase(Locale.US);
                            boolean media = lower.endsWith(".mp4") || lower.endsWith(".m4v") || lower.endsWith(".mov") || lower.endsWith(".mkv") || lower.endsWith(".webm") || lower.endsWith(".3gp") || lower.endsWith(".ts") || lower.endsWith(".m2ts") || lower.endsWith(".flv");
                            if (media) {
                                File f = new File(path);
                                if (f.isFile() && f.length() >= 1048576 && f.length() > bestSize) {
                                    bestSize = f.length();
                                    best = f;
                                }
                            }
                        }
                    } catch (Throwable th) {
                    }
                }
                if (best == null) {
                    return -1L;
                }
                return fileOverallBitrate(best);
            }
            return -1L;
        } catch (Throwable th2) {
            return -1L;
        }
    }

    private static long fileOverallBitrate(File f) {
        try {
            long size = f.length();
            long mtime = f.lastModified();
            String key = f.getAbsolutePath();
            long[] cached = LOCAL_CACHE.get(key);
            if (cached != null && cached[0] == size && cached[1] == mtime) {
                return cached[2];
            }
            if (Build.VERSION.SDK_INT < 16) {
                return -1L;
            }
            long durationUs = Api16.durationUs(f);
            if (durationUs <= 500000) {
                return -1L;
            }
            double d = size;
            Double.isNaN(d);
            double d2 = durationUs;
            Double.isNaN(d2);
            long bps = Math.round(((d * 8.0d) * 1000000.0d) / d2);
            if (bps >= 30000 && bps <= 500000000) {
                long[] val = {size, mtime, bps};
                if (LOCAL_CACHE.size() > 32) {
                    LOCAL_CACHE.clear();
                }
                LOCAL_CACHE.put(key, val);
                return bps;
            }
            return -1L;
        } catch (Throwable th) {
            return -1L;
        }
    }

    private static int proximityScore(long a, long b) {
        long d = a > b ? a - b : b - a;
        if (d < 65536) {
            return 6;
        }
        if (d < 524288) {
            return 4;
        }
        if (d < 2097152) {
            return 2;
        }
        return d > 4194304 ? -4 : 0;
    }

    private static String firstNonNull(String a, String b, String c) {
        if (a != null) {
            return a;
        }
        return b != null ? b : c;
    }

    private static String firstNonNull(String a, String b) {
        return a != null ? a : b;
    }

    private static String normalizeMode(String s) {
        if (s == null) {
            return null;
        }
        String u = s.toUpperCase(Locale.US).replace(" ", "");
        if ("DV".equals(u) || "DOVI".equals(u) || "DOLBYVISION".equals(u)) {
            return "DV";
        }
        if ("HDR10+".equals(u) || "HDR10PLUS".equals(u)) {
            return "HDR10+";
        }
        if (!"HDR10".equals(u) && !"HDR".equals(u) && !"HLG".equals(u) && !"SDR".equals(u)) {
            return null;
        }
        return u;
    }

    static int bitDepthFromPixelFormat(String pix) {
        if (pix == null) {
            return 0;
        }
        String p = pix.toLowerCase(Locale.US);
        if (p.contains("p016") || p.contains("16le") || p.contains("16be")) {
            return 16;
        }
        if (p.contains("p012") || p.contains("p12le") || p.contains("p12be") || p.contains("12le") || p.contains("12be")) {
            return 12;
        }
        if (p.contains("p010") || p.contains("p10le") || p.contains("p10be") || p.contains("10le") || p.contains("10be")) {
            return 10;
        }
        if (!p.startsWith("yuv") && !p.startsWith("nv") && !p.startsWith("p0") && !p.startsWith("ayuv") && !p.startsWith("y_cbcr") && !p.startsWith("ycbcr") && !p.contains("ubwc")) {
            return 0;
        }
        return 8;
    }

    private static String safe(String v) {
        if (v == null || v.length() == 0) {
            return "-";
        }
        return sanitize(v);
    }

    private static String sanitize(String s) {
        if (s == null) {
            return "-";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length() && sb.length() < 240; i++) {
            char c = s.charAt(i);
            if (c > ' ' && c < 127 && c != '=') {
                sb.append(c);
            } else if (c == ' ' || c == '=') {
                sb.append('_');
            }
        }
        int i2 = sb.length();
        return i2 == 0 ? "-" : sb.toString();
    }

    private static int findPid(String pkg) {
        if (pkg == null || pkg.length() == 0) {
            return 0;
        }
        try {
            Process p = new ProcessBuilder("pidof", pkg).redirectErrorStream(true).start();
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            int pid = 0;
            while (true) {
                String line = br.readLine();
                if (line == null) {
                    break;
                }
                String t = line.trim();
                if (t.length() != 0) {
                    String[] parts = t.split("\\s+");
                    for (String part : parts) {
                        if (part.matches("\\d+")) {
                            pid = Integer.parseInt(part);
                            break;
                        }
                    }
                    if (pid > 0) {
                        break;
                    }
                }
            }
            try {
                p.destroy();
            } catch (Throwable th) {
            }
            if (pid > 0) {
                return pid;
            }
        } catch (Throwable th2) {
        }
        try {
            File proc = new File("/proc");
            File[] children = proc.listFiles();
            if (children == null) {
                return 0;
            }
            for (File f : children) {
                String n = f.getName();
                if (n.matches("\\d+")) {
                    try {
                        byte[] data = new byte[256];
                        FileInputStream fis = new FileInputStream("/proc/" + n + "/cmdline");
                        try {
                            int len = fis.read(data);
                            try {
                                fis.close();
                            } catch (Throwable th3) {
                            }
                            if (len <= 0) {
                                continue;
                            } else {
                                int end = 0;
                                while (end < len && data[end] != 0) {
                                    end++;
                                }
                                String cmd = new String(data, 0, end, Charset.forName("ISO-8859-1"));
                                if (pkg.equals(cmd)) {
                                    return Integer.parseInt(n);
                                }
                            }
                        } catch (Throwable th4) {
                            try {
                                fis.close();
                            } catch (Throwable th5) {
                            }
                            throw th4;
                        }
                    } catch (Throwable th6) {
                    }
                }
            }
        } catch (Throwable th7) {
        }
        return 0;
    }

    private static void scanRun(RandomAccessFile mem, long start, long end, List<Ctx> bitCtxs, List<Ctx> pixCtxs, List<Ctx> yuvCtxs, List<FmtCand> fmtCands, HashSet<Long> fmtSeen, long[] scanStats) throws IOException {
        byte[] buf = new byte[262400];
        scanStats[1] = scanStats[1] + 1;
        long pos = start;
        while (pos < end) {
            int want = (int) Math.min(262144L, end - pos);
            int readLen = (int) Math.min(buf.length, end - pos);
            mem.seek(pos);
            int n = 0;
            while (n < readLen) {
                int got = mem.read(buf, n, readLen - n);
                if (got <= 0) {
                    break;
                } else {
                    n += got;
                }
            }
            if (n > 0) {
                scanStats[0] = scanStats[0] + ((long) n);
                int scanLen = Math.min(n, want);
                if (containsMbps(buf, scanLen)) {
                    String s = new String(buf, 0, scanLen, Charset.forName("ISO-8859-1"));
                    scanChunk(s, pos, bitCtxs, pixCtxs, yuvCtxs);
                }
                scanFormatObjects(buf, n, pos, fmtCands, fmtSeen);
                pos += (long) want;
            } else {
                return;
            }
        }
    }

    private static boolean containsMbps(byte[] b, int n) {
        int m = n - 3;
        for (int i = 0; i < m; i++) {
            if ((b[i] == 77 || b[i] == 75) && b[i + 1] == 98 && b[i + 2] == 112 && b[i + 3] == 115) {
                return true;
            }
        }
        return false;
    }

    private static long getLongLE(byte[] b, int o) {
        return (((long) b[o]) & 255) | ((((long) b[o + 1]) & 255) << 8) | ((((long) b[o + 2]) & 255) << 16) | ((((long) b[o + 3]) & 255) << 24) | ((((long) b[o + 4]) & 255) << 32) | ((((long) b[o + 5]) & 255) << 40) | ((((long) b[o + 6]) & 255) << 48) | ((255 & ((long) b[o + 7])) << 56);
    }

    private static int le32(byte[] b, int o) {
        return (b[o] & 255) | ((b[o + 1] & 255) << 8) | ((b[o + 2] & 255) << 16) | ((b[o + 3] & 255) << 24);
    }

    /* JADX WARN: Code duplicated, block: B:62:0x00d8  */
    /* JADX WARN: Code duplicated, block: B:65:0x00e8  */
    /* JADX WARN: Code duplicated, block: B:89:0x0100 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:90:0x0100 A[SYNTHETIC] */
    private static int findBitrateNear(byte[] buf, int n, int q) {
        int from = Math.max(8, (q - 128) & ~3);
        int to = Math.min(n - 4, q + 128);
        for (int p = from; p <= to; p += 4) {
            int cand = le32(buf, p);
            if (cand < 4000 || cand > 200000000) continue;
            int pk = le32(buf, p - 4);
            int av = le32(buf, p - 8);
            if (pk == cand || pk == cand + 1 || pk == cand - 1
                    || (pk == -1 && (av == cand || av == cand + 1 || av == cand - 1))
                    || (pk == 0 && (av == cand || av == cand + 1 || av == cand - 1))) {
                return cand;
            }
        }
        return -1;
    }

    private static void scanFormatObjects(byte[] buf, int n, long base, List<FmtCand> out, HashSet<Long> seen) {
        int start = (int) (7L & (8L - (base & 7L)));
        for (int q = start; q + 184 <= n; q += 8) {
            if (le32(buf, q) < 1048576) continue;
            long addr = base + (long) q;
            FmtCand c = parseModernFormat(buf, q);
            if (c == null) c = parseLegacyFormat(buf, q);
            if (c == null) continue;
            if (!seen.add(Long.valueOf(addr))) continue;
            c.addr = addr;
            out.add(c);
        }
    }

    // 当前 Media3 Format 的 ART 字段布局（由 Unsafe.objectFieldOffset 实测）
    private static FmtCand parseModernFormat(byte[] b, int q) {
        int bitrate = le32(b, q + 80);
        if (bitrate < 4000 || bitrate > 200000000) return null;
        int avg = le32(b, q + 76);
        int peak = le32(b, q + 136);
        if (!(avg == bitrate || avg == bitrate + 1 || avg == bitrate - 1 || avg == -1)) return null;
        if (!(peak == bitrate || peak == bitrate + 1 || peak == bitrate - 1 || peak == -1 || peak == 0)) return null;
        int w = le32(b, q + 168);
        int h = le32(b, q + 116);
        int fpsBits = le32(b, q + 172);
        float fps = Float.intBitsToFloat(fpsBits);
        float ratio = Float.intBitsToFloat(le32(b, q + 176));
        if (!(ratio >= 0.2f) || !(ratio <= 5.0f)) return null;
        FmtCand c = new FmtCand();
        c.bitrate = bitrate;
        if (w == -1 && h == -1) {
            if (fpsBits != -1082130432 || bitrate > 10000000) return null;
            c.audio = true;
            c.width = -1;
            c.height = -1;
            c.fps = 0.0f;
            return c;
        }
        if (w <= 0 || h <= 0 || w > 10000 || h > 10000) return null;
        if (!(fps >= 1.0f) || !(fps <= 240.0f)) return null;
        int dw = le32(b, q + 100);
        int dh = le32(b, q + 96);
        if ((dw > 0 || dh > 0) && (dw != w || (dh > 0 && dh != h))) return null;
        c.audio = false;
        c.width = w;
        c.height = h;
        c.fps = fps;
        return c;
    }

    // 红果TV 当前播放进程里的 168 字节 Format 布局：
    // +60/+64 码率与平均码率，+68 峰值码率，+80/+84 高/宽，+132 采样率，
    // +156 帧率，+160 像素比，+164 旋转。
    private static FmtCand parseLegacyFormat(byte[] b, int q) {
        int bitrate = le32(b, q + 60);
        if (bitrate < 4000 || bitrate > 200000000) return null;
        int avg = le32(b, q + 64);
        if (!(avg == bitrate || avg == bitrate + 1 || avg == bitrate - 1)) return null;
        int peak = le32(b, q + 68);
        if (!(peak == bitrate || peak == bitrate + 1 || peak == bitrate - 1
                || peak == -1 || peak == 0 || peak == 2)) return null;
        int d1 = le32(b, q + 80);
        int d2 = le32(b, q + 84);
        int fpsBits = le32(b, q + 156);
        float fps = Float.intBitsToFloat(fpsBits);
        float ratio = Float.intBitsToFloat(le32(b, q + 160));
        int rot = le32(b, q + 164);
        if (!(ratio >= 0.2f) || !(ratio <= 5.0f)) return null;
        if (rot < -1 || rot > 360) return null;
        FmtCand c = new FmtCand();
        c.bitrate = bitrate;
        if (d1 == -1 && d2 == -1) {
            if (fpsBits != -1082130432 || bitrate > 10000000) return null;
            int sr = le32(b, q + 132);
            if (sr < 8000 || sr > 192000) return null;
            c.audio = true;
            c.width = -1;
            c.height = -1;
            c.fps = 0.0f;
            return c;
        }
        if (d1 < 200 || d1 > 10000 || d2 < 200 || d2 > 10000) return null;
        if (!(fps >= 1.0f) || !(fps <= 240.0f)) return null;
        c.audio = false;
        c.width = d2;
        c.height = d1;
        c.fps = fps;
        return c;
    }

    private static String window(String s, int idx, int before, int after) {
        int a = Math.max(0, idx - before);
        int b = Math.min(s.length(), idx + after);
        while (a < idx && !isPrint(s.charAt(a))) {
            a++;
        }
        while (b > idx && !isPrint(s.charAt(b - 1))) {
            b--;
        }
        return s.substring(a, b);
    }

    private static boolean isPrint(char c) {
        return c >= ' ' && c < 127;
    }

    private static Ctx parseCtx(String w, long off) {
        Ctx c = new Ctx();
        c.off = off;
        Matcher m = P_CODEC.matcher(w);
        if (m.find()) {
            String codec = m.group(1).toUpperCase(Locale.US);
            if ("H265".equals(codec) || "H.265".equals(codec)) {
                codec = "HEVC";
            } else if ("H264".equals(codec) || "H.264".equals(codec)) {
                codec = "H.264";
            }
            c.codec = codec;
        }
        Matcher m2 = P_MODE.matcher(w);
        if (m2.find()) {
            c.mode = normalizeMode(m2.group(1));
        }
        Matcher m3 = P_RES.matcher(w);
        if (m3.find()) {
            c.res = m3.group(1) + "x" + m3.group(2);
        }
        Matcher m4 = P_FPS.matcher(w);
        if (m4.find()) {
            c.fps = m4.group(1);
        }
        Matcher m5 = P_YUV.matcher(w);
        if (m5.find()) {
            c.pix = m5.group(1).toLowerCase(Locale.US);
        }
        return c;
    }

    private static void scanKbpsChunk(String s, long base, List<Ctx> bitCtxs) {
        int idx = 0;
        while (true) {
            int k = s.indexOf("Kbps", idx);
            if (k < 0) break;
            int p = k - 1;
            while (p >= 0 && s.charAt(p) == ' ') p--;
            int endNum = p + 1;
            int q = p;
            while (q >= 0 && ((s.charAt(q) >= '0' && s.charAt(q) <= '9') || s.charAt(q) == '.')) q--;
            String num = endNum > q + 1 ? s.substring(q + 1, endNum) : null;
            Ctx c = parseCtx(window(s, k, 260, 160), ((long) k) + base);
            if (num != null) {
                try {
                    c.bitrateBps = Math.round(Double.parseDouble(num) * 1000.0d);
                    c.bit = num + " Kbps";
                } catch (Throwable th) {
                }
            }
            if (c.bitrateBps > 0) bitCtxs.add(c);
            idx = k + 4;
        }
    }

    private static Ctx pickTotal(List<Ctx> bits, Ctx video) {
        if (bits == null || video == null) return null;
        long vb = video.bitrateBps;
        if (vb <= 0) return null;
        long voff = video.off;
        Ctx best = null;
        long bestDist = Long.MAX_VALUE;
        for (Ctx c : bits) {
            if (c == null || c == video) continue;
            if (c.bit == null || !c.bit.endsWith(" Mbps")) continue;
            if (c.codec != null || c.fps != null) continue;
            if (c.bitrateBps <= vb) continue;
            if (c.bitrateBps - vb > 5000000L) continue;
            long dist = c.off - voff;
            if (dist < 0) dist = -dist;
            if (dist < bestDist) {
                best = c;
                bestDist = dist;
            }
        }
        return best;
    }

    private static long pickAudio(List<Ctx> bits, Ctx video, Ctx total) {
        long found = -1L;
        if (video != null && bits != null) {
            long ref = total != null ? total.off : video.off;
            long bestDist = Long.MAX_VALUE;
            for (Ctx c : bits) {
                if (c == null || c.bit == null || !c.bit.endsWith(" Kbps")) continue;
                if (c.codec != null || c.fps != null || c.res != null || c.mode != null) continue;
                if (c.bitrateBps < 32000L || c.bitrateBps > 2000000L) continue;
                long dist = c.off - ref;
                if (dist < 0) dist = -dist;
                if (dist > 2097152L) continue;
                if (dist < bestDist) {
                    bestDist = dist;
                    found = c.bitrateBps;
                }
            }
            if (found > 0) return found;
            if (total != null && total.bitrateBps > video.bitrateBps) {
                long diff = total.bitrateBps - video.bitrateBps;
                if (diff >= 32000L && diff <= 2000000L) return diff;
            }
        }
        return found;
    }

    private static void scanChunk(String s, long base, List<Ctx> bitCtxs, List<Ctx> pixCtxs, List<Ctx> yuvCtxs) {
        scanKbpsChunk(s, base, bitCtxs);
        int idx = 0;
        while (true) {
            int idx2 = s.indexOf("Mbps", idx);
            if (idx2 < 0) {
                break;
            }
            int p = idx2 - 1;
            while (p >= 0 && s.charAt(p) == ' ') {
                p--;
            }
            int endNum = p + 1;
            int p2 = p;
            while (p2 >= 0 && ((s.charAt(p2) >= '0' && s.charAt(p2) <= '9') || s.charAt(p2) == '.')) {
                p2--;
            }
            String num = endNum > p2 + 1 ? s.substring(p2 + 1, endNum) : null;
            Ctx c = parseCtx(window(s, idx2, 260, 160), ((long) idx2) + base);
            if (num != null) {
                try {
                    c.bitrateBps = Math.round(Double.parseDouble(num) * 1000000.0d);
                    c.bit = num + " Mbps";
                } catch (Throwable th) {
                }
            }
            if (c.bitrateBps > 0) {
                bitCtxs.add(c);
            }
            idx = idx2 + 4;
        }
        int idx3 = 0;
        while (true) {
            int idx4 = s.indexOf("pix_fmt", idx3);
            if (idx4 < 0) {
                break;
            }
            Ctx c2 = parseCtx(window(s, idx4, 200, 1400), ((long) idx4) + base);
            if (c2.pix != null) {
                pixCtxs.add(c2);
            }
            idx3 = idx4 + 7;
        }
        int idx5 = 0;
        while (true) {
            int idx6 = s.indexOf("yuv", idx5);
            if (idx6 < 0) {
                return;
            }
            String w = window(s, idx6, 600, 700);
            Matcher ym = P_YUV.matcher(w);
            if (ym.find()) {
                Ctx c3 = parseCtx(w, ((long) idx6) + base);
                c3.pix = ym.group(1).toLowerCase(Locale.US);
                yuvCtxs.add(c3);
            }
            idx5 = idx6 + 3;
        }
    }

    private static final class Api16 {
        private Api16() {
        }

        static long durationUs(File f) {
            long durationUs = 0;
            MediaExtractor ex = new MediaExtractor();
            try {
                try {
                    ex.setDataSource(f.getAbsolutePath());
                    int tracks = ex.getTrackCount();
                    for (int i = 0; i < tracks; i++) {
                        try {
                            MediaFormat mf = ex.getTrackFormat(i);
                            long d = mf.getLong("durationUs");
                            if (d > durationUs) {
                                durationUs = d;
                            }
                        } catch (Throwable th) {
                        }
                    }
                    ex.release();
                } catch (Throwable th2) {
                    ex.release();
                }
            } catch (Throwable th3) {
            }
            return durationUs;
        }
    }
}
