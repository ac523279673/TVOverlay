package com.tv.overlay;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/* JADX INFO: loaded from: classes.dex */
public class PlayerInfoReceiver extends BroadcastReceiver {
    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        Bundle b;
        String origin;
        boolean playing;
        if (context == null || intent == null) {
            return;
        }
        try {
            String action = intent.getAction();
            PlayerInfo.Result report = null;
            if ("com.tv.overlay.action.PLAYER_CLEAR".equals(action)) {
                playing = false;
                origin = PlayerInfo.originOf(intent.getExtras());
            } else {
                if (!"com.tv.overlay.action.PLAYER_REPORT".equals(action) || (b = intent.getExtras()) == null) {
                    return;
                }
                boolean playing2 = PlayerInfo.readPlaying(b, true);
                origin = PlayerInfo.originOf(b);
                if (playing2 && ((report = PlayerInfo.parse(b)) == null || !report.hasSpec())) {
                    return;
                } else {
                    playing = playing2;
                }
            }
            PlayerInfo.saveBroadcastReport(context, playing, report, origin);
            OverlayService.requestSpecsRefresh();
        } catch (Throwable th) {
        }
    }
}
