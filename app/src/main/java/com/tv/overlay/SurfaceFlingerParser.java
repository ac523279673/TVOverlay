package com.tv.overlay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* JADX INFO: loaded from: classes.dex */
final class SurfaceFlingerParser {
    private static final Pattern ACTIVE_BUFFER = Pattern.compile("activeBuffer=\\[\\s*(\\d+)\\s*x\\s*(\\d+)\\s*:\\s*([^,\\]]*),\\s*([^\\]]*)\\]");
    private static final Pattern GEOM_BUFFER = Pattern.compile("geomBufferSize=\\[\\s*(-?\\d+)[\\s,]+(-?\\d+)[\\s,]+(-?\\d+)[\\s,]+(-?\\d+)\\s*\\]");
    private static final Pattern GEOM_CROP = Pattern.compile("geomContentCrop=\\[\\s*(-?\\d+)[\\s,]+(-?\\d+)[\\s,]+(-?\\d+)[\\s,]+(-?\\d+)\\s*\\]");
    private static final Pattern SOURCE_CROP = Pattern.compile("sourceCrop=\\[\\s*(-?[0-9.]+)\\s+(-?[0-9.]+)\\s+(-?[0-9.]+)\\s+(-?[0-9.]+)\\s*\\]");
    private static final Pattern HWC_LAYER_LINE = Pattern.compile("layer:\\s*\\d+\\s+name:\\s+(.*?)\\s+z:.*?\\bformat:\\s+([A-Za-z0-9_]+)");
    private static final Pattern LAYER_SIZE = Pattern.compile("(?<![a-zA-Z])size=\\((\\d+),\\s*(\\d+)\\)");
    private static final Pattern DATASPACE = Pattern.compile("dataspace=([^,\\s]+(?:\\s*\\(\\d+\\))?)");
    private static final Pattern HDR_TYPES = Pattern.compile("hdr\\s+metadata\\s+types\\s*=\\s*(0x[0-9a-fA-F]+|\\d+)");
    private static final Pattern SLOT_BUFFER = Pattern.compile("buffer:\\s*slot=(-?\\d+)\\s+buffer=(0x[0-9a-fA-F]+|\\d+)");
    private static final Pattern LAYER_PACKAGE = Pattern.compile("([a-zA-Z][a-zA-Z0-9_]*(?:\\.[a-zA-Z0-9_]+)+)/");
    private static final Pattern LIST_REQUESTED = Pattern.compile("RequestedLayerState\\{(.+)\\}");
    private static final Pattern LIST_PAREN = Pattern.compile("Layer\\s+\\S+\\s+\\((.+)\\)");
    private static final double[] COMMON_FPS = {23.976d, 24.0d, 25.0d, 29.97d, 30.0d, 48.0d, 50.0d, 59.94d, 60.0d, 100.0d, 119.88d, 120.0d};

    private SurfaceFlingerParser() {
    }

    static final class Layer {
        String dataspace;
        int displayHeight;
        int displayWidth;
        String format;
        boolean hasActiveBufferDims;
        boolean hasBuffer;
        int hdrMetadataTypes;
        int height;
        String pkg;
        boolean protectedContent;
        boolean surfaceView;
        int width;
        boolean yuv;
        String name = "";
        String mode = "SDR";
        boolean visible = true;

        Layer() {
        }

        boolean hasAnyInfo() {
            return this.name.length() > 0 && (this.width > 0 || this.height > 0 || this.surfaceView || this.protectedContent);
        }
    }

    static final class Latency {
        static final Latency INVALID = new Latency(false, false, 0.0f, -1, 0);
        final float fps;
        final long frameAgeMs;
        final boolean fresh;
        final int sampleCount;
        final boolean valid;

        Latency(boolean valid, boolean fresh, float fps, long frameAgeMs, int sampleCount) {
            this.valid = valid;
            this.fresh = fresh;
            this.fps = fps;
            this.frameAgeMs = frameAgeMs;
            this.sampleCount = sampleCount;
        }
    }

    static final class Result {
        final String foregroundPackage;
        final long frameAgeMs;
        final int height;
        final boolean latencyAvailable;
        final String layerName;
        final String layerPackage;
        final String mode;
        final float refreshRate;
        final int width;

        Result(String mode, int width, int height, float refreshRate, String layerName, String layerPackage, String foregroundPackage, boolean latencyAvailable, long frameAgeMs) {
            this.mode = mode == null ? "SDR" : mode;
            this.width = width;
            this.height = height;
            this.refreshRate = refreshRate;
            this.layerName = layerName;
            this.layerPackage = layerPackage;
            this.foregroundPackage = foregroundPackage;
            this.latencyAvailable = latencyAvailable;
            this.frameAgeMs = frameAgeMs;
        }

        boolean hasSpec() {
            return this.width > 0 || this.height > 0 || this.refreshRate > 0.0f || (this.mode != null && this.mode.length() > 0);
        }
    }

    static boolean isLayerHeader(String line) {
        if (line == null) {
            return false;
        }
        String t = line.trim();
        if (t.length() < 4) {
            return false;
        }
        char c = t.charAt(0);
        if ((c != '+' && c != '*' && c != '-') || t.charAt(1) != ' ') {
            return false;
        }
        String rest = t.substring(2).trim();
        return rest.startsWith("Layer ") || rest.startsWith("BufferStateLayer") || rest.startsWith("BufferLayer") || rest.startsWith("ContainerLayer") || rest.startsWith("EffectLayer") || rest.startsWith("ColorLayer");
    }

    static boolean isOutputLayerHeader(String line) {
        if (line == null) {
            return false;
        }
        String t = line.trim();
        if (t.startsWith("+ ") || t.startsWith("- ") || t.startsWith("* ")) {
            t = t.substring(2).trim();
        }
        return t.startsWith("Output Layer 0x") || t.startsWith("Output Layer ");
    }

    private static boolean isAnyLayerHeader(String line) {
        return isLayerHeader(line) || isOutputLayerHeader(line);
    }

    private static boolean isOutputBlockBoundary(String line) {
        if (line == null) {
            return false;
        }
        String t = line.trim();
        return t.startsWith("Display ") || t.equals("Layers") || t.matches("\\d+\\s+Layers");
    }

    static List<Layer> parseLayers(String dump) {
        String trimmed;
        List<Layer> out = new ArrayList<>();
        if (dump != null && dump.length() != 0) {
            String[] lines = dump.split("\r?\n", -1);
            int i = 0;
            while (i < lines.length) {
                if (!isAnyLayerHeader(lines[i])) {
                    i++;
                } else {
                    boolean outputStyle = isOutputLayerHeader(lines[i]);
                    String trimmed2 = lines[i].trim();
                    int open = trimmed2.indexOf(40);
                    if (open < 0) {
                        i++;
                    } else {
                        StringBuilder name = new StringBuilder();
                        int depth = 0;
                        boolean started = false;
                        int closeLine = i;
                        int closeCol = -1;
                        String cur = trimmed2;
                        int startPos = open;
                        while (true) {
                            int k = startPos;
                            while (true) {
                                if (k >= cur.length()) {
                                    trimmed = trimmed2;
                                    break;
                                }
                                char ch = cur.charAt(k);
                                trimmed = trimmed2;
                                if (ch == '(') {
                                    depth++;
                                    if (started) {
                                        name.append(ch);
                                    }
                                    started = true;
                                } else if (ch == ')') {
                                    depth--;
                                    if (depth == 0) {
                                        int closeCol2 = k;
                                        closeCol = closeCol2;
                                        break;
                                    }
                                    if (started) {
                                        name.append(ch);
                                    }
                                } else if (started) {
                                    name.append(ch);
                                }
                                k++;
                                trimmed2 = trimmed;
                            }
                            if (closeCol >= 0 || (closeLine = closeLine + 1) >= lines.length) {
                                break;
                            }
                            cur = lines[closeLine].trim();
                            startPos = 0;
                            trimmed2 = trimmed;
                            i = i;
                        }
                        if (closeCol < 0) {
                            i++;
                        } else {
                            int blockStart = closeLine + 1;
                            int j = blockStart;
                            while (j < lines.length && !isAnyLayerHeader(lines[j]) && (!outputStyle || !isOutputBlockBoundary(lines[j]))) {
                                j++;
                            }
                            StringBuilder block = new StringBuilder();
                            int i2 = blockStart;
                            while (i2 < j) {
                                block.append(lines[i2]).append('\n');
                                i2++;
                                blockStart = blockStart;
                                outputStyle = outputStyle;
                            }
                            Layer layer = new Layer();
                            layer.name = name.toString().trim();
                            parseLayerBlock(layer, block.toString());
                            if (layer.hasAnyInfo()) {
                                out.add(layer);
                            }
                            i = j;
                        }
                    }
                }
            }
            applyHwcFormats(out, dump);
            return out;
        }
        return out;
    }

    private static void applyHwcFormats(List<Layer> layers, String dump) {
        if (layers == null || layers.isEmpty() || dump == null) {
            return;
        }
        List<String[]> hwc = new ArrayList<>();
        for (String line : dump.split("\r?\n")) {
            if (line.indexOf("name:") >= 0 && line.indexOf("format:") >= 0) {
                Matcher m = HWC_LAYER_LINE.matcher(line);
                if (m.find()) {
                    String n = m.group(1) == null ? "" : m.group(1).trim();
                    String f = m.group(2) != null ? m.group(2).trim() : "";
                    if (n.length() > 0 && f.length() > 0) {
                        hwc.add(new String[]{n, f});
                    }
                }
            }
        }
        if (hwc.isEmpty()) {
            return;
        }
        for (Layer layer : layers) {
            if (layer.surfaceView) {
                String bestFmt = null;
                for (String[] h : hwc) {
                    boolean pkgMatch = layer.pkg != null && h[0].contains(layer.pkg);
                    if (pkgMatch || (layer.pkg == null && h[0].toLowerCase(Locale.ROOT).contains("surfaceview"))) {
                        bestFmt = h[1];
                        break;
                    }
                }
                if (bestFmt != null) {
                    layer.format = bestFmt;
                    layer.yuv = isYuvFormat(bestFmt);
                }
            }
        }
    }

    static int bitDepthFromFormat(String fmt) {
        if (fmt == null) {
            return 0;
        }
        String f = fmt.toUpperCase(Locale.ROOT);
        if (f.contains("P016") || f.contains("16BIT") || f.contains("_16")) {
            return 16;
        }
        if (f.contains("P012") || f.contains("12BIT") || f.contains("_12")) {
            return 12;
        }
        if (f.contains("TP10") || f.contains("P010") || f.contains("10BIT") || f.contains("_10") || f.contains("101010")) {
            return 10;
        }
        if (!f.contains("YUV") && !f.contains("YCBCR") && !f.contains("Y_CBCR") && !f.contains("CBCR") && !f.contains("CRCB") && !f.contains("NV12") && !f.contains("NV21") && !f.contains("I420") && !f.contains("RGB")) {
            return 0;
        }
        return 8;
    }

    static String pixelFormatFromHwc(String fmt) {
        if (fmt == null) {
            return null;
        }
        String f = fmt.toUpperCase(Locale.ROOT);
        int depth = bitDepthFromFormat(f);
        boolean p010 = f.contains("P010") || f.contains("P016") || f.contains("TP10") || f.contains("10BIT");
        if (f.contains("YCBCR") || f.contains("Y_CBCR") || f.contains("CBCR") || f.contains("CRCB") || f.contains("YUV") || f.contains("NV12") || f.contains("NV21") || f.contains("I420") || p010) {
            if (depth >= 16) {
                return "p016le";
            }
            if (depth == 12) {
                return "p012le";
            }
            if (depth == 10) {
                return "yuv420p10le";
            }
            if (f.contains("422")) {
                return "yuv422";
            }
            return f.contains("444") ? "yuv444" : "yuv420p";
        }
        return fmt;
    }

    private static void parseLayerBlock(Layer layer, String block) {
        if (layer == null || block == null) {
            return;
        }
        String lowerName = layer.name.toLowerCase(Locale.ROOT);
        layer.surfaceView = lowerName.contains("surfaceview") || lowerName.contains("videoview") || lowerName.contains("playersurface") || lowerName.contains("video surface");
        Matcher pm = LAYER_PACKAGE.matcher(layer.name);
        if (pm.find()) {
            layer.pkg = pm.group(1);
        }
        Matcher ab = ACTIVE_BUFFER.matcher(block);
        if (ab.find()) {
            int w = parseIntSafe(ab.group(1));
            int h = parseIntSafe(ab.group(2));
            String fmt = ab.group(4) == null ? "" : ab.group(4).trim();
            layer.format = fmt;
            if (w > 0 && h > 0) {
                layer.width = w;
                layer.height = normalizeHeight(h);
                layer.hasActiveBufferDims = true;
                layer.hasBuffer = true;
            }
            layer.yuv = isYuvFormat(fmt);
        }
        if (!layer.hasActiveBufferDims) {
            int[] srcCrop = matchFloatRect(SOURCE_CROP, block);
            if (srcCrop != null && srcCrop[0] > 0 && srcCrop[1] > 0) {
                layer.width = srcCrop[0];
                layer.height = normalizeHeight(srcCrop[1]);
                layer.hasBuffer = true;
            } else {
                int[] geom = matchRect(GEOM_BUFFER, block);
                if (geom != null) {
                    layer.width = geom[0];
                    layer.height = normalizeHeight(geom[1]);
                    layer.hasBuffer = layer.width > 0 && layer.height > 0;
                } else {
                    int[] crop = matchRect(GEOM_CROP, block);
                    if (crop != null) {
                        layer.width = crop[0];
                        layer.height = normalizeHeight(crop[1]);
                        layer.hasBuffer = layer.width > 0 && layer.height > 0;
                    }
                }
            }
        }
        Matcher sm = LAYER_SIZE.matcher(block);
        if (sm.find()) {
            layer.displayWidth = parseIntSafe(sm.group(1));
            layer.displayHeight = parseIntSafe(sm.group(2));
        }
        Matcher dm = DATASPACE.matcher(block);
        if (dm.find()) {
            layer.dataspace = dm.group(1).trim();
        }
        Matcher hm = HDR_TYPES.matcher(block);
        if (hm.find()) {
            layer.hdrMetadataTypes = (int) parseLongSafe(hm.group(1));
        }
        String lowerBlock = block.toLowerCase(Locale.ROOT);
        layer.protectedContent = lowerBlock.contains("hasprotectedcontent=true") || lowerBlock.contains("isprotected=1") || lowerBlock.contains("isprotected=true");
        if (lowerBlock.contains("isvisible=false") || lowerBlock.contains("isvisible=0")) {
            layer.visible = false;
        }
        if (lowerBlock.contains("alpha=0.000000")) {
            layer.visible = false;
        }
        Matcher sb = SLOT_BUFFER.matcher(block);
        if (sb.find()) {
            int slot = parseIntSafe(sb.group(1));
            long addr = parseLongSafe(sb.group(2));
            if (slot < 0 || addr == 0) {
                if (!layer.hasActiveBufferDims) {
                    layer.hasBuffer = false;
                }
            } else {
                layer.hasBuffer = true;
            }
        }
        if (layer.width <= 0 && layer.surfaceView && layer.displayWidth > 0 && layer.displayHeight > 0) {
            layer.width = layer.displayWidth;
            layer.height = normalizeHeight(layer.displayHeight);
            layer.hasBuffer = true;
        }
        if (!layer.hasBuffer) {
            layer.visible = false;
        }
        layer.mode = deriveMode(layer.dataspace, layer.hdrMetadataTypes, block);
    }

    private static int[] matchRect(Pattern p, String block) {
        int w;
        int h;
        Matcher m = p.matcher(block);
        if (!m.find()) {
            return null;
        }
        int l = parseIntSafe(m.group(1));
        int t = parseIntSafe(m.group(2));
        int r = parseIntSafe(m.group(3));
        int b = parseIntSafe(m.group(4));
        if (r > l && b > t) {
            w = r - l;
            h = b - t;
        } else {
            w = r;
            h = b;
        }
        if (w <= 0 || h <= 0) {
            return null;
        }
        return new int[]{w, h};
    }

    private static int[] matchFloatRect(Pattern p, String block) {
        Matcher m = p.matcher(block);
        if (!m.find()) {
            return null;
        }
        try {
            double l = Double.parseDouble(m.group(1));
            double t = Double.parseDouble(m.group(2));
            double r = Double.parseDouble(m.group(3));
            double b = Double.parseDouble(m.group(4));
            int w = (int) Math.round(r - l);
            int h = (int) Math.round(b - t);
            if (w > 0 && h > 0) {
                return new int[]{w, h};
            }
            return null;
        } catch (Throwable th) {
            return null;
        }
    }

    static int normalizeHeight(int h) {
        if (h == 1088) {
            return 1080;
        }
        if (h == 544) {
            return 540;
        }
        return h;
    }

    static boolean isYuvFormat(String fmt) {
        if (fmt == null) {
            return false;
        }
        String f = fmt.toUpperCase(Locale.ROOT);
        return f.contains("YUV") || f.contains("YCBCR") || f.contains("Y_CBCR") || f.contains("NV12") || f.contains("NV21") || f.contains("YV12") || f.contains("I420") || f.contains("P010") || f.contains("P016") || f.contains("420_888") || f.contains("422") || f.contains("444");
    }

    static final class DisplayOutput {
        boolean enabled;
        boolean external;
        int height;
        float refreshRate;
        int width;
        String id = "";
        String name = "";
        String dataspace = "";
        String mode = "SDR";

        DisplayOutput() {
        }
    }

    static DisplayOutput pickDisplayOutput(String dump) {
        String[] lines;
        Pattern activeMode;
        Map<String, int[]> sizes;
        if (dump == null || dump.length() == 0) {
            return null;
        }
        String[] lines2 = dump.split("\r?\n", -1);
        Map<String, int[]> sizes2 = new HashMap<>();
        Map<String, Float> rates = new HashMap<>();
        Pattern idLine = Pattern.compile("^Display (\\d+)\\s*$");
        Pattern activeMode2 = Pattern.compile("activeMode=\\{[^}]*resolution=(\\d+)x(\\d+),\\s*(?:vsyncRate|refreshRate)=([0-9.]+)\\s*Hz");
        Pattern activeHz = Pattern.compile("^\\s*activeMode=([0-9.]+)\\s*Hz\\b");
        int i = 0;
        while (true) {
            int i2 = 2;
            if (i >= lines2.length) {
                break;
            }
            Matcher im = idLine.matcher(lines2[i]);
            if (im.find()) {
                String id = im.group(1);
                int k = i + 1;
                while (k < lines2.length && k <= i + 80) {
                    String line = lines2[k];
                    if (idLine.matcher(line).find()) {
                        break;
                    }
                    Matcher am = activeMode2.matcher(line);
                    if (am.find()) {
                        try {
                            sizes2.put(id, new int[]{Integer.parseInt(am.group(1)), Integer.parseInt(am.group(i2))});
                            rates.put(id, Float.valueOf(Float.parseFloat(am.group(3))));
                            break;
                        } catch (Throwable th) {
                        }
                    } else {
                        Matcher hm = activeHz.matcher(line);
                        if (!hm.find()) {
                            k++;
                            i2 = 2;
                        } else {
                            try {
                                rates.put(id, Float.valueOf(Float.parseFloat(hm.group(1))));
                                break;
                            } catch (Throwable th2) {
                            }
                        }
                    }
                }
            }
            i++;
        }
        Pattern phys = Pattern.compile("^Display (\\d+) \\(physical, \"([^\"]*)\"\\)");
        Pattern dsLine = Pattern.compile("(?m)^\\s*colorMode=.*?\\bdataspace=([^\\n]+)");
        int i3 = 0;
        DisplayOutput fallback = null;
        while (i3 < lines2.length) {
            Matcher pm = phys.matcher(lines2[i3]);
            if (pm.find()) {
                int end = lines2.length;
                int k2 = i3 + 1;
                while (true) {
                    if (k2 >= lines2.length) {
                        k2 = end;
                        break;
                    }
                    if (phys.matcher(lines2[k2]).find()) {
                        break;
                    }
                    k2++;
                }
                StringBuilder block = new StringBuilder();
                for (int k3 = i3; k3 < k2; k3++) {
                    block.append(lines2[k3]).append('\n');
                }
                String b = block.toString();
                DisplayOutput out = new DisplayOutput();
                lines = lines2;
                out.id = pm.group(1);
                String pname = pm.group(2) == null ? "" : pm.group(2).trim();
                out.name = pname.length() > 0 ? pname : out.id;
                activeMode = activeMode2;
                out.external = b.contains("connectionType:External") || pname.equalsIgnoreCase("HDMI");
                out.enabled = !b.contains("isEnabled=false");
                int[] sz = sizes2.get(out.id);
                if (sz != null) {
                    out.width = sz[0];
                    out.height = sz[1];
                }
                Float rr = rates.get(out.id);
                if (rr != null) {
                    out.refreshRate = rr.floatValue();
                }
                if (out.width <= 0 || out.height <= 0) {
                    Matcher fb = Pattern.compile("framebufferSpace=ProjectionSpace\\{bounds=Rect\\(0, 0, (\\d+), (\\d+)\\)").matcher(b);
                    if (!fb.find()) {
                        sizes = sizes2;
                    } else {
                        sizes = sizes2;
                        try {
                            out.width = Integer.parseInt(fb.group(1));
                            try {
                                out.height = Integer.parseInt(fb.group(2));
                            } catch (Throwable th3) {
                            }
                        } catch (Throwable th4) {
                        }
                    }
                } else {
                    sizes = sizes2;
                }
                Matcher dm = dsLine.matcher(b);
                if (dm.find()) {
                    out.dataspace = dm.group(1).trim();
                    if (out.dataspace.startsWith("UNKNOWN") || out.dataspace.startsWith("0x00000000")) {
                        Matcher lm = DATASPACE.matcher(b);
                        if (lm.find()) {
                            out.dataspace = lm.group(1).trim();
                        }
                    }
                } else {
                    Matcher lm2 = DATASPACE.matcher(b);
                    if (lm2.find()) {
                        out.dataspace = lm2.group(1).trim();
                    }
                }
                out.mode = deriveMode(out.dataspace, 0, "");
                if (out.width > 0 && out.height > 0) {
                    if (out.enabled && out.external) {
                        return out;
                    }
                    if (out.enabled && fallback == null) {
                        fallback = out;
                    }
                }
            } else {
                lines = lines2;
                sizes = sizes2;
                idLine = idLine;
                activeMode = activeMode2;
            }
            i3++;
            lines2 = lines;
            idLine = idLine;
            activeMode2 = activeMode;
            sizes2 = sizes;
        }
        return fallback;
    }

    static String deriveMode(String dataspace, int hdrTypes, String block) {
        String dsRaw = dataspace == null ? "" : dataspace.trim();
        String all = (dsRaw + " " + (block != null ? block : "")).toLowerCase(Locale.ROOT);
        if (all.contains("dolby") || all.contains("dovi") || (hdrTypes & 1) != 0) {
            return "DV";
        }
        boolean plus = all.contains("hdr10+") || all.contains("hdr10plus") || all.contains("hdr10_plus") || all.contains("hdr10 plus") || (hdrTypes & 8) != 0;
        Integer value = parseDataspaceValue(dsRaw);
        if (value != null) {
            int transfer = (value.intValue() >> 22) & 31;
            if (transfer == 7) {
                return plus ? "HDR10+" : "HDR10";
            }
            if (transfer == 8) {
                return "HLG";
            }
            if (transfer >= 1 && transfer <= 6) {
                return "SDR";
            }
        }
        String ds = dsRaw.toUpperCase(Locale.ROOT);
        boolean pq = ds.contains("PQ") || ds.contains("ST2084") || ds.contains("SMPTE_2084") || ds.contains("2084") || ds.contains("HDR10");
        boolean hlg = ds.contains("HLG");
        if (pq) {
            return plus ? "HDR10+" : "HDR10";
        }
        if (hlg) {
            return "HLG";
        }
        if ((hdrTypes & 8) != 0) {
            return "HDR10+";
        }
        if ((hdrTypes & 2) != 0) {
            return "HDR10";
        }
        return (hdrTypes & 4) != 0 ? "HLG" : "SDR";
    }

    private static Integer parseDataspaceValue(String ds) {
        if (ds == null || ds.length() == 0) {
            return null;
        }
        Matcher hex = Pattern.compile("0x([0-9a-fA-F]{1,8})").matcher(ds);
        if (hex.find()) {
            try {
                long v = Long.parseLong(hex.group(1), 16);
                if (v >= 0 && v <= 4294967295L) {
                    return Integer.valueOf((int) v);
                }
            } catch (Throwable th) {
            }
        }
        Matcher dec = Pattern.compile("\\((\\d{1,10})\\)").matcher(ds);
        if (dec.find()) {
            try {
                long v2 = Long.parseLong(dec.group(1));
                if (v2 >= 0 && v2 <= 4294967295L) {
                    return Integer.valueOf((int) v2);
                }
            } catch (Throwable th2) {
            }
        }
        return null;
    }

    static Layer pickBest(List<Layer> layers, String foregroundPkg, String homePkg, String selfPkg) {
        double d;
        int score;
        foregroundPkg = foregroundPkg;
        selfPkg = selfPkg;
        if (layers != null && !layers.isEmpty()) {
            if (foregroundPkg != null && foregroundPkg.length() > 0 && (foregroundPkg.equals(selfPkg) || foregroundPkg.equals(homePkg) || foregroundPkg.startsWith("com.android.systemui"))) {
                return null;
            }
            Layer best = null;
            int bestScore = Integer.MIN_VALUE;
            long bestArea = -1;
            for (Layer layer : layers) {
                if (layer == null || !layer.visible) {
                    best = best;
                } else if (layer.hasBuffer && layer.width > 0 && layer.height > 0 && layer.width >= 320 && layer.height >= 180) {
                    String lower = layer.name.toLowerCase(Locale.ROOT);
                    if (!isExcludedLayer(lower, layer.pkg, homePkg, selfPkg)) {
                        boolean videoEvidence = layer.surfaceView || layer.protectedContent || layer.yuv || lower.contains("videoview") || lower.contains("video surface") || lower.contains("playersurface");
                        if (videoEvidence) {
                            int score2 = layer.surfaceView ? 0 + 60 : 0;
                            if (layer.protectedContent) {
                                score2 += 50;
                            }
                            if (layer.yuv) {
                                score2 += 35;
                            }
                            if (foregroundPkg != null && foregroundPkg.length() > 0) {
                                if (layer.name.contains(foregroundPkg) || (layer.pkg != null && layer.pkg.equals(foregroundPkg))) {
                                    score2 += 90;
                                } else if (layer.pkg != null && !layer.pkg.equals(foregroundPkg)) {
                                    score2 -= 25;
                                }
                            }
                            if (lower.contains("video") || lower.contains("player")) {
                                score2 += 15;
                            }
                            if (layer.height > 0) {
                                double d2 = layer.width;
                                double d3 = layer.height;
                                Double.isNaN(d2);
                                Double.isNaN(d3);
                                d = d2 / d3;
                            } else {
                                d = 0.0d;
                            }
                            double aspect = d;
                            if ((aspect >= 1.2d && aspect <= 2.4d) || (aspect >= 0.5d && aspect <= 0.85d)) {
                                score2 += 10;
                            }
                            long area = ((long) layer.width) * ((long) layer.height);
                            if (area >= 2073600) {
                                score = score2 + 20;
                            } else {
                                score = area >= 921600 ? score2 + 12 : score2 + 4;
                            }
                            if (score > bestScore || (score == bestScore && area > bestArea)) {
                                int bestScore2 = score;
                                best = layer;
                                bestArea = area;
                                bestScore = bestScore2;
                            } else {
                                best = best;
                            }
                        }
                    }
                    best = best;
                } else {
                    best = best;
                }
            }
            Layer best2 = best;
            if (bestScore >= 50) {
                return best2;
            }
            return null;
        }
        return null;
    }

    private static boolean isExcludedLayer(String lowerName, String pkg, String homePkg, String selfPkg) {
        if (pkg != null) {
            if (pkg.startsWith("com.android.systemui")) {
                return true;
            }
            if (selfPkg != null && pkg.equals(selfPkg)) {
                return true;
            }
            if (homePkg != null && pkg.equals(homePkg)) {
                return true;
            }
        }
        if (lowerName.contains("statusbar") || lowerName.contains("navigationbar") || lowerName.contains("wallpaper") || lowerName.contains("inputmethod") || lowerName.contains("screendecor") || lowerName.contains("dimlayer")) {
            return true;
        }
        return false;
    }

    static List<String> parseLayerList(String listText) {
        List<String> names = new ArrayList<>();
        if (listText == null || listText.length() == 0) {
            return names;
        }
        String[] lines = listText.split("\r?\n");
        for (String line : lines) {
            String t = line.trim();
            if (t.length() != 0) {
                String n = null;
                Matcher m = LIST_REQUESTED.matcher(t);
                if (m.find()) {
                    String n2 = m.group(1);
                    int parent = n2.indexOf(" parentId=");
                    if (parent >= 0) {
                        n2 = n2.substring(0, parent);
                    }
                    n = n2.trim();
                } else {
                    Matcher p = LIST_PAREN.matcher(t);
                    if (p.find()) {
                        n = p.group(1).trim();
                    } else if (!t.startsWith("Layer ") && !t.startsWith("RequestedLayerState")) {
                        n = t;
                    }
                }
                if (n != null && n.length() > 0) {
                    names.add(n);
                }
            }
        }
        return names;
    }

    static String pickLatencyName(String dumpLayerName, String listText) {
        if (dumpLayerName == null) {
            return "";
        }
        List<String> names = parseLayerList(listText);
        if (names.isEmpty()) {
            return dumpLayerName;
        }
        for (String n : names) {
            if (n.equals(dumpLayerName)) {
                return n;
            }
        }
        for (String n2 : names) {
            if (n2.contains(dumpLayerName) || dumpLayerName.contains(n2)) {
                return n2;
            }
        }
        String core = stripBlastSuffix(dumpLayerName);
        for (String n3 : names) {
            if (stripBlastSuffix(n3).equals(core)) {
                return n3;
            }
        }
        return dumpLayerName;
    }

    private static String stripBlastSuffix(String name) {
        return name == null ? "" : name.replaceAll("\\(BLAST\\)#\\d+$", "").trim();
    }

    static Latency parseLatency(String text, long nowNs) {
        if (text == null || text.length() == 0) {
            return Latency.INVALID;
        }
        List<Long> present = new ArrayList<>();
        String[] lines = text.split("\r?\n");
        for (String line : lines) {
            String t = line.trim();
            if (t.length() != 0) {
                String[] parts = t.split("\\s+");
                if (parts.length >= 3) {
                    try {
                        long desired = Long.parseLong(parts[0]);
                        long actual = Long.parseLong(parts[1]);
                        long ready = Long.parseLong(parts[2]);
                        if (desired != Long.MAX_VALUE && actual != Long.MAX_VALUE && ready != Long.MAX_VALUE && actual > 0) {
                            present.add(Long.valueOf(actual));
                        }
                    } catch (NumberFormatException e) {
                    }
                }
            }
        }
        if (present.size() < 2) {
            return Latency.INVALID;
        }
        Collections.sort(present);
        long latest = present.get(present.size() - 1).longValue();
        long ageMs = (nowNs - latest) / 1000000;
        boolean fresh = ageMs >= -5000 && ageMs <= 3500;
        List<Long> diffs = new ArrayList<>();
        int start = Math.max(1, present.size() - 40);
        for (int i = start; i < present.size(); i++) {
            long d = present.get(i).longValue() - present.get(i - 1).longValue();
            if (d >= 3000000 && d <= 250000000) {
                diffs.add(Long.valueOf(d));
            }
        }
        int i2 = diffs.size();
        if (i2 < 2) {
            return new Latency(false, fresh, 0.0f, ageMs, present.size());
        }
        Collections.sort(diffs);
        int n = diffs.size();
        long median = n % 2 == 1 ? diffs.get(n / 2).longValue() : (diffs.get((n / 2) - 1).longValue() + diffs.get(n / 2).longValue()) / 2;
        if (median <= 0) {
            return new Latency(false, fresh, 0.0f, ageMs, present.size());
        }
        double d2 = median;
        Double.isNaN(d2);
        double fps = 1.0E9d / d2;
        if (fps < 5.0d || fps > 240.0d) {
            return new Latency(false, fresh, 0.0f, ageMs, present.size());
        }
        return new Latency(true, fresh, snapFps(fps), ageMs, present.size());
    }

    static float snapFps(double fps) {
        double best = -1.0d;
        double bestDiff = 1.0d;
        for (double c : COMMON_FPS) {
            double diff = Math.abs(fps - c) / c;
            if (diff < bestDiff) {
                bestDiff = diff;
                best = c;
            }
        }
        if (best > 0.0d && bestDiff <= 0.025d) {
            return (float) best;
        }
        return Math.round(100.0d * fps) / 100.0f;
    }

    private static int parseIntSafe(String s) {
        return (int) parseLongSafe(s);
    }

    private static long parseLongSafe(String s) {
        if (s == null) {
            return 0L;
        }
        try {
            String t = s.trim();
            if (!t.startsWith("0x") && !t.startsWith("0X")) {
                return Long.parseLong(t);
            }
            return Long.parseLong(t.substring(2), 16);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
