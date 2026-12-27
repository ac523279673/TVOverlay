package com.tv.overlay;

import android.content.Context;
import android.os.Build;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.Charset;
import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuBinderWrapper;

/* JADX INFO: loaded from: classes.dex */
final class ShizukuBridge {
    static final int REQUEST_CODE = 20261224;
    private static boolean initialized;

    private ShizukuBridge() {
    }

    static void init(Context context) {
        if (Build.VERSION.SDK_INT < 24 || initialized) {
            return;
        }
        initialized = true;
        try {
            Shizuku.addBinderReceivedListenerSticky(new Shizuku.OnBinderReceivedListener() { // from class: com.tv.overlay.ShizukuBridge.1
                @Override // rikka.shizuku.Shizuku.OnBinderReceivedListener
                public void onBinderReceived() {
                    ShizukuController.onBinderChanged();
                }
            });
            Shizuku.addBinderDeadListener(new Shizuku.OnBinderDeadListener() { // from class: com.tv.overlay.ShizukuBridge.2
                @Override // rikka.shizuku.Shizuku.OnBinderDeadListener
                public void onBinderDead() {
                    ShizukuController.onBinderChanged();
                }
            });
            Shizuku.addRequestPermissionResultListener(new Shizuku.OnRequestPermissionResultListener() { // from class: com.tv.overlay.ShizukuBridge.3
                @Override // rikka.shizuku.Shizuku.OnRequestPermissionResultListener
                public void onRequestPermissionResult(int requestCode, int grantResult) {
                    if (requestCode == ShizukuBridge.REQUEST_CODE) {
                        ShizukuController.onPermissionResult(grantResult == 0);
                    }
                }
            });
        } catch (Throwable th) {
        }
    }

    static int status() {
        try {
            if (!Shizuku.pingBinder()) {
                return 1;
            }
            if (Shizuku.checkSelfPermission() == 0) {
                return 3;
            }
            return 2;
        } catch (Throwable th) {
            return 1;
        }
    }

    static void requestPermission() {
        Shizuku.requestPermission(REQUEST_CODE);
    }

    static String info() {
        try {
            return !Shizuku.pingBinder() ? "binder=dead" : "binder=alive uid=" + Shizuku.getUid() + " serviceVersion=" + Shizuku.getVersion() + " clientApi=13.1.5";
        } catch (Throwable t) {
            return "error=" + t;
        }
    }

    static String exec(String script, int timeoutMs) throws RemoteException {
        IBinder binder;
        IShizukuService service;
        IRemoteProcess p;
        byte[] data;
        try {
            if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != 0 || (binder = Shizuku.getBinder()) == null || (service = IShizukuService.Stub.asInterface(new ShizukuBinderWrapper(binder))) == null || (p = service.newProcess(new String[]{"sh", "-c", script}, null, "/")) == null) {
                return null;
            }
            final ByteArrayOutputStream out = new ByteArrayOutputStream(16384);
            final InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(p.getInputStream());
            Thread reader = new Thread(new Runnable() { // from class: com.tv.overlay.ShizukuBridge.4
                @Override // java.lang.Runnable
                public void run() {
                    ShizukuBridge.drain(in, out);
                }
            }, "tvto-shizuku-reader");
            reader.setDaemon(true);
            reader.start();
            try {
                final InputStream err = new ParcelFileDescriptor.AutoCloseInputStream(p.getErrorStream());
                Thread errReader = new Thread(new Runnable() { // from class: com.tv.overlay.ShizukuBridge.5
                    @Override // java.lang.Runnable
                    public void run() {
                        ShizukuBridge.drain(err, null);
                    }
                }, "tvto-shizuku-err");
                errReader.setDaemon(true);
                errReader.start();
            } catch (Throwable th) {
            }
            boolean finished = false;
            try {
                finished = p.waitForTimeout(Math.max(500, timeoutMs), "MILLISECONDS");
            } catch (Throwable th2) {
            }
            if (!finished) {
                try {
                    p.destroy();
                } catch (Throwable th3) {
                }
                reader.join(400L);
                return null;
            }
            reader.join(800L);
            synchronized (out) {
                data = out.toByteArray();
            }
            return data.length == 0 ? "" : new String(data, Charset.forName("UTF-8"));
        } catch (Throwable th4) {
            return null;
        }
    }

    private static void drain(InputStream in, ByteArrayOutputStream out) {
        byte[] buf = new byte[8192];
        int total = 0;
        int maxBytes = 4 * 1024 * 1024;
        try {
            int n;
            while ((n = in.read(buf)) > 0) {
                if (out != null && total < maxBytes) {
                    int keep = Math.min(n, maxBytes - total);
                    synchronized (out) {
                        out.write(buf, 0, keep);
                    }
                    total += keep;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                in.close();
            } catch (Throwable ignored) {
            }
        }
    }
}
