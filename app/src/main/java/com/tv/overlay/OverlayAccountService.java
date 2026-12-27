package com.tv.overlay;

import android.accounts.AbstractAccountAuthenticator;
import android.accounts.Account;
import android.accounts.AccountAuthenticatorResponse;
import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;

/* JADX INFO: loaded from: classes.dex */
public class OverlayAccountService extends Service {
    private AbstractAccountAuthenticator authenticator;

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        this.authenticator = new AbstractAccountAuthenticator(this) { // from class: com.tv.overlay.OverlayAccountService.1
            @Override // android.accounts.AbstractAccountAuthenticator
            public Bundle editProperties(AccountAuthenticatorResponse response, String accountType) {
                return null;
            }

            @Override // android.accounts.AbstractAccountAuthenticator
            public Bundle addAccount(AccountAuthenticatorResponse response, String accountType, String authTokenType, String[] requiredFeatures, Bundle options) {
                return null;
            }

            @Override // android.accounts.AbstractAccountAuthenticator
            public Bundle confirmCredentials(AccountAuthenticatorResponse response, Account account, Bundle options) {
                return null;
            }

            @Override // android.accounts.AbstractAccountAuthenticator
            public Bundle getAuthToken(AccountAuthenticatorResponse response, Account account, String authTokenType, Bundle options) {
                return null;
            }

            @Override // android.accounts.AbstractAccountAuthenticator
            public String getAuthTokenLabel(String authTokenType) {
                return null;
            }

            @Override // android.accounts.AbstractAccountAuthenticator
            public Bundle updateCredentials(AccountAuthenticatorResponse response, Account account, String authTokenType, Bundle options) {
                return null;
            }

            @Override // android.accounts.AbstractAccountAuthenticator
            public Bundle hasFeatures(AccountAuthenticatorResponse response, Account account, String[] features) {
                return null;
            }
        };
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        if (this.authenticator == null) {
            onCreate();
        }
        return this.authenticator.getIBinder();
    }
}
