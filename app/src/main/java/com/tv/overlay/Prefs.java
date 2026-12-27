package com.tv.overlay;

import android.content.Context;
import android.content.SharedPreferences;

/* JADX INFO: loaded from: classes.dex */
public final class Prefs {
    public static final int CORNER_BL = 3;
    public static final int CORNER_BR = 2;
    public static final int CORNER_FREE = -1;
    public static final int CORNER_TL = 0;
    public static final int CORNER_TR = 1;
    public static final int KEYPAD_TARGET_MAIN = 0;
    public static final int KEYPAD_TARGET_SPECS = 1;
    public static final String NAME = "tv_traffic_prefs";
    public static final int SPEC_FIELD_AUDIO_BITRATE = 6;
    public static final int SPEC_FIELD_COUNT = 10;
    public static final int SPEC_FIELD_DECODER = 7;
    public static final int SPEC_FIELD_DEPTH = 8;
    public static final int SPEC_FIELD_FPS = 3;
    public static final int SPEC_FIELD_MODE = 1;
    public static final int SPEC_FIELD_PIXEL_FORMAT = 9;
    public static final int SPEC_FIELD_RES = 2;
    public static final int SPEC_FIELD_SOURCE = 0;
    public static final int SPEC_FIELD_TOTAL_BITRATE = 4;
    public static final int SPEC_FIELD_VIDEO_BITRATE = 5;
    private final SharedPreferences sp;
    private static final String[] SPEC_FIELD_KEYS = {"source", "mode", "res", "fps", "bitrate_total", "bitrate_video", "bitrate_audio", "decoder", "depth", "pixfmt"};
    private static final int[] STEPS = {2, 8, 24, 48, 120};

    public Prefs(Context ctx) {
        this.sp = ctx.getApplicationContext().getSharedPreferences(NAME, 0);
    }

    public boolean enabled() {
        return this.sp.getBoolean("enabled", false);
    }

    public void setEnabled(boolean v) {
        this.sp.edit().putBoolean("enabled", v).apply();
    }

    public boolean anyOverlayEnabled() {
        return enabled() || showSpecs();
    }

    public int corner() {
        int v = this.sp.getInt("corner", 2);
        if (v < -1 || v > 3) {
            return 2;
        }
        return v;
    }

    public void setCorner(int v) {
        this.sp.edit().putInt("corner", v < 0 ? -1 : v % 4).apply();
    }

    public int keypadTarget() {
        return this.sp.getInt("keypad_target", 0) == 1 ? 1 : 0;
    }

    public void setKeypadTarget(int v) {
        this.sp.edit().putInt("keypad_target", v != 1 ? 0 : 1).apply();
    }

    public float posXRatio() {
        return this.sp.getFloat("pos_x_ratio", -1.0f);
    }

    public float posYRatio() {
        return this.sp.getFloat("pos_y_ratio", -1.0f);
    }

    public void setFreePosition(float xr, float yr) {
        float x = Math.max(0.0f, Math.min(1.0f, xr));
        float y = Math.max(0.0f, Math.min(1.0f, yr));
        this.sp.edit().putFloat("pos_x_ratio", x).putFloat("pos_y_ratio", y).putInt("corner", -1).apply();
    }

    public int colorDown() {
        return this.sp.getInt("color_down", -11549705);
    }

    public void setColorDown(int c) {
        this.sp.edit().putInt("color_down", (-16777216) | c).apply();
    }

    public int colorUp() {
        return this.sp.getInt("color_up", -18611);
    }

    public void setColorUp(int c) {
        this.sp.edit().putInt("color_up", (-16777216) | c).apply();
    }

    public int textSizeSp() {
        return this.sp.getInt("text_size", 20);
    }

    public void setTextSizeSp(int v) {
        this.sp.edit().putInt("text_size", Math.max(9, Math.min(40, v))).apply();
    }

    public boolean showBackground() {
        return this.sp.getBoolean("show_bg", false);
    }

    public void setShowBackground(boolean v) {
        this.sp.edit().putBoolean("show_bg", v).apply();
    }

    public boolean locked() {
        return this.sp.getBoolean("locked", false);
    }

    public void setLocked(boolean v) {
        this.sp.edit().putBoolean("locked", v).apply();
    }

    public boolean showUp() {
        return this.sp.getBoolean("show_up", true);
    }

    public void setShowUp(boolean v) {
        this.sp.edit().putBoolean("show_up", v).apply();
    }

    public boolean showDown() {
        return this.sp.getBoolean("show_down", true);
    }

    public void setShowDown(boolean v) {
        this.sp.edit().putBoolean("show_down", v).apply();
    }

    public boolean showSpecs() {
        return this.sp.getBoolean("show_specs", false);
    }

    public void setShowSpecs(boolean v) {
        this.sp.edit().putBoolean("show_specs", v).apply();
    }

    public boolean showSpecField(int field) {
        if (field < 0 || field >= SPEC_FIELD_KEYS.length) {
            return true;
        }
        return this.sp.getBoolean("spec_show_" + SPEC_FIELD_KEYS[field], true);
    }

    public void setShowSpecField(int field, boolean v) {
        if (field < 0 || field >= SPEC_FIELD_KEYS.length) {
            return;
        }
        this.sp.edit().putBoolean("spec_show_" + SPEC_FIELD_KEYS[field], v).apply();
    }

    public boolean specsValuesOnly() {
        return this.sp.getBoolean("specs_values_only", false);
    }

    public void setSpecsValuesOnly(boolean v) {
        this.sp.edit().putBoolean("specs_values_only", v).apply();
    }

    public boolean specsHideEmpty() {
        return this.sp.getBoolean("specs_hide_empty", true);
    }

    public void setSpecsHideEmpty(boolean v) {
        this.sp.edit().putBoolean("specs_hide_empty", v).apply();
    }

    public boolean specsNetEstimate() {
        return this.sp.getBoolean("specs_net_estimate", false);
    }

    public void setSpecsNetEstimate(boolean v) {
        this.sp.edit().putBoolean("specs_net_estimate", v).apply();
    }

    public int specsTextSizeSp() {
        return Math.max(8, Math.min(32, this.sp.getInt("specs_text_size", 12)));
    }

    public void setSpecsTextSizeSp(int v) {
        this.sp.edit().putInt("specs_text_size", Math.max(8, Math.min(32, v))).apply();
    }

    public int specsColor() {
        return this.sp.getInt("specs_color", -11549705);
    }

    public void setSpecsColor(int c) {
        this.sp.edit().putInt("specs_color", (-16777216) | c).apply();
    }

    public float specsPosXRatio() {
        return this.sp.getFloat("specs_pos_x_ratio", 1.0f);
    }

    public float specsPosYRatio() {
        return this.sp.getFloat("specs_pos_y_ratio", 1.0f);
    }

    public boolean hasSpecsPosition() {
        return this.sp.contains("specs_pos_x_ratio") && this.sp.contains("specs_pos_y_ratio");
    }

    public void setSpecsPosition(float xr, float yr) {
        float x = Math.max(0.0f, Math.min(1.0f, xr));
        float y = Math.max(0.0f, Math.min(1.0f, yr));
        this.sp.edit().putFloat("specs_pos_x_ratio", x).putFloat("specs_pos_y_ratio", y).apply();
    }

    public boolean hasFreeStackAnchor() {
        return this.sp.contains("free_stack_bottom_ratio") && this.sp.contains("free_stack_center_x_ratio");
    }

    public float freeStackBottomRatio() {
        return this.sp.getFloat("free_stack_bottom_ratio", -1.0f);
    }

    public float freeStackCenterXRatio() {
        return this.sp.getFloat("free_stack_center_x_ratio", -1.0f);
    }

    public float freeStackGapDp() {
        return this.sp.getFloat("free_stack_gap_dp", 0.0f);
    }

    public void setFreeStackAnchor(float bottomRatio, float centerXRatio, float gapDp) {
        this.sp.edit().putFloat("free_stack_bottom_ratio", Math.max(0.0f, Math.min(1.0f, bottomRatio))).putFloat("free_stack_center_x_ratio", Math.max(0.0f, Math.min(1.0f, centerXRatio))).putFloat("free_stack_gap_dp", gapDp).apply();
    }

    public void clearFreeStackAnchor() {
        this.sp.edit().remove("free_stack_bottom_ratio").remove("free_stack_center_x_ratio").remove("free_stack_gap_dp").apply();
    }

    public int stackCorner() {
        int v = this.sp.getInt("stack_corner", -1);
        if (v < 0 || v > 3) {
            return -1;
        }
        return v;
    }

    public void setStackCorner(int corner) {
        if (corner < 0 || corner > 3) {
            this.sp.edit().remove("stack_corner").apply();
        } else {
            this.sp.edit().putInt("stack_corner", corner).apply();
        }
    }

    public int stepDp() {
        int v = this.sp.getInt("step_dp", 8);
        for (int s : STEPS) {
            if (s == v) {
                return v;
            }
        }
        return 8;
    }

    public void setStepDp(int v) {
        this.sp.edit().putInt("step_dp", v).apply();
    }

    public int nextStepDp() {
        int cur = stepDp();
        int idx = 0;
        for (int i = 0; i < STEPS.length; i++) {
            if (STEPS[i] == cur) {
                idx = i;
            }
        }
        int next = STEPS[(idx + 1) % STEPS.length];
        setStepDp(next);
        return next;
    }

    public boolean autoStart() {
        return this.sp.getBoolean("auto_start", true);
    }

    public void setAutoStart(boolean v) {
        this.sp.edit().putBoolean("auto_start", v).apply();
    }

    public String buttonOrder(String row) {
        return this.sp.getString("order_" + row, "");
    }

    public void setButtonOrder(String row, String order) {
        this.sp.edit().putString("order_" + row, order).apply();
    }

    public int usageSort() {
        int v = this.sp.getInt("usage_sort", 0);
        if (v < 0 || v > 3) {
            return 0;
        }
        return v;
    }

    public void setUsageSort(int v) {
        this.sp.edit().putInt("usage_sort", Math.max(0, Math.min(3, v))).apply();
    }

    public long lastUpdateCheckAt() {
        return this.sp.getLong("last_update_check_at", 0L);
    }

    public void setLastUpdateCheckAt(long v) {
        this.sp.edit().putLong("last_update_check_at", v).apply();
    }

    public boolean accessibilityUsed() {
        return this.sp.getBoolean("accessibility_used", false);
    }

    public void setAccessibilityUsed(boolean v) {
        this.sp.edit().putBoolean("accessibility_used", v).apply();
    }

    public boolean systemCapture() {
        return this.sp.getBoolean("system_capture", false);
    }

    public void setSystemCapture(boolean v) {
        this.sp.edit().putBoolean("system_capture", v).apply();
    }

    public boolean rootMode() {
        return this.sp.getBoolean("root_capture", false);
    }

    public void setRootMode(boolean v) {
        this.sp.edit().putBoolean("root_capture", v).apply();
    }

    public boolean pendingSpecsEnable() {
        return this.sp.getBoolean("specs_enable_pending", false);
    }

    public void setPendingSpecsEnable(boolean v) {
        this.sp.edit().putBoolean("specs_enable_pending", v).apply();
    }

    public int specsLastRoute() {
        return this.sp.getInt("specs_last_route", 0);
    }

    public void setSpecsLastRoute(int route) {
        this.sp.edit().putInt("specs_last_route", route).apply();
    }

    public boolean specsGateMigrated() {
        return this.sp.getBoolean("specs_gate_v110", false);
    }

    public void setSpecsGateMigrated(boolean v) {
        this.sp.edit().putBoolean("specs_gate_v110", v).apply();
    }
}
