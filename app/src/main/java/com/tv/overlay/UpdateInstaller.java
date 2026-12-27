package com.tv.overlay;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/* JADX INFO: loaded from: classes.dex */
final class UpdateInstaller {
    static final String APK_NAME = "TVOverlay-update.apk";
    static final String AUTHORITY = "com.tv.overlay.apkprovider";
    static final String PROXY_FAST_BASE = "https://ghfast.top/";
    static final String PROXY_ORG_BASE = "https://gh-proxy.org/";
    static final String PROXY_FAST_HOST = "ghfast.top";
    static final String PROXY_ORG_HOST = "gh-proxy.org";
    private static final long MAX_BYTES = 104857600L;

    static final int SOURCE_GITHUB = 0;
    static final int SOURCE_PROXY = 1;

    static final class Source {
        final int kind;
        final String label;
        final String url;

        Source(int kind, String label, String url) {
            this.kind = kind;
            this.label = label;
            this.url = url;
        }
    }

    static final class DownloadTask {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private volatile HttpURLConnection conn;

        void cancel() {
            cancelled.set(true);
            HttpURLConnection c = conn;
            if (c != null) {
                try {
                    c.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }

        boolean isCancelled() {
            return cancelled.get();
        }
    }

    interface DownloadListener {
        void onSource(Source source);

        void onProgress(long downloaded, long total, long speedBps);

        void onVerifying();

        void onDone(File file, String error);

        void onCancelled();
    }

    private static final class CancelledException extends Exception {
        CancelledException() {
            super("cancelled");
        }
    }

    private static final class VerifyFailed extends Exception {
        VerifyFailed(String message) {
            super(message);
        }
    }

    private UpdateInstaller() {
    }

    static File updateFile(Context ctx) {
        File dir = new File(ctx.getCacheDir(), "update");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return new File(dir, APK_NAME);
    }

    static boolean canInstall(Context ctx) {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                return ctx.getPackageManager().canRequestPackageInstalls();
            } catch (Throwable th) {
                return false;
            }
        }
        return true;
    }

    static void openInstallPermissionSettings(Context ctx) {
        if (Build.VERSION.SDK_INT >= 26) {
            Intent i = new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES", Uri.parse("package:" + ctx.getPackageName()));
            i.addFlags(268435456);
            ctx.startActivity(i);
            return;
        }
        try {
            Intent i2 = new Intent("android.settings.SECURITY_SETTINGS");
            i2.addFlags(268435456);
            ctx.startActivity(i2);
        } catch (Throwable ignored) {
        }
    }

    static DownloadTask download(Context ctx, List<Source> sources, DownloadListener listener) {
        final Context appStore = ctx.getApplicationContext();
        final Context app = L10n.localized(ctx);
        final Handler main = new Handler(Looper.getMainLooper());
        final DownloadTask task = new DownloadTask();
        final List<Source> queue = new ArrayList<>(sources);
        new Thread(new Runnable() {
            @Override
            public void run() {
                File dst = UpdateInstaller.updateFile(appStore);
                List<String> errors = new ArrayList<>();
                for (final Source src : queue) {
                    if (task.isCancelled()) {
                        postCancelled(main, listener);
                        return;
                    }
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            listener.onSource(src);
                        }
                    });
                    try {
                        UpdateInstaller.attempt(app, src, dst, task, listener, main);
                        final File out = dst;
                        main.post(new Runnable() {
                            @Override
                            public void run() {
                                listener.onDone(out, null);
                            }
                        });
                        return;
                    } catch (CancelledException ce) {
                        UpdateInstaller.deleteQuietly(dst);
                        UpdateInstaller.deleteQuietly(new File(dst.getAbsolutePath() + ".part"));
                        postCancelled(main, listener);
                        return;
                    } catch (VerifyFailed vf) {
                        final String msg = vf.getMessage();
                        main.post(new Runnable() {
                            @Override
                            public void run() {
                                listener.onDone(null, msg);
                            }
                        });
                        return;
                    } catch (Throwable t) {
                        if (task.isCancelled()) {
                            UpdateInstaller.deleteQuietly(dst);
                            UpdateInstaller.deleteQuietly(new File(dst.getAbsolutePath() + ".part"));
                            postCancelled(main, listener);
                            return;
                        }
                        errors.add(src.label + ": " + UpdateInstaller.describe(t));
                    }
                }
                final String detail = errors.isEmpty() ? "unknown error" : join(errors, "\n");
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        listener.onDone(null, detail);
                    }
                });
            }
        }, "update-download").start();
        return task;
    }

    private static void postCancelled(Handler main, final DownloadListener listener) {
        main.post(new Runnable() {
            @Override
            public void run() {
                listener.onCancelled();
            }
        });
    }

    private static void deleteQuietly(File f) {
        if (f != null && f.exists()) {
            try {
                f.delete();
            } catch (Throwable ignored) {
            }
        }
    }

    private static String join(List<String> items, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                sb.append(sep);
            }
            sb.append(items.get(i));
        }
        return sb.toString();
    }

    private static String describe(Throwable t) {
        if (t == null) {
            return "unknown error";
        }
        String m = t.getMessage();
        if (m == null || m.trim().isEmpty()) {
            return t.getClass().getSimpleName();
        }
        return m;
    }

    private static long contentLength(HttpURLConnection conn) {
        String h = conn.getHeaderField("Content-Length");
        if (h == null) {
            return -1L;
        }
        try {
            return Long.parseLong(h.trim());
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    private static void attempt(Context app, final Source src, File dst, final DownloadTask task,
                                final DownloadListener listener, final Handler main)
            throws Exception {
        File tmp = new File(dst.getAbsolutePath() + ".part");
        deleteQuietly(tmp);
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            conn = (HttpURLConnection) new URL(src.url).openConnection();
            task.conn = conn;
            conn.setConnectTimeout(src.kind == SOURCE_GITHUB ? 10000 : 15000);
            conn.setReadTimeout(src.kind == SOURCE_GITHUB ? 15000 : 30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Mobile Safari/537.36 TVOverlay");
            conn.setRequestProperty("Accept", "*/*");
            conn.setRequestProperty("Accept-Encoding", "identity");
            int code = conn.getResponseCode();
            if (code != 200) {
                throw new IllegalStateException("HTTP " + code);
            }
            long total = contentLength(conn);
            if (total > MAX_BYTES) {
                throw new IllegalStateException(app.getString(R.string.update_too_large));
            }
            in = conn.getInputStream();
            out = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            long done = 0;
            long start = SystemClock.elapsedRealtime();
            long sampleTime = start;
            long sampleBytes = 0;
            long lastPost = 0;
            long speed = 0;
            long lastPercent = -2;
            main.post(new Runnable() {
                @Override
                public void run() {
                    listener.onProgress(0, -1, 0);
                }
            });
            while (true) {
                int n = in.read(buf);
                if (n <= 0) {
                    break;
                }
                if (task.isCancelled()) {
                    throw new CancelledException();
                }
                out.write(buf, 0, n);
                done += n;
                if (done > MAX_BYTES) {
                    throw new IllegalStateException(app.getString(R.string.update_too_large));
                }
                long now = SystemClock.elapsedRealtime();
                long dt = now - sampleTime;
                if (dt >= 350) {
                    long inst = (done - sampleBytes) * 1000L / Math.max(1L, dt);
                    speed = speed <= 0 ? inst : (speed * 2 + inst) / 3;
                    sampleBytes = done;
                    sampleTime = now;
                } else if (speed <= 0) {
                    speed = done * 1000L / Math.max(1L, now - start);
                }
                long pct = total > 0 ? done * 100L / total : -1;
                if (now - lastPost >= 90 || pct != lastPercent) {
                    lastPost = now;
                    lastPercent = pct;
                    final long fd = done;
                    final long ft = total;
                    final long fs = speed;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            listener.onProgress(fd, ft, fs);
                        }
                    });
                }
            }
            try {
                out.flush();
            } catch (Throwable ignored) {
            }
            try {
                out.close();
            } catch (Throwable ignored) {
            }
            out = null;
            try {
                in.close();
            } catch (Throwable ignored) {
            }
            in = null;
            try {
                conn.disconnect();
            } catch (Throwable ignored) {
            }
            conn = null;
            task.conn = null;
            if (task.isCancelled()) {
                throw new CancelledException();
            }
            if (done <= 0) {
                throw new IllegalStateException("HTTP 200 (empty body)");
            }
            if (total > 0 && done != total) {
                throw new IllegalStateException("incomplete download (" + done + "/" + total + ")");
            }
            deleteQuietly(dst);
            if (!tmp.renameTo(dst)) {
                throw new IllegalStateException(app.getString(R.string.update_save_failed));
            }
            final long finalDone = done;
            final long finalTotal = total > 0 ? total : done;
            final long finalSpeed = speed;
            main.post(new Runnable() {
                @Override
                public void run() {
                    listener.onProgress(finalDone, finalTotal, finalSpeed);
                }
            });
            main.post(new Runnable() {
                @Override
                public void run() {
                    listener.onVerifying();
                }
            });
            String err = verify(app, dst);
            if (err != null) {
                deleteQuietly(dst);
                throw new VerifyFailed(err);
            }
        } catch (VerifyFailed vf) {
            throw vf;
        } catch (CancelledException ce) {
            throw ce;
        } catch (Throwable t) {
            if (task.isCancelled()) {
                throw new CancelledException();
            }
            throw t;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Throwable ignored) {
                }
            }
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
            task.conn = null;
            deleteQuietly(tmp);
        }
    }

    static String verify(Context ctx, File file) {
        try {
            PackageManager pm = ctx.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28 ? 134217728 : 64;
            PackageInfo info = pm.getPackageArchiveInfo(file.getAbsolutePath(), flags);
            if (info == null) {
                return ctx.getString(R.string.update_verify_parse);
            }
            if (!ctx.getPackageName().equals(info.packageName)) {
                return ctx.getString(R.string.update_verify_package);
            }
            try {
                PackageInfo cur = pm.getPackageInfo(ctx.getPackageName(), flags);
                long curCode = versionCodeOf(cur);
                long newCode = versionCodeOf(info);
                if (newCode <= curCode) {
                    return ctx.getString(R.string.update_verify_version);
                }
                byte[] a = firstCert(cur);
                byte[] b = firstCert(info);
                if (a != null && b != null) {
                    if (!MessageDigest.isEqual(a, b)) {
                        return ctx.getString(R.string.update_verify_signature);
                    }
                    return null;
                }
                return ctx.getString(R.string.update_verify_no_signature);
            } catch (Throwable th) {
                return ctx.getString(R.string.update_verify_current);
            }
        } catch (Throwable t) {
            return ctx.getString(R.string.update_verify_failed_fmt, describe(t));
        }
    }

    static long versionCodeOf(PackageInfo info) {
        if (Build.VERSION.SDK_INT >= 28) {
            return Api28.versionCode(info);
        }
        return info.versionCode;
    }

    private static byte[] firstCert(PackageInfo info) {
        if (Build.VERSION.SDK_INT >= 28) {
            return Api28.firstCert(info);
        }
        if (info.signatures == null || info.signatures.length <= 0) {
            return null;
        }
        return info.signatures[0].toByteArray();
    }

    private static final class Api28 {
        private Api28() {
        }

        static long versionCode(PackageInfo info) {
            return info.getLongVersionCode();
        }

        static byte[] firstCert(PackageInfo info) {
            SigningInfo si = info.signingInfo;
            if (si == null) {
                return null;
            }
            Signature[] arr = si.hasMultipleSigners() ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
            if (arr == null || arr.length <= 0) {
                return null;
            }
            return arr[0].toByteArray();
        }
    }

    static void install(Context ctx) {
        File file = updateFile(ctx);
        if (!file.exists()) {
            Toast.makeText(ctx, R.string.update_file_missing, 0).show();
        } else if (Build.VERSION.SDK_INT >= 28 && Api28Install.install(ctx)) {
            Toast.makeText(ctx, R.string.update_installing, 1).show();
        } else {
            openLegacyInstaller(ctx, file);
        }
    }

    static void openLegacyInstaller(Context ctx, File file) {
        Uri uri;
        if (Build.VERSION.SDK_INT >= 24) {
            uri = new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(APK_NAME).build();
        } else {
            uri = Uri.fromFile(file);
        }
        Intent i = new Intent("android.intent.action.VIEW");
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(268435457);
        try {
            ctx.startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(ctx, ctx.getString(R.string.update_install_failed_fmt, describe(t)), 1).show();
        }
    }

    private static final class Api28Install {
        private Api28Install() {
        }

        static boolean install(Context ctx) {
            File file = updateFile(ctx);
            if (!file.exists()) return false;
            PackageInstaller installer = null;
            PackageInstaller.Session session = null;
            int id = -1;
            try {
                installer = ctx.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params =
                        new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(ctx.getPackageName());
                if (Build.VERSION.SDK_INT >= 33) {
                    params.setPackageSource(PackageInstaller.PACKAGE_SOURCE_OTHER);
                }
                if (Build.VERSION.SDK_INT >= 31) {
                    params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                }
                id = installer.createSession(params);
                session = installer.openSession(id);
                InputStream in = new FileInputStream(file);
                OutputStream out = null;
                try {
                    out = session.openWrite(APK_NAME, 0, file.length());
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    session.fsync(out);
                } finally {
                    if (out != null) {
                        try {
                            out.close();
                        } catch (Throwable ignored) {
                        }
                    }
                    try {
                        in.close();
                    } catch (Throwable ignored) {
                    }
                }
                Intent result = new Intent(ctx, UpdateInstallReceiver.class);
                result.setAction(UpdateInstallReceiver.ACTION_INSTALL_RESULT);
                result.putExtra(UpdateInstallReceiver.EXTRA_SESSION_ID, id);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 31) {
                    flags |= PendingIntent.FLAG_MUTABLE;
                }
                PendingIntent pi = PendingIntent.getBroadcast(ctx, id, result, flags);
                session.commit(pi.getIntentSender());
                return true;
            } catch (Throwable t) {
                Log.w("TVOverlay", "session install failed; fallback to installer", t);
                if (installer != null && id >= 0) {
                    try {
                        installer.abandonSession(id);
                    } catch (Throwable ignored) {
                    }
                }
                return false;
            } finally {
                if (session != null) {
                    try {
                        session.close();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
    }
}