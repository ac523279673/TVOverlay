package com.tv.overlay;

import android.content.ComponentName;
import android.content.Context;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
final class PlayerInfoProbe21 {
    private PlayerInfoProbe21() {
    }

    static PlayerInfo.Result read(Context ctx) {
        int state;
        Bundle stateExtras;
        PlayerInfo.Result r;
        try {
            MediaSessionManager msm = (MediaSessionManager) ctx.getApplicationContext().getSystemService("media_session");
            if (msm == null) {
                return null;
            }
            ComponentName listener = new ComponentName(ctx.getApplicationContext(), (Class<?>) OverlayNotificationListenerService.class);
            List<MediaController> controllers = msm.getActiveSessions(listener);
            if (controllers != null && !controllers.isEmpty()) {
                PlayerInfo.Result buffering = null;
                for (MediaController c : controllers) {
                    if (c != null) {
                        PlaybackState ps = c.getPlaybackState();
                        if (ps != null && ((state = ps.getState()) == 3 || state == 6)) {
                            if (Build.VERSION.SDK_INT < 22) {
                                stateExtras = null;
                            } else {
                                stateExtras = Api22.playbackExtras(ps);
                            }
                            Bundle extras = merge(stateExtras, c.getExtras());
                            if (extras != null && PlayerInfo.readPlaying(extras, true) && (r = PlayerInfo.parse(extras)) != null && r.hasSpec()) {
                                if (state == 3) {
                                    return r;
                                }
                                if (buffering == null) {
                                    buffering = r;
                                }
                            }
                        }
                    }
                }
                return buffering;
            }
            return null;
        } catch (Throwable th) {
            return null;
        }
    }

    private static Bundle merge(Bundle stateExtras, Bundle sessionExtras) {
        if (stateExtras == null) {
            return sessionExtras;
        }
        if (sessionExtras == null) {
            return stateExtras;
        }
        Bundle b = new Bundle(stateExtras);
        b.putAll(sessionExtras);
        return b;
    }

    private static final class Api22 {
        private Api22() {
        }

        static Bundle playbackExtras(PlaybackState ps) {
            return ps.getExtras();
        }
    }
}
