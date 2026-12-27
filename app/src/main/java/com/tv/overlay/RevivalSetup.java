package com.tv.overlay;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.os.Build;
import android.os.UserManager;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;

/* JADX INFO: loaded from: classes.dex */
final class RevivalSetup {
    static final String ACCOUNT_NAME = "TV Overlay";
    static final String ACCOUNT_TYPE = "com.tv.overlay";
    static final String LEGACY_ACCOUNT_NAME = "TvTrafficOverlay";
    static final String NOTIFY_SERVICE_CLASS = "com.tv.overlay.OverlayNotificationListenerService";
    static final String SYNC_AUTHORITY = "settings";

    private RevivalSetup() {
    }

    static boolean isUserUnlocked(Context ctx) {
        if (Build.VERSION.SDK_INT < 24) {
            return true;
        }
        try {
            UserManager um = (UserManager) ctx.getSystemService("user");
            return um == null || um.isUserUnlocked();
        } catch (Throwable th) {
            return true;
        }
    }

    static boolean supportsKeepAlive() {
        return Build.VERSION.SDK_INT >= 23;
    }

    static void ensureSync(Context ctx) {
        if (ctx == null || !isUserUnlocked(ctx)) {
            return;
        }
        if (!supportsKeepAlive()) {
            clearSyncAccounts(ctx);
            return;
        }
        try {
            AccountManager am = AccountManager.get(ctx);
            Account account = null;
            Account[] list = am.getAccountsByType(ACCOUNT_TYPE);
            if (list != null) {
                for (Account a : list) {
                    if (a != null && ACCOUNT_NAME.equals(a.name)) {
                        account = a;
                        break;
                    }
                }
                if (account == null) {
                    for (Account a2 : list) {
                        if (a2 != null) {
                            if (LEGACY_ACCOUNT_NAME.equals(a2.name)) {
                                try {
                                    if (Build.VERSION.SDK_INT >= 22) {
                                        am.removeAccountExplicitly(a2);
                                    } else {
                                        am.removeAccount(a2, null, null);
                                    }
                                } catch (Throwable th) {
                                }
                            } else {
                                account = a2;
                                break;
                            }
                        }
                    }
                }
            }
            if (account == null) {
                Account fresh = new Account(ACCOUNT_NAME, ACCOUNT_TYPE);
                if (!am.addAccountExplicitly(fresh, null, null)) {
                    Account[] list2 = am.getAccountsByType(ACCOUNT_TYPE);
                    if (list2 != null) {
                        for (Account a3 : list2) {
                            if (a3 != null && ACCOUNT_NAME.equals(a3.name)) {
                                account = a3;
                                break;
                            }
                        }
                    }
                } else {
                    account = fresh;
                }
            }
            if (account == null) {
                return;
            }
            if (ContentResolver.getIsSyncable(account, SYNC_AUTHORITY) <= 0) {
                ContentResolver.setIsSyncable(account, SYNC_AUTHORITY, 1);
            }
            if (!ContentResolver.getSyncAutomatically(account, SYNC_AUTHORITY)) {
                ContentResolver.setSyncAutomatically(account, SYNC_AUTHORITY, true);
            }
        } catch (Throwable th2) {
        }
    }

    private static void clearSyncAccounts(Context ctx) {
        try {
            AccountManager am = AccountManager.get(ctx);
            Account[] list = am.getAccountsByType(ACCOUNT_TYPE);
            if (list == null) {
                return;
            }
            for (Account a : list) {
                if (a != null) {
                    try {
                        if (Build.VERSION.SDK_INT >= 22) {
                            am.removeAccountExplicitly(a);
                        } else {
                            am.removeAccount(a, null, null);
                        }
                    } catch (Throwable th) {
                    }
                }
            }
        } catch (Throwable th2) {
        }
    }

    static boolean isNotificationAccessGranted(Context ctx) {
        if (ctx == null || !supportsNotificationListener()) {
            return false;
        }
        try {
            String flat = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
            if (flat != null && !flat.isEmpty()) {
                String full = ctx.getPackageName() + "/" + NOTIFY_SERVICE_CLASS;
                String shortName = ctx.getPackageName() + "/.OverlayNotificationListenerService";
                for (String item : flat.split(":")) {
                    if (full.equalsIgnoreCase(item) || shortName.equalsIgnoreCase(item)) {
                        return true;
                    }
                }
                return false;
            }
            return false;
        } catch (Throwable th) {
        }
        return false;
    }

    static boolean supportsNotificationListener() {
        return supportsKeepAlive();
    }

    static void requestNotificationRebind(Context ctx) {
        if (ctx == null || Build.VERSION.SDK_INT < 24) {
            return;
        }
        try {
            ComponentName cn = ComponentName.unflattenFromString(ctx.getPackageName() + "/" + NOTIFY_SERVICE_CLASS);
            if (cn == null) {
                return;
            }
            NotificationListenerService.requestRebind(cn);
        } catch (Throwable th) {
        }
    }
}
