package com.tv.overlay;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;
import android.widget.Toast;

/* JADX INFO: loaded from: classes.dex */
public class UpdateInstallReceiver extends BroadcastReceiver {
    public static final String ACTION_INSTALL_RESULT = "com.tv.overlay.INSTALL_RESULT";
    static final String EXTRA_SESSION_ID = "session_id";

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null || !ACTION_INSTALL_RESULT.equals(intent.getAction()) || Build.VERSION.SDK_INT < 21) {
            return;
        }
        Context app = context.getApplicationContext();
        Context ui = L10n.localized(context);
        int status = intent.getIntExtra("android.content.pm.extra.STATUS", 1);
        String message = intent.getStringExtra("android.content.pm.extra.STATUS_MESSAGE");
        if (status == -1) {
            Intent confirm = (Intent) intent.getParcelableExtra("android.intent.extra.INTENT");
            if (confirm != null) {
                confirm.addFlags(268435456);
                try {
                    context.startActivity(confirm);
                    return;
                } catch (Throwable t) {
                    Log.w("TVOverlay", "session confirm UI unavailable; fallback to legacy installer", t);
                    abandonSession(app, intent);
                    UpdateInstaller.openLegacyInstaller(context, UpdateInstaller.updateFile(app));
                    return;
                }
            }
            abandonSession(app, intent);
            UpdateInstaller.openLegacyInstaller(context, UpdateInstaller.updateFile(app));
            return;
        }
        if (status == 0) {
            Toast.makeText(ui, ui.getString(R.string.update_installed), 1).show();
        } else if (status == 3) {
            Toast.makeText(ui, ui.getString(R.string.update_install_aborted), 1).show();
        } else {
            String detail = (message == null || message.length() == 0) ? "status " + status : message;
            Toast.makeText(ui, ui.getString(R.string.update_install_status_failed_fmt, detail), 1).show();
        }
    }

    private static void abandonSession(Context app, Intent intent) {
        int id;
        if (Build.VERSION.SDK_INT >= 21 && (id = intent.getIntExtra(EXTRA_SESSION_ID, -1)) >= 0) {
            try {
                app.getPackageManager().getPackageInstaller().abandonSession(id);
            } catch (Throwable th) {
            }
        }
    }
}
