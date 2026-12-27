package com.tv.overlay;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/* JADX INFO: loaded from: classes.dex */
public final class UpdateChecker {
    public static final String API_URL = "https://api.github.com/repos/ac523279673/TVOverlay/releases/latest";
    public static final String CHANNEL_URL = "https://github.com/ac523279673/TVOverlay/releases/latest";
    private static final int MAX_BYTES = 2097152;
    public static final String REPO = "ac523279673/TVOverlay";
    private static final String UA = "TVOverlay-Android";
    private static final Pattern VERSION_CODE = Pattern.compile("(?i)<!--\\s*versionCode\\s*[:：]\\s*(\\d+)\\s*-->|versionCode\\s*[:：]\\s*(\\d+)");
    private static final Pattern META_COMMENT = Pattern.compile("(?i)<!--\\s*versionCode\\s*[:：]\\s*\\d+\\s*-->");
    private static final Pattern META_LINE = Pattern.compile("(?im)^\\s*versionCode\\s*[:：]\\s*\\d+\\s*$");
    private static final Pattern APK_MIRROR = Pattern.compile("(?i)<!--\\s*apkMirror\\s*[:：]\\s*(https?://[^\\s>]+)\\s*-->|apkMirror\\s*[:：]\\s*(https?://\\S+)");
    private static final Pattern META_MIRROR = Pattern.compile("(?i)<!--\\s*apkMirror\\s*[:：]\\s*\\S+\\s*-->");
    private static final Pattern META_MIRROR_LINE = Pattern.compile("(?im)^\\s*apkMirror\\s*[:：]\\s*\\S+\\s*$");
    private static final Pattern LANG_MARKER = Pattern.compile("(?i)<!--\\s*lang\\s*:\\s*(zh|en)\\s*-->");

    public interface Callback {
        void onResult(Info info, String str);
    }

    public static final class Info {
        public final String apkFallbackUrl;
        public final String apkUrl;
        public final String changelog;
        public final String changelogEn;
        public final int versionCode;
        public final String versionName;

        Info(int versionCode, String versionName, String apkUrl, String apkFallbackUrl,
             String changelog, String changelogEn) {
            this.versionCode = versionCode;
            this.versionName = versionName;
            this.apkUrl = apkUrl;
            this.apkFallbackUrl = apkFallbackUrl;
            this.changelog = changelog;
            this.changelogEn = changelogEn;
        }

        public String changelogFor(boolean chinese) {
            if (chinese) {
                return changelog;
            }
            return changelogEn == null || changelogEn.trim().isEmpty() ? changelog : changelogEn;
        }
    }

    private UpdateChecker() {
    }

    public static void check(Context ctx, final Callback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String json = UpdateChecker.fetch(UpdateChecker.API_URL);
                    final Info info = UpdateChecker.parse(json);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(info, null);
                        }
                    });
                } catch (Throwable t) {
                    final String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(null, msg);
                        }
                    });
                }
            }
        }, "update-check").start();
    }

    private static String fetch(String urlStr) throws Exception {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            conn.setRequestProperty("Accept-Encoding", "gzip");
            int code = conn.getResponseCode();
            InputStream raw = code == 200 ? conn.getInputStream() : conn.getErrorStream();
            if (raw == null) {
                throw new IllegalStateException("HTTP " + code);
            }
            String enc = conn.getContentEncoding();
            in = (enc == null || !enc.toLowerCase(Locale.US).contains("gzip"))
                    ? raw : new GZIPInputStream(raw);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            while (true) {
                int n = in.read(buf);
                if (n <= 0) {
                    break;
                }
                total += n;
                if (total > MAX_BYTES) {
                    throw new IllegalStateException("GitHub Release response is too large");
                }
                out.write(buf, 0, n);
            }
            String text = new String(out.toByteArray(), "UTF-8");
            if (code != 200) {
                String detail = null;
                try {
                    detail = new JSONObject(text).optString("message", "");
                } catch (Throwable ignored) {
                }
                throw new IllegalStateException("HTTP " + code
                        + ((detail == null || detail.trim().isEmpty()) ? "" : " (" + detail.trim() + ")"));
            }
            return text;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    static Info parse(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new IllegalStateException("GitHub Release response is empty");
        }
        try {
            JSONObject root = new JSONObject(json);
            if (!root.has("tag_name") && root.has("message")) {
                String msg = root.optString("message", "").trim();
                throw new IllegalStateException(msg.isEmpty() ? "GitHub API error" : msg);
            }
            String tag = root.optString("tag_name", "").trim();
            if (tag.isEmpty()) {
                throw new IllegalStateException("Missing tag_name in GitHub Release");
            }
            String versionName = tag;
            if (versionName.startsWith("v") || versionName.startsWith("V")) {
                versionName = versionName.substring(1);
            }
            if (versionName.trim().isEmpty()) {
                versionName = tag;
            }
            String body = root.optString("body", "");
            int versionCode = -1;
            Matcher vm = VERSION_CODE.matcher(body);
            if (vm.find()) {
                String digits = vm.group(1) != null ? vm.group(1) : vm.group(2);
                try {
                    versionCode = Integer.parseInt(digits);
                } catch (NumberFormatException ignored) {
                }
            }
            if (versionCode <= 0) {
                throw new IllegalStateException("Missing versionCode in GitHub Release");
            }
            String apkUrl = null;
            JSONArray assets = root.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) {
                        continue;
                    }
                    String lower = asset.optString("name", "").toLowerCase(Locale.US);
                    if (!lower.endsWith(".apk")) {
                        continue;
                    }
                    String url = asset.optString("browser_download_url", "");
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        boolean preferred = lower.startsWith("tvoverlay-");
                        if (apkUrl == null || preferred) {
                            apkUrl = url;
                            if (preferred) {
                                break;
                            }
                        }
                    }
                }
            }
            if (apkUrl == null) {
                throw new IllegalStateException("Missing APK asset in GitHub Release");
            }
            String apkFallbackUrl = null;
            Matcher fm = APK_MIRROR.matcher(body);
            if (fm.find()) {
                String m = fm.group(1) != null ? fm.group(1) : fm.group(2);
                apkFallbackUrl = m == null ? null : m.trim();
            }
            String[] logs = splitBilingual(body);
            return new Info(versionCode, versionName, apkUrl, apkFallbackUrl,
                    cleanChangelog(logs[0]), cleanChangelog(logs[1]));
        } catch (JSONException e) {
            throw new IllegalStateException("Failed to parse GitHub Release JSON");
        }
    }

    /** Returns {zh, en}; releases without lang markers keep the same body for both. */
    private static String[] splitBilingual(String body) {
        if (body == null) {
            return new String[]{"", ""};
        }
        Matcher m = LANG_MARKER.matcher(body);
        List<String> langs = new ArrayList<>();
        List<String> segments = new ArrayList<>();
        String preamble = null;
        int prevEnd = 0;
        String current = null;
        while (m.find()) {
            if (preamble == null) {
                preamble = body.substring(0, m.start());
            } else if (current != null) {
                segments.add(body.substring(prevEnd, m.start()));
                langs.add(current);
            }
            current = m.group(1).toLowerCase(Locale.US);
            prevEnd = m.end();
        }
        if (current == null) {
            return new String[]{body, body};
        }
        segments.add(body.substring(prevEnd));
        langs.add(current);
        String zh = null;
        String en = null;
        String pre = preamble == null ? "" : preamble.trim();
        for (int i = 0; i < langs.size(); i++) {
            String sec = segments.get(i).trim();
            if (!pre.isEmpty()) {
                sec = pre + "\n\n" + sec;
            }
            if ("zh".equals(langs.get(i)) && zh == null) {
                zh = sec;
            } else if ("en".equals(langs.get(i)) && en == null) {
                en = sec;
            }
        }
        if (zh == null && en == null) {
            return new String[]{body, body};
        }
        if (zh == null) {
            zh = en;
        }
        if (en == null) {
            en = zh;
        }
        return new String[]{zh, en};
    }

    private static String cleanChangelog(String s) {
        String c = META_COMMENT.matcher(s).replaceAll("");
        c = META_MIRROR.matcher(c).replaceAll("");
        c = META_MIRROR_LINE.matcher(c).replaceAll("");
        c = META_LINE.matcher(c).replaceAll("");
        return c.replaceAll("(?m)\\n{3,}", "\n\n").trim();
    }
}