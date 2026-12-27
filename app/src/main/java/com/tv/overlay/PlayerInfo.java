package com.tv.overlay;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/* JADX INFO: loaded from: classes.dex */
final class PlayerInfo {
    static final String ACTION_CLEAR = "com.tv.overlay.action.PLAYER_CLEAR";
    static final String ACTION_REPORT = "com.tv.overlay.action.PLAYER_REPORT";
    static final long BROADCAST_TTL_MS = 10000;
    static final String EXTRA_AUDIO_BITRATE = "com.tv.overlay.extra.AUDIO_BITRATE";
    static final String EXTRA_AUDIO_CHANNELS = "com.tv.overlay.extra.AUDIO_CHANNELS";
    static final String EXTRA_AUDIO_CODEC = "com.tv.overlay.extra.AUDIO_CODEC";
    static final String EXTRA_AUDIO_SAMPLE_RATE = "com.tv.overlay.extra.AUDIO_SAMPLE_RATE";
    static final String EXTRA_BITRATE = "com.tv.overlay.extra.VIDEO_BITRATE";
    static final String EXTRA_BIT_DEPTH = "com.tv.overlay.extra.VIDEO_BIT_DEPTH";
    static final String EXTRA_BUFFER_MS = "com.tv.overlay.extra.BUFFER_DURATION_MS";
    static final String EXTRA_CONTAINER = "com.tv.overlay.extra.VIDEO_CONTAINER";
    static final String EXTRA_FILE_SIZE = "com.tv.overlay.extra.FILE_SIZE_BYTES";
    static final String EXTRA_HEIGHT = "com.tv.overlay.extra.VIDEO_HEIGHT";
    static final String EXTRA_MODE = "com.tv.overlay.extra.VIDEO_MODE";
    static final String EXTRA_ORIGIN = "com.tv.overlay.extra.REPORT_ORIGIN";
    static final String EXTRA_PIXEL_FORMAT = "com.tv.overlay.extra.VIDEO_PIXEL_FORMAT";
    static final String EXTRA_PLAYBACK_BITRATE = "com.tv.overlay.extra.PLAYBACK_BITRATE";
    static final String EXTRA_PLAYBACK_TYPE = "com.tv.overlay.extra.PLAYBACK_TYPE";
    static final String EXTRA_PLAYING = "com.tv.overlay.extra.PLAYING";
    static final String EXTRA_REFRESH_RATE = "com.tv.overlay.extra.VIDEO_REFRESH_RATE";
    static final String EXTRA_VIDEO_CODEC = "com.tv.overlay.extra.VIDEO_CODEC";
    static final String EXTRA_WIDTH = "com.tv.overlay.extra.VIDEO_WIDTH";
    private static final String PLAYER_PREFIX = "player_bcast_";
    private static final String P_AT = "at";
    private static final String P_AUDIO_BITRATE = "audio_bitrate";
    private static final String P_AUDIO_CHANNELS = "audio_channels";
    private static final String P_AUDIO_CODEC = "audio_codec";
    private static final String P_AUDIO_SAMPLE_RATE = "audio_sample_rate";
    private static final String P_BITRATE = "bitrate";
    private static final String P_BIT_DEPTH = "bit_depth";
    private static final String P_BUFFER_MS = "buffer_ms";
    private static final String P_CONTAINER = "container";
    private static final String P_FILE_SIZE = "file_size";
    private static final String P_HEIGHT = "height";
    private static final String P_MODE = "mode";
    private static final String P_PIXEL_FORMAT = "pixel_format";
    private static final String P_PLAYBACK_BITRATE = "playback_bitrate";
    private static final String P_PLAYBACK_TYPE = "playback_type";
    private static final String P_PLAYING = "playing";
    private static final String P_REFRESH = "refresh";
    private static final String P_VIDEO_CODEC = "video_codec";
    private static final String P_WIDTH = "width";

    private PlayerInfo() {
    }

    static final class Result {
        final long audioBitrateBps;
        final int audioChannels;
        final String audioCodec;
        final int audioSampleRate;
        final int bitDepth;
        final long bitrateBps;
        final long bufferDurationMs;
        final String container;
        final long fileSizeBytes;
        final int height;
        final String mode;
        final String origin;
        final String pixelFormat;
        final long playbackBitrateBps;
        final String playbackType;
        final float refreshRate;
        final String videoCodec;
        final int width;

        Result(String mode, int width, int height, float refreshRate, long bitrateBps) {
            this(mode, width, height, refreshRate, bitrateBps, null);
        }

        Result(String mode, int width, int height, float refreshRate, long bitrateBps, String origin) {
            this(mode, width, height, refreshRate, bitrateBps, origin, null, 0, null, null, null, -1L, -1L, -1L, null, 0, -1L, 0);
        }

        Result(String mode, int width, int height, float refreshRate, long bitrateBps, String origin, String videoCodec, int bitDepth, String pixelFormat, String container, String playbackType, long playbackBitrateBps, long bufferDurationMs, long fileSizeBytes, String audioCodec, int audioChannels, long audioBitrateBps, int audioSampleRate) {
            this.mode = mode;
            this.width = width;
            this.height = height;
            this.refreshRate = refreshRate;
            this.bitrateBps = bitrateBps;
            this.origin = origin;
            this.videoCodec = videoCodec;
            this.bitDepth = bitDepth;
            this.pixelFormat = pixelFormat;
            this.container = container;
            this.playbackType = playbackType;
            this.playbackBitrateBps = playbackBitrateBps;
            this.bufferDurationMs = bufferDurationMs;
            this.fileSizeBytes = fileSizeBytes;
            this.audioCodec = audioCodec;
            this.audioChannels = audioChannels;
            this.audioBitrateBps = audioBitrateBps;
            this.audioSampleRate = audioSampleRate;
        }

        boolean hasSpec() {
            return (this.mode != null && this.mode.length() > 0) || (this.width > 0 && this.height > 0) || this.refreshRate > 0.0f;
        }

        boolean hasDetails() {
            return PlayerInfo.nonEmpty(this.videoCodec) || this.bitDepth > 0 || PlayerInfo.nonEmpty(this.pixelFormat) || PlayerInfo.nonEmpty(this.container) || PlayerInfo.nonEmpty(this.playbackType) || this.playbackBitrateBps > 0 || this.bufferDurationMs >= 0 || this.fileSizeBytes > 0 || PlayerInfo.nonEmpty(this.audioCodec) || this.audioChannels > 0 || this.audioBitrateBps > 0 || this.audioSampleRate > 0;
        }

        Builder buildUpon() {
            return new Builder(this);
        }
    }

    static final class Builder {
        private long audioBitrateBps;
        private int audioChannels;
        private String audioCodec;
        private int audioSampleRate;
        private int bitDepth;
        private long bitrateBps;
        private long bufferDurationMs;
        private String container;
        private long fileSizeBytes;
        private int height;
        private String mode;
        private String origin;
        private String pixelFormat;
        private long playbackBitrateBps;
        private String playbackType;
        private float refreshRate;
        private String videoCodec;
        private int width;

        Builder() {
            this.bitrateBps = -1L;
            this.playbackBitrateBps = -1L;
            this.bufferDurationMs = -1L;
            this.fileSizeBytes = -1L;
            this.audioBitrateBps = -1L;
        }

        Builder(Result r) {
            this.bitrateBps = -1L;
            this.playbackBitrateBps = -1L;
            this.bufferDurationMs = -1L;
            this.fileSizeBytes = -1L;
            this.audioBitrateBps = -1L;
            if (r == null) {
                return;
            }
            this.mode = r.mode;
            this.width = r.width;
            this.height = r.height;
            this.refreshRate = r.refreshRate;
            this.bitrateBps = r.bitrateBps;
            this.origin = r.origin;
            this.videoCodec = r.videoCodec;
            this.bitDepth = r.bitDepth;
            this.pixelFormat = r.pixelFormat;
            this.container = r.container;
            this.playbackType = r.playbackType;
            this.playbackBitrateBps = r.playbackBitrateBps;
            this.bufferDurationMs = r.bufferDurationMs;
            this.fileSizeBytes = r.fileSizeBytes;
            this.audioCodec = r.audioCodec;
            this.audioChannels = r.audioChannels;
            this.audioBitrateBps = r.audioBitrateBps;
            this.audioSampleRate = r.audioSampleRate;
        }

        Builder mode(String v) {
            if (!PlayerInfo.nonEmpty(this.mode) && PlayerInfo.nonEmpty(v)) {
                this.mode = PlayerInfo.normalizeMode(v);
            }
            return this;
        }

        Builder forceMode(String v) {
            if (PlayerInfo.nonEmpty(v)) {
                this.mode = PlayerInfo.normalizeMode(v);
            }
            return this;
        }

        Builder clearMode() {
            this.mode = null;
            return this;
        }

        Builder size(int w, int h) {
            if ((this.width <= 0 || this.height <= 0) && w > 0 && h > 0) {
                this.width = w;
                this.height = h;
            }
            return this;
        }

        Builder forceSize(int w, int h) {
            if (w > 0 && h > 0) {
                this.width = w;
                this.height = h;
            }
            return this;
        }

        Builder fps(float v) {
            if (this.refreshRate <= 0.0f && v > 0.0f && !Float.isNaN(v) && !Float.isInfinite(v)) {
                this.refreshRate = v;
            }
            return this;
        }

        Builder videoBitrate(long v) {
            if (this.bitrateBps <= 0 && v > 0) {
                this.bitrateBps = v;
            }
            return this;
        }

        Builder videoCodec(String v) {
            if (!PlayerInfo.nonEmpty(this.videoCodec) && PlayerInfo.nonEmpty(v)) {
                this.videoCodec = PlayerInfo.normalizeVideoCodec(v);
            }
            return this;
        }

        Builder forceVideoCodec(String v) {
            if (PlayerInfo.nonEmpty(v)) {
                this.videoCodec = PlayerInfo.normalizeVideoCodec(v);
            }
            return this;
        }

        Builder bitDepth(int v) {
            if (this.bitDepth <= 0 && v > 0) {
                this.bitDepth = v;
            }
            return this;
        }

        Builder pixelFormat(String v) {
            if (!PlayerInfo.nonEmpty(this.pixelFormat) && PlayerInfo.nonEmpty(v)) {
                this.pixelFormat = PlayerInfo.normalizePixelFormat(v);
            }
            return this;
        }

        Builder container(String v) {
            if (!PlayerInfo.nonEmpty(this.container) && PlayerInfo.nonEmpty(v)) {
                this.container = PlayerInfo.normalizeContainer(v);
            }
            return this;
        }

        Builder playbackType(String v) {
            if (!PlayerInfo.nonEmpty(this.playbackType) && PlayerInfo.nonEmpty(v)) {
                this.playbackType = PlayerInfo.sanitize(v, 48);
            }
            return this;
        }

        Builder preferPlaybackType(String v) {
            if (!PlayerInfo.nonEmpty(v)) {
                return this;
            }
            String s = PlayerInfo.sanitize(v, 48);
            if (!PlayerInfo.nonEmpty(this.playbackType) || PlayerInfo.isGenericDecodeType(this.playbackType)) {
                this.playbackType = s;
            }
            return this;
        }

        Builder playbackBitrate(long v) {
            if (this.playbackBitrateBps <= 0 && v > 0) {
                this.playbackBitrateBps = v;
            }
            return this;
        }

        Builder bufferMs(long v) {
            if (this.bufferDurationMs < 0 && v >= 0) {
                this.bufferDurationMs = v;
            }
            return this;
        }

        Builder fileSize(long v) {
            if (this.fileSizeBytes <= 0 && v > 0) {
                this.fileSizeBytes = v;
            }
            return this;
        }

        Builder audioCodec(String v) {
            if (!PlayerInfo.nonEmpty(this.audioCodec) && PlayerInfo.nonEmpty(v)) {
                this.audioCodec = PlayerInfo.normalizeAudioCodec(v);
            }
            return this;
        }

        Builder audioChannels(int v) {
            if (this.audioChannels <= 0 && v > 0) {
                this.audioChannels = v;
            }
            return this;
        }

        Builder audioBitrate(long v) {
            if (this.audioBitrateBps <= 0 && v > 0) {
                this.audioBitrateBps = v;
            }
            return this;
        }

        Builder audioSampleRate(int v) {
            if (this.audioSampleRate <= 0 && v > 0) {
                this.audioSampleRate = v;
            }
            return this;
        }

        Builder origin(String v) {
            if (!PlayerInfo.nonEmpty(this.origin) && PlayerInfo.nonEmpty(v)) {
                this.origin = v;
            }
            return this;
        }

        Result build() {
            return new Result(this.mode, this.width, this.height, this.refreshRate, this.bitrateBps, this.origin, this.videoCodec, this.bitDepth, this.pixelFormat, this.container, this.playbackType, this.playbackBitrateBps, this.bufferDurationMs, this.fileSizeBytes, this.audioCodec, this.audioChannels, this.audioBitrateBps, this.audioSampleRate);
        }
    }

    static boolean isGenericDecodeType(String s) {
        if (s == null) {
            return false;
        }
        String t = s.trim();
        return "硬解".equals(t) || "软解".equals(t) || "hardware".equalsIgnoreCase(t) || "software".equalsIgnoreCase(t);
    }

    static Result parse(Bundle b) {
        if (b == null) {
            return null;
        }
        Builder x = new Builder();
        x.mode(asString(b.get(EXTRA_MODE)));
        int w = asInt(b.get(EXTRA_WIDTH), 0);
        int h = asInt(b.get(EXTRA_HEIGHT), 0);
        if (w > 0 && h > 0) {
            x.size(w, h);
        }
        x.fps(asFloat(b.get(EXTRA_REFRESH_RATE), 0.0f));
        x.videoBitrate(asLong(b.get(EXTRA_BITRATE), -1L));
        x.videoCodec(asString(b.get(EXTRA_VIDEO_CODEC)));
        x.bitDepth(asInt(b.get(EXTRA_BIT_DEPTH), 0));
        x.pixelFormat(asString(b.get(EXTRA_PIXEL_FORMAT)));
        x.container(asString(b.get(EXTRA_CONTAINER)));
        x.playbackType(asString(b.get(EXTRA_PLAYBACK_TYPE)));
        x.playbackBitrate(asLong(b.get(EXTRA_PLAYBACK_BITRATE), -1L));
        x.bufferMs(asLong(b.get(EXTRA_BUFFER_MS), -1L));
        x.fileSize(asLong(b.get(EXTRA_FILE_SIZE), -1L));
        x.audioCodec(asString(b.get(EXTRA_AUDIO_CODEC)));
        x.audioChannels(asInt(b.get(EXTRA_AUDIO_CHANNELS), 0));
        x.audioBitrate(asLong(b.get(EXTRA_AUDIO_BITRATE), -1L));
        x.audioSampleRate(asInt(b.get(EXTRA_AUDIO_SAMPLE_RATE), 0));
        x.origin(originOf(b));
        Result r = x.build();
        if (r.hasSpec()) {
            return r;
        }
        return null;
    }

    static String originOf(Bundle b) {
        String origin;
        if (b == null || (origin = asString(b.get(EXTRA_ORIGIN))) == null) {
            return null;
        }
        String origin2 = origin.trim();
        if (origin2.length() == 0) {
            return null;
        }
        return origin2.length() > 20 ? origin2.substring(0, 20) : origin2;
    }

    static boolean readPlaying(Bundle b, boolean defaultValue) {
        if (b == null) {
            return defaultValue;
        }
        Object v = b.get(EXTRA_PLAYING);
        if (v instanceof Boolean) {
            return ((Boolean) v).booleanValue();
        }
        if (v instanceof Number) {
            return ((Number) v).intValue() != 0;
        }
        if (v instanceof String) {
            String s = ((String) v).trim();
            if ("false".equalsIgnoreCase(s) || "0".equals(s) || "no".equalsIgnoreCase(s)) {
                return false;
            }
            if ("true".equalsIgnoreCase(s) || "1".equals(s) || "yes".equalsIgnoreCase(s)) {
                return true;
            }
        }
        return defaultValue;
    }

    static String normalizeMode(String raw) {
        String token;
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.length() == 0) {
            return null;
        }
        String[] parts = s.split("[/,|]");
        List<String> out = new ArrayList<>();
        for (String part : parts) {
            String t = part.trim();
            if (t.length() != 0) {
                String upper = t.toUpperCase(Locale.US).replace('_', ' ');
                if ("DV".equals(upper) || "DOVI".equals(upper) || "DOLBY VISION".equals(upper) || "DOLBYVISION".equals(upper)) {
                    token = "DV";
                } else if ("HDR10+".equals(upper) || "HDR10 PLUS".equals(upper) || "HDR10+".equals(upper.replace(" ", "")) || "HDR10PLUS".equals(upper.replace(" ", ""))) {
                    token = "HDR10+";
                } else if ("HDR10".equals(upper)) {
                    token = "HDR10";
                } else if ("HLG".equals(upper)) {
                    token = "HLG";
                } else if ("SDR".equals(upper)) {
                    token = "SDR";
                } else if ("HDR".equals(upper)) {
                    token = "HDR";
                } else {
                    token = collapseWhitespace(t);
                    if (token.length() > 20) {
                        token = token.substring(0, 20);
                    }
                }
                if (!containsIgnoreCase(out, token)) {
                    out.add(token);
                }
            }
        }
        if (out.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < out.size(); i++) {
            if (i > 0) {
                sb.append('/');
            }
            sb.append(out.get(i));
        }
        return sb.toString();
    }

    static String normalizeVideoCodec(String raw) {
        String s;
        if (raw == null || (s = sanitize(raw, 24)) == null) {
            return null;
        }
        String label = FormatLabels.videoCodecLabel(s, s);
        return label != null ? label : s;
    }

    static String normalizeAudioCodec(String raw) {
        String s;
        if (raw == null || (s = sanitize(raw, 24)) == null) {
            return null;
        }
        String label = FormatLabels.audioCodecLabel(s, s);
        return label != null ? label : s;
    }

    static String normalizeContainer(String raw) {
        String s;
        String label;
        if (raw == null || (s = sanitize(raw, 24)) == null) {
            return null;
        }
        return (s.indexOf(47) < 0 || (label = FormatLabels.containerLabel(s)) == null) ? s.toUpperCase(Locale.US) : label;
    }

    static String normalizePixelFormat(String raw) {
        String s;
        if (raw == null || (s = sanitize(raw, 24)) == null) {
            return null;
        }
        return s.toLowerCase(Locale.US);
    }

    static String sanitize(String raw, int max) {
        if (raw == null) {
            return null;
        }
        String s = collapseWhitespace(raw.trim());
        if (s.length() == 0) {
            return null;
        }
        if (s.length() > max) {
            s = s.substring(0, max).trim();
        }
        if (s.length() == 0) {
            return null;
        }
        return s;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean nonEmpty(String s) {
        return s != null && s.length() > 0;
    }

    private static boolean containsIgnoreCase(List<String> list, String value) {
        for (String s : list) {
            if (s.equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }

    private static String collapseWhitespace(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        boolean lastSpace = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) {
                if (!lastSpace && sb.length() > 0) {
                    sb.append(' ');
                }
                lastSpace = true;
            } else {
                sb.append(c);
                lastSpace = false;
            }
        }
        while (sb.length() > 0 && sb.charAt(sb.length() - 1) == ' ') {
            sb.setLength(sb.length() - 1);
        }
        return sb.toString();
    }

    private static String asString(Object v) {
        if (v == null) {
            return null;
        }
        return v instanceof String ? (String) v : String.valueOf(v);
    }

    private static int asInt(Object v, int def) {
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        if (v instanceof String) {
            try {
                String s = ((String) v).trim();
                int dot = s.indexOf(46);
                if (dot >= 0) {
                    s = s.substring(0, dot);
                }
                return Integer.parseInt(s);
            } catch (Throwable th) {
            }
        }
        return def;
    }

    private static long asLong(Object v, long def) {
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        if (v instanceof String) {
            try {
                String s = ((String) v).trim();
                return s.indexOf(46) >= 0 ? Math.round(Double.parseDouble(s)) : Long.parseLong(s);
            } catch (Throwable th) {
            }
        }
        return def;
    }

    private static float asFloat(Object v, float def) {
        if (v instanceof Number) {
            return ((Number) v).floatValue();
        }
        if (v instanceof String) {
            try {
                String s = ((String) v).trim().toLowerCase(Locale.US);
                if (s.endsWith("hz")) {
                    s = s.substring(0, s.length() - 2).trim();
                }
                if (s.endsWith("fps")) {
                    s = s.substring(0, s.length() - 3).trim();
                }
                return Float.parseFloat(s);
            } catch (Throwable th) {
            }
        }
        return def;
    }

    static void saveBroadcastReport(Context ctx, boolean playing, Result r) {
        saveBroadcastReport(ctx, playing, r, r == null ? null : r.origin);
    }

    static void saveBroadcastReport(Context ctx, boolean playing, Result r, String origin) {
        saveSlot(ctx, PLAYER_PREFIX, playing, r);
    }

    private static void saveSlot(Context ctx, String prefix, boolean playing, Result r) {
        if (ctx == null) {
            return;
        }
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(Prefs.NAME, 0);
        long now = System.currentTimeMillis();
        SharedPreferences.Editor e = sp.edit();
        e.putLong(prefix + P_AT, now);
        e.putBoolean(prefix + P_PLAYING, playing);
        if (playing && r != null) {
            putStringOrRemove(e, prefix + P_MODE, r.mode);
            e.putInt(prefix + P_WIDTH, Math.max(0, r.width));
            e.putInt(prefix + P_HEIGHT, Math.max(0, r.height));
            e.putFloat(prefix + P_REFRESH, Math.max(0.0f, r.refreshRate));
            e.putLong(prefix + P_BITRATE, r.bitrateBps);
            putStringOrRemove(e, prefix + P_VIDEO_CODEC, r.videoCodec);
            e.putInt(prefix + P_BIT_DEPTH, Math.max(0, r.bitDepth));
            putStringOrRemove(e, prefix + P_PIXEL_FORMAT, r.pixelFormat);
            putStringOrRemove(e, prefix + P_CONTAINER, r.container);
            putStringOrRemove(e, prefix + P_PLAYBACK_TYPE, r.playbackType);
            e.putLong(prefix + P_PLAYBACK_BITRATE, r.playbackBitrateBps);
            e.putLong(prefix + P_BUFFER_MS, r.bufferDurationMs);
            e.putLong(prefix + P_FILE_SIZE, r.fileSizeBytes);
            putStringOrRemove(e, prefix + P_AUDIO_CODEC, r.audioCodec);
            e.putInt(prefix + P_AUDIO_CHANNELS, Math.max(0, r.audioChannels));
            e.putLong(prefix + P_AUDIO_BITRATE, r.audioBitrateBps);
            e.putInt(prefix + P_AUDIO_SAMPLE_RATE, Math.max(0, r.audioSampleRate));
        } else {
            removeSlotValues(e, prefix);
        }
        e.apply();
    }

    private static void putStringOrRemove(SharedPreferences.Editor e, String key, String v) {
        if (!nonEmpty(v)) {
            e.remove(key);
        } else {
            e.putString(key, v);
        }
    }

    private static void removeSlotValues(SharedPreferences.Editor e, String prefix) {
        e.remove(prefix + P_MODE);
        e.remove(prefix + P_WIDTH);
        e.remove(prefix + P_HEIGHT);
        e.remove(prefix + P_REFRESH);
        e.remove(prefix + P_BITRATE);
        e.remove(prefix + P_VIDEO_CODEC);
        e.remove(prefix + P_BIT_DEPTH);
        e.remove(prefix + P_PIXEL_FORMAT);
        e.remove(prefix + P_CONTAINER);
        e.remove(prefix + P_PLAYBACK_TYPE);
        e.remove(prefix + P_PLAYBACK_BITRATE);
        e.remove(prefix + P_BUFFER_MS);
        e.remove(prefix + P_FILE_SIZE);
        e.remove(prefix + P_AUDIO_CODEC);
        e.remove(prefix + P_AUDIO_CHANNELS);
        e.remove(prefix + P_AUDIO_BITRATE);
        e.remove(prefix + P_AUDIO_SAMPLE_RATE);
    }

    static Result readBroadcastReport(Context ctx) {
        return readSlot(ctx, PLAYER_PREFIX, BROADCAST_TTL_MS, null);
    }

    private static Result readSlot(Context ctx, String prefix, long ttlMs, String origin) {
        try {
            SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(Prefs.NAME, 0);
            if (!sp.getBoolean(prefix + P_PLAYING, false)) {
                return null;
            }
            long at = sp.getLong(prefix + P_AT, 0L);
            long age = System.currentTimeMillis() - at;
            if (at <= 0 || age < 0 || age > ttlMs) {
                return null;
            }
            Builder x = new Builder();
            x.mode(sp.getString(prefix + P_MODE, null));
            int w = sp.getInt(prefix + P_WIDTH, 0);
            int h = sp.getInt(prefix + P_HEIGHT, 0);
            if (w > 0 && h > 0) {
                x.size(w, h);
            }
            x.fps(sp.getFloat(prefix + P_REFRESH, 0.0f));
            x.videoBitrate(sp.getLong(prefix + P_BITRATE, -1L));
            x.videoCodec(sp.getString(prefix + P_VIDEO_CODEC, null));
            x.bitDepth(sp.getInt(prefix + P_BIT_DEPTH, 0));
            x.pixelFormat(sp.getString(prefix + P_PIXEL_FORMAT, null));
            x.container(sp.getString(prefix + P_CONTAINER, null));
            x.playbackType(sp.getString(prefix + P_PLAYBACK_TYPE, null));
            x.playbackBitrate(sp.getLong(prefix + P_PLAYBACK_BITRATE, -1L));
            x.bufferMs(sp.getLong(prefix + P_BUFFER_MS, -1L));
            x.fileSize(sp.getLong(prefix + P_FILE_SIZE, -1L));
            x.audioCodec(sp.getString(prefix + P_AUDIO_CODEC, null));
            x.audioChannels(sp.getInt(prefix + P_AUDIO_CHANNELS, 0));
            x.audioBitrate(sp.getLong(prefix + P_AUDIO_BITRATE, -1L));
            x.audioSampleRate(sp.getInt(prefix + P_AUDIO_SAMPLE_RATE, 0));
            try {
                x.origin(origin);
                Result r = x.build();
                if (r.hasSpec()) {
                    return r;
                }
                return null;
            } catch (Throwable th) {
            }
        } catch (Throwable th2) {
        }
        return null;
    }
}
