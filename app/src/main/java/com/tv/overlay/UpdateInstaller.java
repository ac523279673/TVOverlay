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

/* JADX INFO: loaded from: classes.dex */
final class UpdateInstaller {
    static final String APK_NAME = "TVOverlay-update.apk";
    static final String AUTHORITY = "com.tv.overlay.apkprovider";

    interface Callback {
        void onDone(File file, String str);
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
        } catch (Throwable th) {
        }
    }

    static void download(Context ctx, final String url, final String fallbackUrl, final Callback cb) {
        final Context app = ctx.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() { // from class: com.tv.overlay.UpdateInstaller.1
            @Override // java.lang.Runnable
            public void run() {
                File dst = UpdateInstaller.updateFile(app);
                try {
                    UpdateInstaller.fetchAndVerify(app, url, dst, 8000, 15000);
                    UpdateInstaller.postDone(main, cb, dst, null);
                } catch (Throwable firstError) {
                    String fallback = fallbackUrl == null ? null : fallbackUrl.trim();
                    if (fallback != null && !fallback.isEmpty() && !fallback.equals(url)) {
                        try {
                            UpdateInstaller.fetchAndVerify(app, fallback, dst, 15000, 30000);
                            UpdateInstaller.postDone(main, cb, dst, null);
                            return;
                        } catch (Throwable t) {
                            UpdateInstaller.postDone(main, cb, null, UpdateInstaller.describe(firstError) + "；备用源：" + UpdateInstaller.describe(t));
                            return;
                        }
                    }
                    UpdateInstaller.postDone(main, cb, null, UpdateInstaller.describe(firstError));
                }
            }
        }, "update-download").start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String describe(Throwable t) {
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void postDone(Handler main, final Callback cb, final File file, final String error) {
        main.post(new Runnable() { // from class: com.tv.overlay.UpdateInstaller.2
            @Override // java.lang.Runnable
            public void run() {
                cb.onDone(file, error);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Code duplicated, block: B:72:0x0119  */
    /* JADX WARN: Code duplicated, block: B:75:0x0122  */
    /* JADX WARN: Code duplicated, block: B:83:0x0112 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:91:0x010b A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:98:? A[SYNTHETIC] */
    public static void fetchAndVerify(Context app, String url, File dst, int connectTimeout, int readTimeout) throws Exception {
        Throwable th;
        File tmp = new File(dst.getAbsolutePath() + ".part");
        if (tmp.exists()) {
            tmp.delete();
        }
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                try {
                    conn.setConnectTimeout(connectTimeout);
                    try {
                        conn.setReadTimeout(readTimeout);
                        conn.setInstanceFollowRedirects(true);
                        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Mobile Safari/537.36");
                        int code = conn.getResponseCode();
                        try {
                            if (code != 200) {
                                throw new IllegalStateException("HTTP " + code);
                            }
                            InputStream in2 = conn.getInputStream();
                            FileOutputStream out2 = new FileOutputStream(tmp);
                            byte[] buf = new byte[16384];
                            long total = 0;
                            do {
                                int n = in2.read(buf);
                                if (n > 0) {
                                    out2.write(buf, 0, n);
                                    total += (long) n;
                                } else {
                                    out2.flush();
                                    out2.close();
                                    FileOutputStream out3 = null;
                                    in2.close();
                                    InputStream in3 = null;
                                    if (dst.exists()) {
                                        dst.delete();
                                    }
                                    if (!tmp.renameTo(dst)) {
                                        throw new IllegalStateException("保存安装包失败");
                                    }
                                    String err = verify(app, dst);
                                    if (err != null) {
                                        dst.delete();
                                        throw new IllegalStateException(err);
                                    }
                                    if (0 != 0) {
                                        try {
                                            out3.close();
                                        } catch (Throwable th2) {
                                        }
                                    }
                                    if (0 != 0) {
                                        try {
                                            in3.close();
                                        } catch (Throwable th3) {
                                        }
                                    }
                                    if (conn != null) {
                                        conn.disconnect();
                                    }
                                    if (tmp.exists()) {
                                        tmp.delete();
                                        return;
                                    }
                                    return;
                                }
                            } while (total <= 104857600);
                            throw new IllegalStateException("安装包过大");
                        } catch (Throwable th4) {
                            th = th4;
                            th = th;
                            if (0 != 0) {
                                try {
                                    out.close();
                                } catch (Throwable th5) {
                                }
                            }
                            if (0 != 0) {
                                try {
                                    in.close();
                                } catch (Throwable th6) {
                                }
                            }
                            if (conn != null) {
                                conn.disconnect();
                            }
                            if (!tmp.exists()) {
                                throw th;
                            }
                            tmp.delete();
                            throw th;
                        }
                    } catch (Throwable th7) {
                        th = th7;
                    }
                } catch (Throwable th8) {
                    th = th8;
                    th = th;
                    if (0 != 0) {
                        out.close();
                    }
                    if (0 != 0) {
                        in.close();
                    }
                    if (conn != null) {
                        conn.disconnect();
                    }
                    if (!tmp.exists()) {
                        throw th;
                    }
                    tmp.delete();
                    throw th;
                }
            } catch (Throwable th9) {
                th = th9;
                th = th;
                if (0 != 0) {
                    out.close();
                }
                if (0 != 0) {
                    in.close();
                }
                if (conn != null) {
                    conn.disconnect();
                }
                if (!tmp.exists()) {
                    throw th;
                }
                tmp.delete();
                throw th;
            }
        } catch (Throwable th10) {
            th = th10;
        }
    }

    static String verify(Context ctx, File file) {
        int flags;
        try {
            PackageManager pm = ctx.getPackageManager();
            if (Build.VERSION.SDK_INT >= 28) {
                flags = 134217728;
            } else {
                flags = 64;
            }
            PackageInfo info = pm.getPackageArchiveInfo(file.getAbsolutePath(), flags);
            if (info == null) {
                return "安装包无法解析";
            }
            if (!ctx.getPackageName().equals(info.packageName)) {
                return "安装包包名不匹配";
            }
            try {
                PackageInfo cur = pm.getPackageInfo(ctx.getPackageName(), flags);
                long curCode = versionCodeOf(cur);
                long newCode = versionCodeOf(info);
                if (newCode <= curCode) {
                    return "安装包版本不比当前新";
                }
                byte[] a = firstCert(cur);
                byte[] b = firstCert(info);
                if (a != null && b != null) {
                    if (!MessageDigest.isEqual(a, b)) {
                        return "安装包签名与当前应用不一致，无法直接覆盖更新";
                    }
                    return null;
                }
                return "安装包缺少签名信息";
            } catch (Throwable th) {
                return "读取当前版本信息失败";
            }
        } catch (Throwable t) {
            return "校验安装包失败：" + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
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
            Toast.makeText(ctx, ctx.getString(R.string.update_install_failed_fmt, t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()), 1).show();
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
