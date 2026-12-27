package com.tv.overlay;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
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

    public interface Callback {
        void onResult(Info info, String str);
    }

    public static final class Info {
        public final String apkFallbackUrl;
        public final String apkUrl;
        public final String changelog;
        public final int versionCode;
        public final String versionName;

        Info(int versionCode, String versionName, String apkUrl, String apkFallbackUrl, String changelog) {
            this.versionCode = versionCode;
            this.versionName = versionName;
            this.apkUrl = apkUrl;
            this.apkFallbackUrl = apkFallbackUrl;
            this.changelog = changelog;
        }
    }

    private UpdateChecker() {
    }

    public static void check(Context ctx, final Callback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() { // from class: com.tv.overlay.UpdateChecker.1
            @Override // java.lang.Runnable
            public void run() {
                try {
                    String json = UpdateChecker.fetch(UpdateChecker.API_URL);
                    final Info info = UpdateChecker.parse(json);
                    main.post(new Runnable() { // from class: com.tv.overlay.UpdateChecker.1.1
                        @Override // java.lang.Runnable
                        public void run() {
                            cb.onResult(info, null);
                        }
                    });
                } catch (Throwable t) {
                    final String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                    main.post(new Runnable() { // from class: com.tv.overlay.UpdateChecker.1.2
                        @Override // java.lang.Runnable
                        public void run() {
                            cb.onResult(null, msg);
                        }
                    });
                }
            }
        }, "update-check").start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String fetch(String urlStr) throws Exception {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            HttpURLConnection conn2 = (HttpURLConnection) new URL(urlStr).openConnection();
            conn2.setConnectTimeout(10000);
            conn2.setReadTimeout(15000);
            conn2.setInstanceFollowRedirects(true);
            conn2.setRequestProperty("User-Agent", UA);
            conn2.setRequestProperty("Accept", "application/vnd.github+json");
            conn2.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            conn2.setRequestProperty("Accept-Encoding", "gzip");
            int code = conn2.getResponseCode();
            InputStream raw = code == 200 ? conn2.getInputStream() : conn2.getErrorStream();
            if (raw == null) {
                throw new IllegalStateException("HTTP " + code);
            }
            String enc = conn2.getContentEncoding();
            InputStream in2 = (enc == null || !enc.toLowerCase(Locale.US).contains("gzip")) ? raw : new GZIPInputStream(raw);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            while (true) {
                int n = in2.read(buf);
                if (n > 0) {
                    total += n;
                    if (total > MAX_BYTES) {
                        throw new IllegalStateException("GitHub Release 响应过大");
                    }
                    out.write(buf, 0, n);
                } else {
                    String text = new String(out.toByteArray(), "UTF-8");
                    if (code != 200) {
                        String detail = null;
                        try {
                            detail = new JSONObject(text).optString("message", "");
                        } catch (Throwable th) {
                        }
                        throw new IllegalStateException(((detail == null || detail.trim().isEmpty()) ? new StringBuilder().append("HTTP ").append(code) : new StringBuilder().append("HTTP ").append(code).append("（").append(detail.trim()).append("）")).toString());
                    }
                    if (in2 != null) {
                        try {
                            in2.close();
                        } catch (Throwable th2) {
                        }
                    }
                    if (conn2 != null) {
                        conn2.disconnect();
                    }
                    return text;
                }
            }
        } catch (Throwable th3) {
            if (0 != 0) {
                try {
                    in.close();
                } catch (Throwable th4) {
                }
            }
            if (0 == 0) {
                throw th3;
            }
            conn.disconnect();
            throw th3;
        }
    }

    static Info parse(String json) {
        int versionCode;
        String apkUrl;
        String apkFallbackUrl;
        if (json != null && !json.trim().isEmpty()) {
            try {
                JSONObject root = new JSONObject(json);
                if (!root.has("tag_name") && root.has("message")) {
                    String msg = root.optString("message", "").trim();
                    throw new IllegalStateException(msg.isEmpty() ? "GitHub API 返回错误" : msg);
                }
                String tag = root.optString("tag_name", "").trim();
                if (tag.isEmpty()) {
                    throw new IllegalStateException("GitHub Release 缺少 tag_name");
                }
                String versionName = tag;
                if (versionName.startsWith("v") || versionName.startsWith("V")) {
                    versionName = versionName.substring(1);
                }
                if (versionName.trim().isEmpty()) {
                    versionName = tag;
                }
                String versionName2 = versionName;
                String body = root.optString("body", "");
                Matcher vm = VERSION_CODE.matcher(body);
                if (vm.find()) {
                    String digits = vm.group(1) != null ? vm.group(1) : vm.group(2);
                    try {
                        int versionCode2 = Integer.parseInt(digits);
                        versionCode = versionCode2;
                    } catch (NumberFormatException e) {
                        versionCode = -1;
                    }
                } else {
                    versionCode = -1;
                }
                if (versionCode <= 0) {
                    throw new IllegalStateException("GitHub Release 缺少 versionCode");
                }
                String apkUrl2 = null;
                JSONArray assets = root.optJSONArray("assets");
                if (assets == null) {
                    apkUrl = null;
                } else {
                    int i = 0;
                    while (true) {
                        if (i >= assets.length()) {
                            apkUrl = apkUrl2;
                            break;
                        }
                        JSONObject asset = assets.optJSONObject(i);
                        if (asset != null) {
                            String name = asset.optString("name", "");
                            String lower = name.toLowerCase(Locale.US);
                            if (lower.endsWith(".apk")) {
                                String url = asset.optString("browser_download_url", "");
                                if (url.startsWith("https://") || url.startsWith("http://")) {
                                    boolean preferred = lower.startsWith("tvoverlay-");
                                    if (apkUrl2 == null || preferred) {
                                        apkUrl2 = url;
                                        if (preferred) {
                                            apkUrl = apkUrl2;
                                            break;
                                        }
                                    }
                                }
                            }
                        }
                        i++;
                    }
                }
                if (apkUrl == null) {
                    throw new IllegalStateException("GitHub Release 缺少 APK 附件");
                }
                Matcher fm = APK_MIRROR.matcher(body);
                if (!fm.find()) {
                    apkFallbackUrl = null;
                } else {
                    String apkFallbackUrl2 = fm.group(1) != null ? fm.group(1) : fm.group(2);
                    if (apkFallbackUrl2 != null) {
                        apkFallbackUrl2 = apkFallbackUrl2.trim();
                    }
                    apkFallbackUrl = apkFallbackUrl2;
                }
                String changelog = META_COMMENT.matcher(body).replaceAll("");
                return new Info(versionCode, versionName2, apkUrl, apkFallbackUrl, META_LINE.matcher(META_MIRROR_LINE.matcher(META_MIRROR.matcher(changelog).replaceAll("")).replaceAll("")).replaceAll("").replaceAll("(?m)\\n{3,}", "\n\n").trim());
            } catch (JSONException e2) {
                throw new IllegalStateException("GitHub Release JSON 解析失败");
            }
        }
        throw new IllegalStateException("GitHub Release 返回为空");
    }
}
