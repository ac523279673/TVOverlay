package com.tv.overlay;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import rikka.shizuku.ShizukuProvider;

/* JADX INFO: loaded from: classes.dex */
public class MainActivity extends Activity {
    private static final long AUTO_UPDATE_CHECK_INTERVAL_MS = 43200000;
    private static final int COLOR_ERR = -38037;
    private static final int COLOR_MUTED = -7498077;
    private static final int COLOR_OK = -10231629;
    private static final int COLOR_WARN = -804789;
    private static final int PALETTE_DOWN = 0;
    private static final int PALETTE_SPECS = 2;
    private static final int PALETTE_UP = 1;
    private static final int PILL_ERR = 1;
    private static final int PILL_NEUTRAL = 3;
    private static final int PILL_OK = 0;
    private static final int PILL_WARN = 2;
    private View btnAutoStart;
    private View btnBg;
    private Button btnKeypadTarget;
    private View btnLock;
    private Button btnShizukuAuth;
    private Button btnStep;
    private Button btnSystemDiag;
    private View btnToggle;
    private View btnToggleSpecs;
    private Button btnUpdate;
    private View[] pages;
    private Prefs prefs;
    private View previewFlowBox;
    private TextView previewOverlayTarget;
    private View previewSpecsBox;
    private View stagePreview;
    private Switch swAutoStart;
    private Switch swBg;
    private Switch swHideEmpty;
    private Switch swLock;
    private Switch swNetEstimate;
    private Switch swOverlay;
    private Switch swSpecs;
    private Switch swValuesOnly;
    private View[] tabs;
    private TextView tvAboutChangesVer;
    private TextView tvAboutMeta;
    private TextView tvAboutVersion;
    private TextView tvAboutVersionCode;
    private TextView tvAccPerm;
    private TextView tvAutoStartState;
    private TextView tvBgState;
    private TextView tvFlowDown;
    private TextView tvFlowUp;
    private TextView tvHideEmptyState;
    private TextView tvHint;
    private TextView tvLockBadge;
    private TextView tvLockState;
    private TextView tvNetEstimateState;
    private TextView tvNotifyPerm;
    private TextView tvOverlayPerm;
    private TextView tvPageEyebrow;
    private TextView tvPageSubtitle;
    private TextView tvPageTitle;
    private TextView tvPosBadge;
    private TextView tvPosSummary;
    private TextView tvRailDown;
    private TextView tvRailSpecs1;
    private TextView tvRailSpecs2;
    private TextView tvRailSpecs3;
    private TextView tvRailUp;
    private TextView tvRunStatus;
    private TextView tvSizeValue;
    private TextView tvSpecsPreview1;
    private TextView tvSpecsPreview2;
    private TextView tvSpecsPreview3;
    private TextView tvSpecsSizeValue;
    private TextView tvSpecsState;
    private TextView tvSpecsHint;
    private TextView tvSystemStatus;
    private TextView tvUsagePerm;
    private TextView tvValuesState;
    private TextView tvVersion;
    private static final int[] CORNER_LABELS = {R.string.corner_tl, R.string.corner_tr, R.string.corner_br, R.string.corner_bl};
    private static final int[] PALETTE = {-1, -11549705, -8213761, -9508952, -11930, -18611, -33934, -3697942};
    private static final int[] KEYPAD_MOVE_IDS = {R.id.btn_nw, R.id.btn_up, R.id.btn_ne, R.id.btn_left, R.id.btn_center, R.id.btn_right, R.id.btn_sw, R.id.btn_down, R.id.btn_se};
    private static final int[] SPEC_BTN_IDS = {R.id.btn_spec_source, R.id.btn_spec_mode, R.id.btn_spec_res, R.id.btn_spec_fps, R.id.btn_spec_total, R.id.btn_spec_video, R.id.btn_spec_audio, R.id.btn_spec_decoder, R.id.btn_spec_depth, R.id.btn_spec_pixfmt};
    private static final int[] SPEC_BTN_LABELS = {R.string.spec_lbl_source, R.string.spec_lbl_mode, R.string.spec_lbl_res, R.string.spec_lbl_fps, R.string.spec_lbl_total, R.string.spec_lbl_video, R.string.spec_lbl_audio, R.string.spec_lbl_decoder, R.string.spec_lbl_depth, R.string.spec_lbl_pixfmt};
    private static final int[] PAGE_EYEBROWS = {R.string.deck_page_eyebrow_perms, R.string.deck_page_eyebrow_layout, R.string.deck_page_eyebrow_style, R.string.deck_page_eyebrow_about};
    private static final int[] PAGE_TITLES = {R.string.deck_page_title_perms, R.string.deck_page_title_layout, R.string.deck_page_title_style, R.string.deck_page_title_about};
    private static final int[] PAGE_SUBS = {R.string.deck_page_sub_perms, R.string.deck_page_sub_layout, R.string.deck_page_sub_style, R.string.deck_page_sub_about};
    private static final int[] PAGE_DEFAULT_FOCUS = {R.id.btn_autostart, R.id.btn_lock, R.id.btn_bg, R.id.btn_update};
    private static final int[] PAGE_SPECS_FOCUS = {R.id.btn_autostart, R.id.btn_lock, R.id.btn_spec_values_only, R.id.btn_update};
    private int currentTab = 0;
    private boolean diagRunning = false;
    private boolean specsCheckRunning = false;
    private int specsCheckSeq = 0;
    private Thread specsCheckThread;
    private Runnable specsCheckHintTask;
    private volatile AtomicBoolean specsCheckCancel;
    private boolean resumed = false;
    private boolean checkingUpdate = false;
    private boolean downloadingUpdate = false;
    private boolean pendingInstall = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refreshHintTask = new Runnable() { // from class: com.tv.overlay.MainActivity.8
        @Override // java.lang.Runnable
        public void run() {
            if (MainActivity.this.resumed) {
                MainActivity.this.updateUi();
            }
        }
    };
    private long lastNudgeToastAt = 0;
    private long lastLockToastAt = 0;
    private final Runnable livePreviewListener = new Runnable() { // from class: com.tv.overlay.MainActivity.9
        @Override // java.lang.Runnable
        public void run() {
            if (MainActivity.this.resumed) {
                MainActivity.this.updateLivePreview();
            }
        }
    };
    private final Runnable systemTick = new Runnable() { // from class: com.tv.overlay.MainActivity.13
        @Override // java.lang.Runnable
        public void run() {
            if (MainActivity.this.resumed) {
                MainActivity.this.updateLivePreview();
                MainActivity.this.updateSystemUi();
                MainActivity.this.handler.postDelayed(this, 1000L);
            }
        }
    };

    @Override // android.app.Activity, android.view.ContextThemeWrapper, android.content.ContextWrapper
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(UiScale.wrapBaseContext(base));
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle savedInstanceState) {
        UiScale.applyImmersive(this);
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            this.currentTab = savedInstanceState.getInt("current_tab", 0);
        }
        setContentView(R.layout.activity_main);
        UiScale.applyImmersive(this);
        Compat.setBg(findViewById(R.id.root_scroll), new DeckBackgroundDrawable(this));
        Fonts.apply(this, getWindow().getDecorView());
        TextView tvHintResolution = (TextView) findViewById(R.id.tv_hint_bar_right);
        if (tvHintResolution != null) {
            tvHintResolution.setText(getString(R.string.deck_hint_bar_res_fmt, new Object[]{Integer.valueOf(getResources().getDisplayMetrics().widthPixels), Integer.valueOf(getResources().getDisplayMetrics().heightPixels)}));
        }
        this.prefs = new Prefs(this);
        if (!this.prefs.specsGateMigrated()) {
            this.prefs.setShowSpecs(false);
            this.prefs.setSystemCapture(false);
            this.prefs.setRootMode(false);
            this.prefs.setPendingSpecsEnable(false);
            this.prefs.setSpecsGateMigrated(true);
            RootCaptureProbe.resetSnapshot();
        }
        this.tvOverlayPerm = (TextView) findViewById(R.id.tv_perm_overlay);
        this.tvUsagePerm = (TextView) findViewById(R.id.tv_perm_usage);
        this.tvAccPerm = (TextView) findViewById(R.id.tv_perm_accessibility);
        this.tvNotifyPerm = (TextView) findViewById(R.id.tv_perm_notify);
        this.tvVersion = (TextView) findViewById(R.id.tv_version);
        this.tvHint = (TextView) findViewById(R.id.tv_hint);
        this.btnToggle = findViewById(R.id.btn_toggle);
        this.btnBg = findViewById(R.id.btn_bg);
        this.btnLock = findViewById(R.id.btn_lock);
        this.btnAutoStart = findViewById(R.id.btn_autostart);
        this.btnStep = (Button) findViewById(R.id.btn_step);
        this.btnKeypadTarget = (Button) findViewById(R.id.btn_keypad_target);
        this.btnUpdate = (Button) findViewById(R.id.btn_update);
        this.btnToggleSpecs = findViewById(R.id.btn_toggle_specs);
        this.swOverlay = (Switch) findViewById(R.id.switch_overlay);
        this.swBg = (Switch) findViewById(R.id.switch_bg);
        this.swLock = (Switch) findViewById(R.id.switch_lock);
        this.swAutoStart = (Switch) findViewById(R.id.switch_autostart);
        this.swSpecs = (Switch) findViewById(R.id.switch_specs);
        this.swValuesOnly = (Switch) findViewById(R.id.switch_values_only);
        this.swHideEmpty = (Switch) findViewById(R.id.switch_hide_empty);
        this.swNetEstimate = (Switch) findViewById(R.id.switch_net_estimate);
        this.tvRunStatus = (TextView) findViewById(R.id.tv_run_status);
        this.tvLockBadge = (TextView) findViewById(R.id.tv_lock_badge);
        this.tvLockState = (TextView) findViewById(R.id.tv_lock_state);
        this.tvBgState = (TextView) findViewById(R.id.tv_bg_state);
        this.tvAutoStartState = (TextView) findViewById(R.id.tv_autostart_state);
        this.tvSpecsState = (TextView) findViewById(R.id.tv_specs_state);
        this.tvSpecsHint = (TextView) findViewById(R.id.tv_specs_hint);
        this.tvValuesState = (TextView) findViewById(R.id.tv_values_state);
        this.tvHideEmptyState = (TextView) findViewById(R.id.tv_hide_empty_state);
        this.tvNetEstimateState = (TextView) findViewById(R.id.tv_net_estimate_state);
        this.tvPosSummary = (TextView) findViewById(R.id.tv_pos_summary);
        this.tvPageEyebrow = (TextView) findViewById(R.id.tv_page_eyebrow);
        this.tvPageTitle = (TextView) findViewById(R.id.tv_page_title);
        this.tvPageSubtitle = (TextView) findViewById(R.id.tv_page_subtitle);
        this.tvSizeValue = (TextView) findViewById(R.id.tv_size_value);
        this.tvSpecsSizeValue = (TextView) findViewById(R.id.tv_specs_size_value);
        this.tvPosBadge = (TextView) findViewById(R.id.tv_pos_badge);
        this.tvRailUp = (TextView) findViewById(R.id.tv_rail_up);
        this.tvRailDown = (TextView) findViewById(R.id.tv_rail_down);
        this.tvRailSpecs1 = (TextView) findViewById(R.id.tv_rail_specs_1);
        this.tvRailSpecs2 = (TextView) findViewById(R.id.tv_rail_specs_2);
        this.tvRailSpecs3 = (TextView) findViewById(R.id.tv_rail_specs_3);
        this.tvFlowUp = (TextView) findViewById(R.id.tv_flow_up);
        this.tvFlowDown = (TextView) findViewById(R.id.tv_flow_down);
        this.tvSpecsPreview1 = (TextView) findViewById(R.id.tv_specs_preview_1);
        this.tvSpecsPreview2 = (TextView) findViewById(R.id.tv_specs_preview_2);
        this.tvSpecsPreview3 = (TextView) findViewById(R.id.tv_specs_preview_3);
        this.previewFlowBox = findViewById(R.id.preview_flow_box);
        this.previewSpecsBox = findViewById(R.id.preview_specs_box);
        this.stagePreview = findViewById(R.id.stage_preview);
        this.previewOverlayTarget = (TextView) findViewById(R.id.preview_overlay_target);
        if (this.stagePreview != null) {
            this.stagePreview.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda38
                @Override // android.view.View.OnLayoutChangeListener
                public final void onLayoutChange(View view, int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8) {
                    MainActivity.this.lambda$onCreate$0(view, i, i2, i3, i4, i5, i6, i7, i8);
                }
            });
        }
        this.tvAboutVersion = (TextView) findViewById(R.id.tv_about_version);
        this.tvAboutMeta = (TextView) findViewById(R.id.tv_about_meta);
        this.tvAboutVersionCode = (TextView) findViewById(R.id.tv_about_version_code);
        this.tvAboutChangesVer = (TextView) findViewById(R.id.tv_about_changes_ver);
        int[] gridCanvasIds = {R.id.preview_rail_canvas, R.id.stage_preview, R.id.preview_smart_canvas, R.id.preview_flow_canvas, R.id.preview_specs_canvas};
        for (int id : gridCanvasIds) {
            View canvas = findViewById(id);
            if (canvas != null) {
                Compat.setBg(canvas, new DeckGridDrawable(this));
            }
        }
        initTabs();
        this.tvSystemStatus = (TextView) findViewById(R.id.tv_system_status);
        this.btnShizukuAuth = (Button) findViewById(R.id.btn_shizuku_auth);
        this.btnSystemDiag = (Button) findViewById(R.id.btn_system_diag);
        ShizukuController.init(this);
        RevivalSetup.ensureSync(this);
        OverlayAccessibilityService.watchEnabledList(this);
        OverlayAccessibilityService.guardNow(this);
        this.btnToggle.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                MainActivity.this.toggleOverlay();
            }
        });
        if (this.btnToggleSpecs != null) {
            this.btnToggleSpecs.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda6
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.lambda$onCreate$1(view);
                }
            });
            this.btnToggle.setNextFocusRightId(R.id.btn_toggle_specs);
            this.btnToggleSpecs.setNextFocusLeftId(R.id.btn_toggle);
        }
        findViewById(R.id.btn_grant_overlay).setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity.2
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                MainActivity.this.openOverlaySettings();
            }
        });
        findViewById(R.id.btn_grant_usage).setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity.3
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                MainActivity.this.openUsageSettings();
            }
        });
        findViewById(R.id.btn_grant_accessibility).setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity.4
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                MainActivity.this.openAccessibilitySettings();
            }
        });
        findViewById(R.id.btn_grant_notify).setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity.5
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                MainActivity.this.openNotificationSettings();
            }
        });
        this.btnUpdate.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity.6
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                MainActivity.this.checkUpdate(false);
            }
        });
        View btnGithub = findViewById(R.id.btn_github);
        if (btnGithub != null) {
            btnGithub.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda16
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.lambda$onCreate$2(view);
                }
            });
        }
        if (this.btnShizukuAuth != null) {
            this.btnShizukuAuth.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda17
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.lambda$onCreate$3(view);
                }
            });
        }
        if (this.btnSystemDiag != null) {
            this.btnSystemDiag.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda18
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.lambda$onCreate$4(view);
                }
            });
        }
        bindKeypadButton(R.id.btn_nw, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda19
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$5();
            }
        });
        bindKeypadButton(R.id.btn_up, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda20
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$6();
            }
        });
        bindKeypadButton(R.id.btn_ne, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda21
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$7();
            }
        });
        bindKeypadButton(R.id.btn_left, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda23
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$8();
            }
        });
        bindKeypadButton(R.id.btn_center, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda24
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$9();
            }
        });
        bindKeypadButton(R.id.btn_right, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda39
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$10();
            }
        });
        bindKeypadButton(R.id.btn_sw, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda40
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$11();
            }
        });
        bindKeypadButton(R.id.btn_down, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda41
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$12();
            }
        });
        bindKeypadButton(R.id.btn_se, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda42
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$13();
            }
        });
        bindKeypadButton(R.id.btn_keypad_target, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda43
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$14();
            }
        });
        bindKeypadButton(R.id.btn_step, new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onCreate$15();
            }
        });
        findViewById(R.id.btn_size_minus).setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda2
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.lambda$onCreate$16(view);
            }
        });
        findViewById(R.id.btn_size_plus).setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda3
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.lambda$onCreate$17(view);
            }
        });
        findViewById(R.id.btn_specs_size_minus).setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda4
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.lambda$onCreate$18(view);
            }
        });
        findViewById(R.id.btn_specs_size_plus).setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda5
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.lambda$onCreate$19(view);
            }
        });
        findViewById(R.id.btn_specs_layout).setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda7
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.lambda$onCreate$20(view);
            }
        });
        this.btnBg.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda8
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.lambda$onCreate$21(view);
            }
        });
        this.btnLock.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda9
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.lambda$onCreate$22(view);
            }
        });
        this.btnAutoStart.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda10
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.lambda$onCreate$23(view);
            }
        });
        for (int i = 0; i < SPEC_BTN_IDS.length; i++) {
            final int field = i;
            Button b = (Button) findViewById(SPEC_BTN_IDS[i]);
            if (b != null) {
                b.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda12
                    @Override // android.view.View.OnClickListener
                    public final void onClick(View view) {
                        MainActivity.this.lambda$onCreate$24(field, view);
                    }
                });
            }
        }
        int i2 = R.id.btn_spec_values_only;
        View btnSpecValuesOnly = findViewById(i2);
        if (btnSpecValuesOnly != null) {
            btnSpecValuesOnly.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda13
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.lambda$onCreate$25(view);
                }
            });
        }
        View btnSpecHideEmpty = findViewById(R.id.btn_spec_hide_empty);
        if (btnSpecHideEmpty != null) {
            btnSpecHideEmpty.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda14
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.lambda$onCreate$26(view);
                }
            });
        }
        View btnNetEstimate = findViewById(R.id.btn_net_estimate);
        if (btnNetEstimate != null) {
            btnNetEstimate.setOnClickListener(new View.OnClickListener() {
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.toggleNetEstimate();
                }
            });
        }
        findViewById(R.id.btn_usage).setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda15
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.lambda$onCreate$27(view);
            }
        });
        buildPalette((LinearLayout) findViewById(R.id.palette_down), 0);
        buildPalette((LinearLayout) findViewById(R.id.palette_up), 1);
        buildPalette((LinearLayout) findViewById(R.id.palette_specs), 2);
        wireFocusGraph();
        this.tvHint.setText(adbHint());
        this.btnToggle.post(new Runnable() { // from class: com.tv.overlay.MainActivity.7
            @Override // java.lang.Runnable
            public void run() {
                if (!MainActivity.this.isFinishing() && MainActivity.this.btnToggle != null && MainActivity.this.btnToggle.isShown()) {
                    MainActivity.this.btnToggle.requestFocus();
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$0(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
        updatePositionPreview();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$1(View v) {
        onSpecsClicked();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$2(View v) {
        openUpdateChannel();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$3(View v) {
        onShizukuAuthClicked();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$4(View v) {
        runSystemDiagnostics();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$5() {
        setCorner(0);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$6() {
        nudge(0, -1);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$7() {
        setCorner(1);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$8() {
        nudge(-1, 0);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$9() {
        if (requireUnlocked()) {
            if (keypadTargetsSpecs()) {
                if (!OverlayService.moveSpecsToCenter()) {
                    toast(R.string.toast_need_specs_overlay);
                }
            } else if (!OverlayService.moveToCenter()) {
                toast(R.string.toast_need_overlay);
            }
            updateUi();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$10() {
        nudge(1, 0);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$11() {
        setCorner(3);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$12() {
        nudge(0, 1);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$13() {
        setCorner(2);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$15() {
        this.prefs.nextStepDp();
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$16(View v) {
        this.prefs.setTextSizeSp(this.prefs.textSizeSp() - 1);
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$17(View v) {
        this.prefs.setTextSizeSp(this.prefs.textSizeSp() + 1);
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$18(View v) {
        this.prefs.setSpecsTextSizeSp(this.prefs.specsTextSizeSp() - 1);
        OverlayService.requestSpecsRefresh();
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$19(View v) {
        this.prefs.setSpecsTextSizeSp(this.prefs.specsTextSizeSp() + 1);
        OverlayService.requestSpecsRefresh();
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$20(View v) {
        onSpecsLayoutClicked();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$21(View v) {
        this.prefs.setShowBackground(!this.prefs.showBackground());
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$22(View v) {
        boolean locked = !this.prefs.locked();
        this.prefs.setLocked(locked);
        toast(locked ? R.string.toast_locked_on : R.string.toast_locked_off);
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$23(View v) {
        this.prefs.setAutoStart(!this.prefs.autoStart());
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$24(int field, View v) {
        this.prefs.setShowSpecField(field, !this.prefs.showSpecField(field));
        requestSpecsUi();
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$25(View v) {
        this.prefs.setSpecsValuesOnly(!this.prefs.specsValuesOnly());
        requestSpecsUi();
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$26(View v) {
        this.prefs.setSpecsHideEmpty(!this.prefs.specsHideEmpty());
        requestSpecsUi();
        updateUi();
    }

    private void toggleNetEstimate() {
        boolean next = !this.prefs.specsNetEstimate();
        this.prefs.setSpecsNetEstimate(next);
        if (next && !this.prefs.showSpecField(Prefs.SPEC_FIELD_TOTAL_BITRATE)) {
            this.prefs.setShowSpecField(Prefs.SPEC_FIELD_TOTAL_BITRATE, true);
        }
        requestSpecsUi();
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$27(View v) {
        if (!hasUsageAccess()) {
            toast(R.string.toast_need_usage);
        } else {
            startActivity(new Intent(this, (Class<?>) AppUsageActivity.class));
        }
    }

    private void initTabs() {
        int i = 0;
        this.tabs = new View[]{findViewById(R.id.tab_perms), findViewById(R.id.tab_layout), findViewById(R.id.tab_style), findViewById(R.id.tab_about)};
        this.pages = new View[]{findViewById(R.id.page_perms), findViewById(R.id.page_layout), findViewById(R.id.page_style), findViewById(R.id.page_about)};
        for (int i2 = 0; i2 < this.tabs.length; i2++) {
            final int idx = i2;
            this.tabs[i2].setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda29
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.lambda$initTabs$28(idx, view);
                }
            });
            this.tabs[i2].setOnKeyListener(new View.OnKeyListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda30
                @Override // android.view.View.OnKeyListener
                public final boolean onKey(View view, int i3, KeyEvent keyEvent) {
                    return MainActivity.this.lambda$initTabs$29(idx, view, i3, keyEvent);
                }
            });
        }
        int i3 = this.currentTab;
        if (i3 >= 0 && this.currentTab < this.tabs.length) {
            i = this.currentTab;
        }
        showTab(i);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$initTabs$28(int idx, View v) {
        showTab(idx);
        focusPage(idx);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ boolean lambda$initTabs$29(int idx, View v, int keyCode, KeyEvent event) {
        if (keyCode == 19 || keyCode == 20) {
            if (event.getAction() == 0) {
                int dir = keyCode == 20 ? 1 : -1;
                int next = ((idx + dir) + this.tabs.length) % this.tabs.length;
                showTab(next);
                this.tabs[next].requestFocus();
            }
            return true;
        }
        if (keyCode != 22 && keyCode != 23 && keyCode != 66) {
            return keyCode == 21;
        }
        if (event.getAction() == 0) {
            showTab(idx);
            focusPage(idx);
        }
        return true;
    }

    @Override // android.app.Activity
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("current_tab", this.currentTab);
    }

    @Override // android.app.Activity, android.content.ComponentCallbacks
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        recreate();
    }

    @Override // android.app.Activity, android.view.Window.Callback
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            UiScale.applyImmersive(this);
        }
    }

    private void showTab(int index) {
        if (this.tabs == null || this.pages == null) {
            return;
        }
        this.currentTab = index;
        int i = 0;
        while (i < this.tabs.length) {
            int i2 = 0;
            boolean active = i == index;
            this.tabs[i].setSelected(active);
            View view = this.pages[i];
            if (!active) {
                i2 = 8;
            }
            view.setVisibility(i2);
            i++;
        }
        if (this.tvPageEyebrow != null) {
            this.tvPageEyebrow.setText(PAGE_EYEBROWS[index]);
        }
        if (this.tvPageTitle != null) {
            this.tvPageTitle.setText(PAGE_TITLES[index]);
        }
        if (this.tvPageSubtitle != null) {
            this.tvPageSubtitle.setText((index != 0 || RevivalSetup.supportsKeepAlive()) ? PAGE_SUBS[index] : R.string.deck_page_sub_perms_legacy);
        }
        View defaultFocus = findViewById(PAGE_DEFAULT_FOCUS[index]);
        if (this.btnToggle != null) {
            this.btnToggle.setNextFocusDownId(PAGE_DEFAULT_FOCUS[index]);
            this.btnToggle.setNextFocusLeftId(this.tabs[index].getId());
        }
        if (this.btnToggleSpecs != null) {
            this.btnToggleSpecs.setNextFocusDownId(PAGE_SPECS_FOCUS[index]);
        }
        if (defaultFocus != null) {
            this.tabs[index].setNextFocusRightId(PAGE_DEFAULT_FOCUS[index]);
        }
        if (index == 2) {
            updateLivePreview();
        }
    }

    @Override // android.app.Activity, android.view.KeyEvent.Callback
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        int idx = -1;
        if (keyCode >= 8 && keyCode <= 11) {
            idx = keyCode - 8;
        } else if (keyCode >= 145 && keyCode <= 148) {
            idx = keyCode - 145;
        }
        if (idx >= 0 && this.tabs != null && idx < this.tabs.length) {
            showTab(idx);
            focusPage(idx);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void focusPage(int index) {
        View target = findViewById(PAGE_DEFAULT_FOCUS[index]);
        if (target != null && target.isShown() && target.isFocusable()) {
            target.requestFocus();
        }
    }

    private boolean requireUnlocked() {
        if (!this.prefs.locked()) {
            return true;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastLockToastAt > 1200) {
            this.lastLockToastAt = now;
            toast(R.string.toast_position_locked);
            return false;
        }
        return false;
    }

    private boolean keypadTargetsSpecs() {
        if (this.prefs.showSpecs()) {
            return !this.prefs.enabled() || this.prefs.keypadTarget() == 1;
        }
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: renamed from: toggleKeypadTarget, reason: merged with bridge method [inline-methods] */
    public void lambda$onCreate$14() {
        if (!this.prefs.showSpecs()) {
            if (this.prefs.keypadTarget() != 0) {
                this.prefs.setKeypadTarget(0);
            }
            toast(R.string.toast_need_specs_overlay);
            updateUi();
            return;
        }
        if (!this.prefs.enabled()) {
            if (this.prefs.keypadTarget() != 1) {
                this.prefs.setKeypadTarget(1);
            }
            toast(R.string.toast_need_overlay);
            updateUi();
            return;
        }
        boolean toSpecs = this.prefs.keypadTarget() != 1;
        this.prefs.setKeypadTarget(toSpecs ? 1 : 0);
        toast(toSpecs ? R.string.toast_keypad_target_specs : R.string.toast_keypad_target_main);
        updateUi();
    }

    private void setCorner(int corner) {
        if (!requireUnlocked()) {
            return;
        }
        if (keypadTargetsSpecs()) {
            if (!OverlayService.moveSpecsToCorner(corner)) {
                toast(R.string.toast_need_specs_overlay);
                return;
            }
            this.prefs.setStackCorner(-1);
        } else {
            this.prefs.setStackCorner(-1);
            this.prefs.setCorner(corner);
            OverlayService.applyCornerNow(corner);
        }
        updateUi();
    }

    private void bindKeypadButton(int id, final Runnable action) {
        View b = findViewById(id);
        if (b == null) {
            return;
        }
        b.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda26
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                action.run();
            }
        });
        b.setOnKeyListener(new View.OnKeyListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda27
            @Override // android.view.View.OnKeyListener
            public final boolean onKey(View view, int i, KeyEvent keyEvent) {
                return MainActivity.lambda$bindKeypadButton$31(view, i, keyEvent);
            }
        });
    }

    static /* synthetic */ boolean lambda$bindKeypadButton$31(View v, int keyCode, KeyEvent event) {
        if (keyCode != 23 && keyCode != 66 && keyCode != 160) {
            return false;
        }
        if (event.getAction() == 1) {
            v.performClick();
        }
        return true;
    }

    private void nudge(int dirX, int dirY) {
        boolean moved;
        if (requireUnlocked()) {
            int step = this.prefs.stepDp();
            boolean specs = keypadTargetsSpecs();
            if (specs) {
                moved = OverlayService.nudgeSpecsByDp(dirX * step, dirY * step);
            } else {
                moved = OverlayService.nudgeByDp(dirX * step, dirY * step);
            }
            if (!moved) {
                long now = System.currentTimeMillis();
                if (now - this.lastNudgeToastAt > 1500) {
                    this.lastNudgeToastAt = now;
                    toast(specs ? R.string.toast_need_specs_overlay : R.string.toast_need_overlay);
                    return;
                }
                return;
            }
            scheduleHintRefresh();
        }
    }

    private void onSpecsLayoutClicked() {
        if (requireUnlocked()) {
            if (!this.prefs.showSpecs()) {
                toast(R.string.toast_specs_layout_off);
            } else if (!this.prefs.enabled()) {
                toast(R.string.toast_need_overlay);
            } else {
                new AlertDialog.Builder(this).setTitle(R.string.specs_layout_confirm_title).setMessage(R.string.specs_layout_confirm_msg).setPositiveButton(R.string.specs_layout_confirm_ok, new DialogInterface.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda28
                    @Override // android.content.DialogInterface.OnClickListener
                    public final void onClick(DialogInterface dialogInterface, int i) {
                        MainActivity.this.lambda$onSpecsLayoutClicked$32(dialogInterface, i);
                    }
                }).setNegativeButton(R.string.btn_cancel, (DialogInterface.OnClickListener) null).show();
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onSpecsLayoutClicked$32(DialogInterface d, int w) {
        doSpecsLayout();
    }

    private void doSpecsLayout() {
        if (requireUnlocked()) {
            if (!this.prefs.showSpecs()) {
                toast(R.string.toast_specs_layout_off);
            } else if (!OverlayService.smartArrangeSpecs()) {
                toast(R.string.toast_need_overlay);
            } else {
                toast(R.string.toast_specs_layout_done);
                scheduleHintRefresh();
            }
        }
    }

    private void scheduleHintRefresh() {
        if (this.tvHint == null) {
            return;
        }
        this.tvHint.removeCallbacks(this.refreshHintTask);
        this.tvHint.postDelayed(this.refreshHintTask, 140L);
    }

    @Override // android.app.Activity
    protected void onPause() {
        OverlayService.setLivePreviewListener(null);
        OverlayService.detachUiHost();
        this.resumed = false;
        this.handler.removeCallbacks(this.systemTick);
        super.onPause();
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        cancelSpecsCheck();
        this.handler.removeCallbacks(this.systemTick);
        super.onDestroy();
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        this.resumed = true;
        final View decor = getWindow().getDecorView();
        decor.post(new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda33
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$onResume$33(decor);
            }
        });
        if (!this.prefs.showSpecs() && this.prefs.keypadTarget() != 0) {
            this.prefs.setKeypadTarget(0);
        }
        updateUi();
        OverlayService.setLivePreviewListener(this.livePreviewListener);
        this.handler.removeCallbacks(this.systemTick);
        this.handler.postDelayed(this.systemTick, 1000L);
        healIfNeeded();
        OverlayAccessibilityService.guardNow(this);
        handlePendingInstall();
        if (!this.checkingUpdate && !this.downloadingUpdate && System.currentTimeMillis() - this.prefs.lastUpdateCheckAt() > AUTO_UPDATE_CHECK_INTERVAL_MS) {
            checkUpdate(true);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onResume$33(View decor) {
        if (this.resumed && !isFinishing()) {
            OverlayService.attachUiHost(getApplicationContext(), getWindowManager(), decor.getWindowToken());
        }
    }

    private void handlePendingInstall() {
        if (this.pendingInstall) {
            if (!UpdateInstaller.updateFile(this).exists()) {
                this.pendingInstall = false;
            } else if (UpdateInstaller.canInstall(this)) {
                this.pendingInstall = false;
                UpdateInstaller.install(this);
            }
        }
    }

    private void healIfNeeded() {
        if (!this.prefs.anyOverlayEnabled() || OverlayService.running || OverlayService.hasInstance() || !Compat.canShowOverlay(this)) {
            return;
        }
        OverlayService.start(this, true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void toggleOverlay() {
        if (this.prefs.enabled()) {
            this.prefs.setEnabled(false);
            if (this.prefs.showSpecs()) {
                requestSpecsUi();
            } else {
                OverlayService.stop(this);
            }
            toast(R.string.toast_overlay_off);
            this.btnToggle.postDelayed(new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda35
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.updateUi();
                }
            }, 400L);
            return;
        }
        if (!Compat.canShowOverlay(this)) {
            toast(R.string.toast_missing_overlay_perm);
            openOverlaySettings();
        } else {
            this.prefs.setEnabled(true);
            startOrRefreshOverlay();
            toast(R.string.toast_overlay_on);
            this.btnToggle.postDelayed(new Runnable() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda35
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.updateUi();
                }
            }, 400L);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void startOrRefreshOverlay() {
        if (OverlayService.running || OverlayService.hasInstance()) {
            OverlayService.requestSpecsRefresh();
        } else {
            OverlayService.start(this);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openOverlaySettings() {
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                Intent i = new Intent("android.settings.action.MANAGE_OVERLAY_PERMISSION", Uri.parse("package:" + getPackageName()));
                startActivity(i);
                toast(R.string.toast_open_overlay_page);
            } else {
                Intent i2 = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName()));
                startActivity(i2);
                toast(R.string.toast_open_app_page);
            }
        } catch (Exception e) {
            toast(R.string.toast_no_settings_page);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openAccessibilitySettings() {
        try {
            startActivity(new Intent("android.settings.ACCESSIBILITY_SETTINGS"));
            toast(R.string.toast_open_accessibility_page);
        } catch (Exception e) {
            toast(R.string.toast_no_settings_page);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openUsageSettings() {
        if (Compat.isLegacyUsage()) {
            toast(R.string.toast_usage_legacy);
            return;
        }
        try {
            startActivity(new Intent("android.settings.USAGE_ACCESS_SETTINGS"));
            toast(R.string.toast_open_usage_page);
        } catch (Exception e) {
            toast(R.string.toast_no_settings_page);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openNotificationSettings() {
        Intent i;
        if (!RevivalSetup.supportsNotificationListener()) {
            toast(R.string.toast_notify_legacy);
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= 22) {
                i = new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
            } else {
                i = new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
            }
            startActivity(i);
            toast(R.string.toast_open_notify_page);
        } catch (Exception e) {
            toast(R.string.toast_no_notify_page);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int currentVersionCode() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return (int) UpdateInstaller.versionCodeOf(pi);
        } catch (Throwable th) {
            return 0;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String currentVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName == null ? "?" : pi.versionName;
        } catch (Throwable th) {
            return "?";
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void checkUpdate(final boolean silent) {
        if (this.checkingUpdate || this.downloadingUpdate) {
            return;
        }
        this.checkingUpdate = true;
        this.prefs.setLastUpdateCheckAt(System.currentTimeMillis());
        if (this.btnUpdate != null) {
            this.btnUpdate.setEnabled(false);
            this.btnUpdate.setText(R.string.btn_update_checking);
        }
        UpdateChecker.check(this, new UpdateChecker.Callback() { // from class: com.tv.overlay.MainActivity.10
            @Override // com.tv.overlay.UpdateChecker.Callback
            public void onResult(UpdateChecker.Info info, String error) {
                MainActivity.this.checkingUpdate = false;
                if (MainActivity.this.isFinishing()) {
                    return;
                }
                if (MainActivity.this.btnUpdate != null) {
                    MainActivity.this.btnUpdate.setEnabled(true);
                    MainActivity.this.btnUpdate.setText(R.string.btn_update);
                }
                if (error != null) {
                    if (!silent) {
                        MainActivity.this.showUpdateError(MainActivity.this.getString(R.string.update_check_failed_fmt, new Object[]{error}));
                    }
                } else {
                    if (info.versionCode <= MainActivity.this.currentVersionCode()) {
                        if (!silent) {
                            Toast.makeText(MainActivity.this, MainActivity.this.getString(R.string.update_latest_fmt, new Object[]{MainActivity.this.currentVersionName()}), 0).show();
                            return;
                        }
                        return;
                    }
                    MainActivity.this.showUpdateDialog(info);
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showUpdateDialog(final UpdateChecker.Info info) {
        if (isFinishing()) {
            return;
        }
        String log = (info.changelog == null || info.changelog.trim().isEmpty()) ? getString(R.string.update_no_changelog) : info.changelog.trim();
        String msg = getString(R.string.update_available_msg_fmt, new Object[]{info.versionName, Integer.valueOf(info.versionCode), currentVersionName(), log});
        try {
            new AlertDialog.Builder(this).setTitle(R.string.update_available_title).setMessage(msg).setPositiveButton(R.string.update_now, new DialogInterface.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda0
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i) {
                    MainActivity.this.lambda$showUpdateDialog$34(info, dialogInterface, i);
                }
            }).setNegativeButton(R.string.update_later, (DialogInterface.OnClickListener) null).show();
        } catch (Throwable th) {
            Toast.makeText(this, msg, 1).show();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$showUpdateDialog$34(UpdateChecker.Info info, DialogInterface d, int w) {
        startUpdateDownload(info);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showUpdateError(String detail) {
        if (isFinishing()) {
            return;
        }
        try {
            new AlertDialog.Builder(this).setTitle(R.string.update_title).setMessage(detail).setPositiveButton(R.string.update_open_channel, new DialogInterface.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda25
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i) {
                    MainActivity.this.lambda$showUpdateError$35(dialogInterface, i);
                }
            }).setNegativeButton(R.string.dialog_close, (DialogInterface.OnClickListener) null).show();
        } catch (Throwable th) {
            Toast.makeText(this, detail, 1).show();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$showUpdateError$35(DialogInterface d, int w) {
        openUpdateChannel();
    }

    private void openUpdateChannel() {
        try {
            Intent i = new Intent("android.intent.action.VIEW", Uri.parse(UpdateChecker.CHANNEL_URL));
            i.addFlags(268435456);
            startActivity(i);
        } catch (Throwable th) {
            toast(R.string.toast_no_browser);
        }
    }

    private void startUpdateDownload(UpdateChecker.Info info) {
        if (this.downloadingUpdate) {
            return;
        }
        this.downloadingUpdate = true;
        if (this.btnUpdate != null) {
            this.btnUpdate.setEnabled(false);
            this.btnUpdate.setText(R.string.btn_update_checking);
        }
        final ProgressDialog pd = new ProgressDialog(this);
        pd.setMessage(getString(R.string.update_downloading));
        pd.setCancelable(false);
        try {
            pd.show();
        } catch (Throwable th) {
        }
        UpdateInstaller.download(this, info.apkUrl, info.apkFallbackUrl, new UpdateInstaller.Callback() { // from class: com.tv.overlay.MainActivity.11
            @Override // com.tv.overlay.UpdateInstaller.Callback
            public void onDone(File file, String error) {
                MainActivity.this.downloadingUpdate = false;
                if (MainActivity.this.isFinishing()) {
                    return;
                }
                if (MainActivity.this.btnUpdate != null) {
                    MainActivity.this.btnUpdate.setEnabled(true);
                    MainActivity.this.btnUpdate.setText(R.string.btn_update);
                }
                try {
                    if (pd.isShowing()) {
                        pd.dismiss();
                    }
                } catch (Throwable th2) {
                }
                if (error != null) {
                    MainActivity.this.showUpdateError(MainActivity.this.getString(R.string.update_download_failed_fmt, new Object[]{error}));
                } else {
                    MainActivity.this.installDownloaded();
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void installDownloaded() {
        if (!UpdateInstaller.canInstall(this)) {
            this.pendingInstall = true;
            Toast.makeText(this, R.string.update_need_install_perm, 1).show();
            UpdateInstaller.openInstallPermissionSettings(this);
            return;
        }
        UpdateInstaller.install(this);
    }

    private boolean hasUsageAccess() {
        if (Compat.isLegacyUsage()) {
            return true;
        }
        return UsageAccess.granted(this);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateUi() {
        boolean zCanDrawOverlays = Compat.canDrawOverlays(this);
        boolean zSupportsKeepAlive = RevivalSetup.supportsKeepAlive();
        boolean zSupportsAccessibilityOverlay = OverlayAccessibilityService.supportsAccessibilityOverlay();
        boolean z = zSupportsAccessibilityOverlay && OverlayAccessibilityService.isEnabled(this);
        boolean zSupportsNotificationListener = RevivalSetup.supportsNotificationListener();
        boolean z2 = zSupportsNotificationListener && RevivalSetup.isNotificationAccessGranted(this);
        boolean zHasUsageAccess = hasUsageAccess();
        View viewFindViewById = findViewById(R.id.row_guard);
        if (viewFindViewById != null) {
            viewFindViewById.setVisibility((zSupportsAccessibilityOverlay || zSupportsNotificationListener) ? 0 : 8);
        }
        View viewFindViewById2 = findViewById(R.id.btn_grant_accessibility);
        if (viewFindViewById2 != null) {
            viewFindViewById2.setVisibility(zSupportsAccessibilityOverlay ? 0 : 8);
        }
        if (this.tvAccPerm != null) {
            this.tvAccPerm.setVisibility(zSupportsAccessibilityOverlay ? 0 : 8);
            if (zSupportsAccessibilityOverlay) {
                setPill(this.tvAccPerm, getString(R.string.perm_acc_pill_fmt, new Object[]{getString(z ? R.string.status_on : R.string.status_off)}), z ? 0 : 3);
            }
        }
        if (!z || zCanDrawOverlays) {
            setPill(this.tvOverlayPerm, grantText(zCanDrawOverlays), !zCanDrawOverlays ? 1 : 0);
        } else {
            setPill(this.tvOverlayPerm, getString(R.string.deck_status_via_acc), 0);
        }
        if (this.tvNotifyPerm != null) {
            this.tvNotifyPerm.setVisibility(zSupportsNotificationListener ? 0 : 8);
        }
        View viewFindViewById3 = findViewById(R.id.btn_grant_notify);
        if (viewFindViewById3 != null) {
            viewFindViewById3.setVisibility(zSupportsNotificationListener ? 0 : 8);
        }
        if (zSupportsNotificationListener) {
            setPill(this.tvNotifyPerm, getString(R.string.perm_notify_pill_fmt, new Object[]{grantText(z2)}), z2 ? 0 : 3);
        }
        this.tvVersion.setText(getString(R.string.version_line_fmt, new Object[]{currentVersionName()}));
        if (this.tvAboutVersion != null) {
            this.tvAboutVersion.setText("v" + currentVersionName());
        }
        if (this.tvAboutMeta != null) {
            this.tvAboutMeta.setText(getString(R.string.deck_about_meta_fmt, new Object[]{Integer.valueOf(currentVersionCode())}));
        }
        if (this.tvAboutVersionCode != null) {
            this.tvAboutVersionCode.setText(String.valueOf(currentVersionCode()));
        }
        if (this.tvAboutChangesVer != null) {
            this.tvAboutChangesVer.setText("v" + currentVersionName());
        }
        boolean z3 = !Compat.isLegacyUsage();
        if (!z3) {
            setPill(this.tvUsagePerm, getString(R.string.status_not_needed), 3);
        } else {
            setPill(this.tvUsagePerm, grantText(zHasUsageAccess), !zHasUsageAccess ? 1 : 0);
        }
        View viewFindViewById4 = findViewById(R.id.btn_grant_usage);
        if (viewFindViewById4 != null) {
            viewFindViewById4.setVisibility(z3 ? 0 : 8);
        }
        boolean zEnabled = this.prefs.enabled();
        this.swOverlay.setChecked(zEnabled);
        this.tvRunStatus.setText(zEnabled ? R.string.deck_status_running_traffic : R.string.status_stopped);
        this.tvRunStatus.setTextColor(zEnabled ? COLOR_OK : COLOR_MUTED);
        this.tvRunStatus.setSelected(zEnabled);
        boolean zShowBackground = this.prefs.showBackground();
        this.swBg.setChecked(zShowBackground);
        this.tvBgState.setText(zShowBackground ? R.string.bg_state_translucent : R.string.bg_state_transparent);
        this.tvBgState.setTextColor(zShowBackground ? COLOR_OK : COLOR_MUTED);
        boolean zLocked = this.prefs.locked();
        this.swLock.setChecked(zLocked);
        this.tvLockState.setText(zLocked ? R.string.status_locked : R.string.status_unlocked);
        this.tvLockBadge.setVisibility(zLocked ? 0 : 8);
        this.btnLock.setSelected(zLocked);
        boolean zAutoStart = this.prefs.autoStart();
        this.swAutoStart.setChecked(zAutoStart);
        this.tvAutoStartState.setText(zAutoStart ? R.string.status_on : R.string.status_off);
        this.tvAutoStartState.setTextColor(zAutoStart ? COLOR_OK : COLOR_MUTED);
        View viewFindViewById5 = findViewById(R.id.arrow_guard);
        if (viewFindViewById5 != null) {
            viewFindViewById5.setVisibility(zSupportsKeepAlive ? 0 : 8);
        }
        View viewFindViewById6 = findViewById(R.id.step_guard);
        if (viewFindViewById6 != null) {
            viewFindViewById6.setVisibility(zSupportsKeepAlive ? 0 : 8);
        }
        TextView textView = (TextView) findViewById(R.id.tv_keepalive_note);
        if (textView != null) {
            textView.setText(zSupportsKeepAlive ? R.string.deck_keepalive_note : R.string.deck_keepalive_note_legacy);
        }
        this.btnStep.setText(getString(R.string.btn_step_fmt, new Object[]{Integer.valueOf(this.prefs.stepDp())}));
        boolean zKeypadTargetsSpecs = keypadTargetsSpecs();
        if (this.btnKeypadTarget != null) {
            this.btnKeypadTarget.setText(getString(R.string.btn_keypad_target_fmt, new Object[]{getString(zKeypadTargetsSpecs ? R.string.keypad_target_specs : R.string.keypad_target_main)}));
        }
        int[] iArr = KEYPAD_MOVE_IDS;
        int length = iArr.length;
        int i = 0;
        while (i < length) {
            View viewFindViewById7 = findViewById(iArr[i]);
            if (viewFindViewById7 != null) {
                viewFindViewById7.setAlpha(zLocked ? 0.55f : 1.0f);
            }
            i++;
            iArr = iArr;
        }
        if (this.tvPosSummary != null) {
            if (zKeypadTargetsSpecs) {
                this.tvPosSummary.setText(R.string.keypad_summary_specs);
            } else {
                this.tvPosSummary.setText(getString(R.string.keypad_summary_main_fmt, new Object[]{getString(R.string.keypad_target_main), this.prefs.corner() < 0 ? getString(R.string.pos_free) : getString(CORNER_LABELS[this.prefs.corner()])}));
            }
        }
        boolean zShowSpecs = this.prefs.showSpecs();
        this.swSpecs.setChecked(zShowSpecs);
        this.tvSpecsState.setText(zShowSpecs ? R.string.deck_status_running_specs : R.string.status_stopped);
        this.tvSpecsState.setTextColor(zShowSpecs ? COLOR_OK : COLOR_MUTED);
        this.tvSpecsState.setSelected(zShowSpecs);
        View viewFindViewById8 = findViewById(R.id.btn_specs_layout);
        if (viewFindViewById8 != null) {
            viewFindViewById8.setAlpha((!zShowSpecs || zLocked) ? 0.55f : 1.0f);
        }
        View viewFindViewById9 = findViewById(R.id.btn_specs_size_minus);
        View viewFindViewById10 = findViewById(R.id.btn_specs_size_plus);
        if (viewFindViewById9 != null) {
            viewFindViewById9.setAlpha(zShowSpecs ? 1.0f : 0.55f);
        }
        if (viewFindViewById10 != null) {
            viewFindViewById10.setAlpha(zShowSpecs ? 1.0f : 0.55f);
        }
        int i2 = 0;
        while (true) {
            boolean z4 = zKeypadTargetsSpecs;
            if (i2 >= SPEC_BTN_IDS.length) {
                break;
            }
            Button button = (Button) findViewById(SPEC_BTN_IDS[i2]);
            if (button != null) {
                button.setSelected(this.prefs.showSpecField(i2));
                button.setText(SPEC_BTN_LABELS[i2]);
                button.setAlpha(zShowSpecs ? 1.0f : 0.55f);
            }
            i2++;
            zKeypadTargetsSpecs = z4;
            viewFindViewById8 = viewFindViewById8;
        }
        if (this.tvSpecsHint != null) {
            if (this.prefs.rootMode()) {
                this.tvSpecsHint.setText(R.string.deck_specs_hint);
                this.tvSpecsHint.setTextColor(0xff6e7681);
            } else {
                this.tvSpecsHint.setText(this.prefs.systemCapture() ? R.string.specs_bitrate_hint_shizuku : R.string.specs_bitrate_hint_display);
                this.tvSpecsHint.setTextColor(COLOR_WARN);
            }
        }
        boolean zSpecsValuesOnly = this.prefs.specsValuesOnly();
        this.swValuesOnly.setChecked(zSpecsValuesOnly);
        this.tvValuesState.setText(zSpecsValuesOnly ? R.string.status_on : R.string.status_off);
        this.tvValuesState.setTextColor(zSpecsValuesOnly ? COLOR_OK : COLOR_MUTED);
        View viewFindViewById11 = findViewById(R.id.btn_spec_values_only);
        if (viewFindViewById11 != null) {
            viewFindViewById11.setSelected(zSpecsValuesOnly);
            viewFindViewById11.setAlpha(zShowSpecs ? 1.0f : 0.55f);
        }
        boolean zSpecsHideEmpty = this.prefs.specsHideEmpty();
        this.swHideEmpty.setChecked(zSpecsHideEmpty);
        this.tvHideEmptyState.setText(zSpecsHideEmpty ? R.string.status_on : R.string.status_off);
        this.tvHideEmptyState.setTextColor(zSpecsHideEmpty ? COLOR_OK : COLOR_MUTED);
        View viewFindViewById12 = findViewById(R.id.btn_spec_hide_empty);
        if (viewFindViewById12 != null) {
            viewFindViewById12.setSelected(zSpecsHideEmpty);
            viewFindViewById12.setAlpha(zShowSpecs ? 1.0f : 0.55f);
        }
        boolean zNetEstimate = this.prefs.specsNetEstimate();
        this.swNetEstimate.setChecked(zNetEstimate);
        this.tvNetEstimateState.setText(zNetEstimate ? R.string.status_on : R.string.status_off);
        this.tvNetEstimateState.setTextColor(zNetEstimate ? COLOR_OK : COLOR_MUTED);
        View viewNetEstimate = findViewById(R.id.btn_net_estimate);
        if (viewNetEstimate != null) {
            viewNetEstimate.setSelected(zNetEstimate);
            viewNetEstimate.setAlpha(zShowSpecs ? 1.0f : 0.55f);
        }
        updatePreviews();
        updatePositionPreview();
        updateSystemUi();
        updateHint();
    }

    private void setPill(TextView tv, CharSequence text, int state) {
        int textColor;
        int fillColor;
        int strokeColor;
        if (tv == null) {
            return;
        }
        tv.setText(text);
        switch (state) {
            case 0:
                textColor = COLOR_OK;
                fillColor = 526639283;
                strokeColor = -2140938061;
                break;
            case 1:
                textColor = COLOR_ERR;
                fillColor = 536832875;
                strokeColor = -2130744469;
                break;
            case 2:
                textColor = COLOR_WARN;
                fillColor = 536066123;
                strokeColor = -2131511221;
                break;
            default:
                textColor = -4669236;
                fillColor = 352321535;
                strokeColor = 872415231;
                break;
        }
        GradientDrawable g = new GradientDrawable();
        g.setShape(0);
        g.setColor(fillColor);
        g.setStroke(Math.max(1, dp(1.0f)), strokeColor);
        g.setCornerRadius(dp(9.0f));
        Compat.setBg(tv, g);
        tv.setTextColor(textColor);
    }

    private Drawable previewBoxBg(boolean translucent, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(0);
        g.setCornerRadius(dp(4.0f));
        g.setColor(translucent ? -871690734 : 0);
        if (translucent) {
            g.setStroke(Math.max(1, dp(1.0f)), strokeColor);
        }
        return g;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updatePreviews() {
        if (this.tvRailUp == null) {
            return;
        }
        int up = this.prefs.colorUp();
        int down = this.prefs.colorDown();
        int specs = this.prefs.specsColor();
        this.tvRailUp.setTextColor(up);
        this.tvRailDown.setTextColor(down);
        this.tvRailSpecs1.setTextColor(specs);
        this.tvRailSpecs2.setTextColor(specs);
        this.tvRailSpecs3.setTextColor(specs);
        if (this.tvFlowUp != null) {
            this.tvFlowUp.setTextColor(up);
        }
        if (this.tvFlowDown != null) {
            this.tvFlowDown.setTextColor(down);
        }
        if (this.tvSpecsPreview1 != null) {
            this.tvSpecsPreview1.setTextColor(specs);
        }
        if (this.tvSpecsPreview2 != null) {
            this.tvSpecsPreview2.setTextColor(specs);
        }
        if (this.tvSpecsPreview3 != null) {
            this.tvSpecsPreview3.setTextColor(specs);
        }
        if (this.tvSizeValue != null) {
            this.tvSizeValue.setText(getString(R.string.deck_size_fmt, new Object[]{Integer.valueOf(this.prefs.textSizeSp())}));
        }
        if (this.tvSpecsSizeValue != null) {
            this.tvSpecsSizeValue.setText(getString(R.string.deck_size_fmt, new Object[]{Integer.valueOf(this.prefs.specsTextSizeSp())}));
        }
        boolean bg = this.prefs.showBackground();
        if (this.previewFlowBox != null) {
            Compat.setBg(this.previewFlowBox, previewBoxBg(bg, 1438173660));
        }
        if (this.previewSpecsBox != null) {
            Compat.setBg(this.previewSpecsBox, previewBoxBg(bg, 1432608947));
        }
        updateLivePreview();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateLivePreview() {
        if (this.tvFlowUp != null) {
            this.tvFlowUp.setVisibility(this.prefs.showUp() ? 0 : 8);
            this.tvFlowUp.setText("↑ " + Fmt.speedForOverlay(2411725L));
        }
        if (this.tvFlowDown != null) {
            this.tvFlowDown.setVisibility(this.prefs.showDown() ? 0 : 8);
            this.tvFlowDown.setText("↓ " + Fmt.speedForOverlay(8909L));
        }
        ScreenInfoSampler.SpecsData data = ScreenInfoSampler.buildSpecsForPreview(this, this.prefs, previewSampleSnapshot());
        if (data != null && !data.isEmpty()) {
            setPreviewSpecLine(this.tvSpecsPreview1, data.line1);
            setPreviewSpecLine(this.tvSpecsPreview2, data.line2);
            setPreviewSpecLine(this.tvSpecsPreview3, data.line3);
        } else {
            if (this.tvSpecsPreview1 != null) {
                this.tvSpecsPreview1.setVisibility(0);
                this.tvSpecsPreview1.setText(R.string.specs_preview_empty);
            }
            setPreviewSpecLine(this.tvSpecsPreview2, null);
            setPreviewSpecLine(this.tvSpecsPreview3, null);
        }
    }

    private ScreenInfoSampler.Snapshot previewSampleSnapshot() {
        ScreenInfoSampler.Snapshot s = new ScreenInfoSampler.Snapshot();
        s.source = getString(R.string.specs_source_system);
        s.mode = "SDR";
        s.width = 3840;
        s.height = 2160;
        s.rateLabel = "60 fps";
        s.totalBitrateBps = 4800000L;
        s.videoBitrateBps = 4500000L;
        s.audioBitrateBps = 300000L;
        s.videoCodec = "HEVC";
        s.bitDepth = 8;
        s.pixelFormat = "YUV420P";
        return s;
    }

    private void setPreviewSpecLine(TextView tv, ScreenInfoSampler.SpecLine line) {
        if (tv == null) {
            return;
        }
        if (line == null || line.isEmpty()) {
            tv.setText("");
            tv.setVisibility(8);
        } else {
            tv.setVisibility(0);
            tv.setText(line.plain());
        }
    }

    private void updatePositionPreview() {
        float xr;
        float yr;
        float xr2;
        float yr2;
        if (this.stagePreview == null || this.previewOverlayTarget == null) {
            return;
        }
        boolean specsTarget = keypadTargetsSpecs();
        if (specsTarget) {
            xr2 = this.prefs.hasSpecsPosition() ? this.prefs.specsPosXRatio() : 1.0f;
            yr2 = this.prefs.hasSpecsPosition() ? this.prefs.specsPosYRatio() : 1.0f;
            this.previewOverlayTarget.setText(R.string.keypad_target_specs);
            this.previewOverlayTarget.setBackgroundResource(R.drawable.deck_bg_stage_target_mint);
            this.previewOverlayTarget.setTextColor(-3538960);
        } else {
            int c = this.prefs.corner();
            if (c < 0) {
                xr = this.prefs.posXRatio() < 0.0f ? 1.0f : this.prefs.posXRatio();
                yr = this.prefs.posYRatio() < 0.0f ? 1.0f : this.prefs.posYRatio();
            } else {
                xr = (c == 1 || c == 2) ? 1.0f : 0.0f;
                yr = (c == 3 || c == 2) ? 1.0f : 0.0f;
            }
            this.previewOverlayTarget.setText(R.string.row_overlay_label);
            this.previewOverlayTarget.setBackgroundResource(R.drawable.deck_bg_stage_target_orange);
            this.previewOverlayTarget.setTextColor(-13904);
            xr2 = xr;
            yr2 = yr;
        }
        float yr3 = Math.min(1.0f, xr2);
        final float xr3 = Math.max(0.0f, yr3);
        final float yr4 = Math.max(0.0f, Math.min(1.0f, yr2));
        if (this.tvPosBadge != null) {
            if (specsTarget) {
                this.tvPosBadge.setText(R.string.keypad_target_specs);
            } else if (this.prefs.corner() < 0) {
                this.tvPosBadge.setText(R.string.pos_free);
            } else {
                this.tvPosBadge.setText(CORNER_LABELS[this.prefs.corner()]);
            }
        }
        this.stagePreview.post(new Runnable() { // from class: com.tv.overlay.MainActivity.12
            @Override // java.lang.Runnable
            public void run() {
                int w = MainActivity.this.stagePreview.getWidth();
                int h = MainActivity.this.stagePreview.getHeight();
                int cw = MainActivity.this.previewOverlayTarget.getWidth();
                int ch = MainActivity.this.previewOverlayTarget.getHeight();
                if (w <= 0 || h <= 0 || cw <= 0 || ch <= 0) {
                    return;
                }
                int inset = MainActivity.this.dp(14.0f);
                float availW = Math.max(0.0f, (w - cw) - (inset * 2.0f));
                float availH = Math.max(0.0f, (h - ch) - (inset * 2.0f));
                MainActivity.this.previewOverlayTarget.setTranslationX(inset + (xr3 * availW));
                MainActivity.this.previewOverlayTarget.setTranslationY(inset + (yr4 * availH));
            }
        });
    }

    private String grantText(boolean granted) {
        return getString(granted ? R.string.status_granted : R.string.status_denied);
    }

    private void updateHint() {
        String posText;
        String keepHint;
        this.tvHint.setTextSize(2, 8.5f);
        if (this.prefs.corner() < 0) {
            posText = getString(R.string.pos_free);
        } else {
            posText = getString(CORNER_LABELS[this.prefs.corner()]);
        }
        if (RevivalSetup.supportsKeepAlive()) {
            keepHint = getString(R.string.hint_accessibility, new Object[]{getPackageName()}) + "\n\n" + getString(R.string.hint_keepalive, new Object[]{getPackageName(), getPackageName() + "/com.tv.overlay.OverlayNotificationListenerService"});
        } else {
            keepHint = getString(R.string.hint_legacy_no_keepalive);
        }
        this.tvHint.setText(adbHint() + "\n\n" + getString(R.string.hint_pos_fmt, new Object[]{posText, Integer.valueOf(this.prefs.textSizeSp()), Integer.valueOf(this.prefs.specsTextSizeSp())}) + "\n" + getString(R.string.hint_move) + "\n\n" + getString(R.string.hint_no_focus) + "\n" + getString(R.string.hint_font) + "\n\n" + getString(R.string.hint_specs) + "\n\n" + keepHint);
    }

    private void requestSpecsUi() {
        try {
            OverlayService.requestSpecsRefresh();
        } catch (Throwable th) {
        }
        this.handler.postDelayed(new Runnable() { // from class: com.tv.overlay.MainActivity.14
            @Override // java.lang.Runnable
            public void run() {
                if (MainActivity.this.resumed) {
                    MainActivity.this.updateLivePreview();
                }
            }
        }, 260L);
    }

    private void onSpecsClicked() {
        if (this.prefs.showSpecs()) {
            cancelSpecsCheck();
            int lastRoute = this.prefs.rootMode() ? 1 : (this.prefs.systemCapture() ? 2 : 0);
            if (lastRoute != 0) {
                this.prefs.setSpecsLastRoute(lastRoute);
            }
            this.prefs.setShowSpecs(false);
            this.prefs.setSystemCapture(false);
            this.prefs.setRootMode(false);
            this.prefs.setPendingSpecsEnable(false);
            this.prefs.setKeypadTarget(0);
            toast(R.string.toast_specs_off);
            if (this.prefs.enabled()) {
                requestSpecsUi();
            } else {
                OverlayService.stop(this);
            }
            updateUi();
            return;
        }
        if (!Compat.canShowOverlay(this)) {
            toast(R.string.toast_missing_overlay_perm);
            openOverlaySettings();
            return;
        }
        if (this.specsCheckRunning) {
            cancelSpecsCheck();
            toast(R.string.toast_specs_check_cancelled);
            return;
        }
        if (Build.VERSION.SDK_INT >= 24 && this.prefs.specsLastRoute() == 2
                && ShizukuController.status(this) == 3) {
            enableSpecsWithRoute(false, true);
            return;
        }
        final int seq = ++this.specsCheckSeq;
        final AtomicBoolean cancel = new AtomicBoolean(false);
        this.specsCheckCancel = cancel;
        this.specsCheckRunning = true;
        final Runnable hint = new Runnable() {
            @Override // java.lang.Runnable
            public void run() {
                MainActivity.this.specsCheckHintTask = null;
                if (seq == MainActivity.this.specsCheckSeq && MainActivity.this.specsCheckRunning && !MainActivity.this.prefs.showSpecs()) {
                    MainActivity.this.toast(R.string.toast_specs_checking_root);
                }
            }
        };
        this.specsCheckHintTask = hint;
        this.handler.postDelayed(hint, 450L);
        Thread t = new Thread(new Runnable() { // from class: com.tv.overlay.MainActivity.15
            @Override // java.lang.Runnable
            public void run() {
                final boolean rootOk = RootCaptureProbe.checkRootAvailable(cancel);
                MainActivity.this.runOnUiThread(new Runnable() { // from class: com.tv.overlay.MainActivity.15.1
                    @Override // java.lang.Runnable
                    public void run() {
                        if (seq != MainActivity.this.specsCheckSeq) {
                            return;
                        }
                        MainActivity.this.clearSpecsCheckHint();
                        MainActivity.this.specsCheckRunning = false;
                        MainActivity.this.specsCheckThread = null;
                        if (MainActivity.this.prefs.showSpecs()) {
                            MainActivity.this.updateUi();
                            return;
                        }
                        if (rootOk) {
                            MainActivity.this.enableSpecsWithRoute(true, false);
                            return;
                        }
                        int st = Build.VERSION.SDK_INT >= 24 ? ShizukuController.status(MainActivity.this) : 0;
                        if (st == 3) {
                            MainActivity.this.enableSpecsWithRoute(false, true);
                        } else {
                            MainActivity.this.enableSpecsWithRoute(false, false);
                        }
                    }
                });
            }
        }, "tvto-specs-enable");
        this.specsCheckThread = t;
        t.start();
    }

    private void clearSpecsCheckHint() {
        Runnable r = this.specsCheckHintTask;
        this.specsCheckHintTask = null;
        if (r != null) {
            this.handler.removeCallbacks(r);
        }
    }

    private void cancelSpecsCheck() {
        this.specsCheckSeq++;
        clearSpecsCheckHint();
        AtomicBoolean cancel = this.specsCheckCancel;
        if (cancel != null) {
            cancel.set(true);
        }
        Thread t = this.specsCheckThread;
        if (t != null) {
            t.interrupt();
            this.specsCheckThread = null;
        }
        this.specsCheckRunning = false;
    }

    private void enableSpecsWithRoute(boolean root, boolean shizuku) {
        this.prefs.setSpecsLastRoute(root ? 1 : (shizuku ? 2 : 0));
        this.prefs.setShowSpecs(true);
        this.prefs.setSystemCapture(shizuku);
        this.prefs.setRootMode(root);
        this.prefs.setPendingSpecsEnable(!root && !shizuku && Build.VERSION.SDK_INT >= 24);
        startOrRefreshOverlay();
        toast(root ? R.string.toast_specs_on_root : shizuku ? R.string.toast_specs_on_shizuku : R.string.toast_specs_on_display);
        updateUi();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateSystemUi() {
        boolean granted;
        int st;
        String route;
        char c;
        int i;
        if (this.tvSystemStatus == null) {
            return;
        }
        boolean specs = this.prefs.showSpecs();
        boolean root = this.prefs.rootMode();
        boolean sys = this.prefs.systemCapture();
        boolean rootActive = specs && root;
        boolean shizukuActive = specs && !root && sys;
        if (Build.VERSION.SDK_INT < 24) {
            granted = false;
            st = 0;
        } else {
            int st2 = ShizukuController.status(this);
            granted = st2 == 3;
            st = st2;
        }
        if (!specs) {
            route = getString(R.string.specs_route_off);
        } else if (root) {
            route = getString(R.string.specs_route_root);
        } else {
            route = sys ? getString(R.string.specs_route_shizuku) : getString(R.string.specs_route_display);
        }
        StringBuilder text = new StringBuilder(getString(R.string.specs_status_fmt, new Object[]{route}));
        if (Build.VERSION.SDK_INT < 24) {
            c = '\n';
            text.append('\n').append(getString(R.string.system_unsupported));
        } else {
            text.append('\n').append(getString(R.string.system_status_fmt, new Object[]{SystemDiagnostics.statusName(st), getString(sys ? R.string.status_on : R.string.status_off)}));
            c = '\n';
        }
        if (rootActive) {
            text.append(c).append(getString(R.string.system_root_probe_fmt, new Object[]{RootCaptureProbe.lastStatusText()}));
            try {
                text.append(c).append(getString(R.string.system_screen_probe_fmt, new Object[]{SystemCaptureProbe.lastStatusText()}));
            } catch (Throwable th) {
            }
        } else if (shizukuActive) {
            if (granted) {
                try {
                    text.append('\n').append(getString(R.string.system_probe_fmt, new Object[]{SystemCaptureProbe.lastStatusText()}));
                } catch (Throwable th2) {
                }
                text.append('\n').append(getString(R.string.specs_shizuku_partial_hint));
            } else {
                text.append('\n').append(getString(st == 2 ? R.string.system_wait_permission : R.string.system_wait_shizuku));
            }
        } else if (specs && !root) {
            text.append('\n').append(getString(R.string.specs_display_mode_hint));
            if (this.prefs.pendingSpecsEnable()) {
                text.append('\n').append(getString(R.string.specs_pending_hint));
            }
        }
        this.tvSystemStatus.setText(text.toString());
        if (rootActive || (shizukuActive && granted)) {
            this.tvSystemStatus.setTextColor(COLOR_OK);
        } else if (specs || this.prefs.pendingSpecsEnable()) {
            this.tvSystemStatus.setTextColor(COLOR_WARN);
        } else {
            this.tvSystemStatus.setTextColor(COLOR_MUTED);
        }
        if (this.btnShizukuAuth != null) {
            boolean supported = Build.VERSION.SDK_INT >= 24;
            this.btnShizukuAuth.setEnabled(supported);
            Button button = this.btnShizukuAuth;
            if (granted) {
                i = R.string.btn_shizuku_granted;
            } else {
                i = supported ? R.string.btn_shizuku_auth : R.string.btn_shizuku_unsupported;
            }
            button.setText(i);
        }
    }

    private void onShizukuAuthClicked() {
        if (Build.VERSION.SDK_INT < 24) {
            toast(R.string.toast_shizuku_android7);
            return;
        }
        int st = ShizukuController.status(this);
        if (st == 3) {
            toast(R.string.toast_shizuku_granted);
            updateSystemUi();
        } else {
            if (st == 1) {
                openShizukuGuide();
                return;
            }
            boolean requested = ShizukuController.requestPermission(this);
            toast(requested ? R.string.toast_shizuku_request_permission : R.string.toast_shizuku_request_failed);
            updateSystemUi();
        }
    }

    private void openShizukuGuide() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(R.string.shizuku_guide_title);
        b.setMessage(R.string.shizuku_guide_msg);
        b.setPositiveButton(R.string.shizuku_guide_open, new DialogInterface.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda22
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.lambda$openShizukuGuide$36(dialogInterface, i);
            }
        });
        b.setNegativeButton(R.string.btn_cancel, (DialogInterface.OnClickListener) null);
        b.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$openShizukuGuide$36(DialogInterface dialog, int which) {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(ShizukuProvider.MANAGER_APPLICATION_ID);
            if (launch != null) {
                startActivity(launch);
            } else {
                startActivity(new Intent("android.intent.action.VIEW", Uri.parse("https://shizuku.rikka.app/guide/setup/")));
            }
        } catch (Throwable th) {
            toast(R.string.toast_no_settings_page);
        }
    }

    private void runSystemDiagnostics() {
        if (this.diagRunning) {
            return;
        }
        this.diagRunning = true;
        if (this.btnSystemDiag != null) {
            this.btnSystemDiag.setEnabled(false);
        }
        toast(R.string.toast_system_diag_running);
        new Thread(new Runnable() { // from class: com.tv.overlay.MainActivity.16
            @Override // java.lang.Runnable
            public void run() {
                try {
                    final SystemDiagnostics.Report report = SystemDiagnostics.run(MainActivity.this);
                    MainActivity.this.runOnUiThread(new Runnable() { // from class: com.tv.overlay.MainActivity.16.2
                        @Override // java.lang.Runnable
                        public void run() {
                            MainActivity.this.diagRunning = false;
                            if (MainActivity.this.btnSystemDiag != null) {
                                MainActivity.this.btnSystemDiag.setEnabled(true);
                            }
                            MainActivity.this.showDiagnostics(report);
                        }
                    });
                } catch (Throwable th) {
                    MainActivity.this.runOnUiThread(new Runnable() { // from class: com.tv.overlay.MainActivity.16.1
                        @Override // java.lang.Runnable
                        public void run() {
                            MainActivity.this.diagRunning = false;
                            if (MainActivity.this.btnSystemDiag != null) {
                                MainActivity.this.btnSystemDiag.setEnabled(true);
                            }
                            MainActivity.this.toast(R.string.toast_system_diag_failed);
                        }
                    });
                }
            }
        }, "tvto-diag").start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showDiagnostics(final SystemDiagnostics.Report report) {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(R.string.system_diag_title);
        b.setMessage(report.summary);
        b.setPositiveButton(R.string.system_diag_copy, new DialogInterface.OnClickListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda11
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.lambda$showDiagnostics$37(report, dialogInterface, i);
            }
        });
        b.setNegativeButton(R.string.dialog_close, (DialogInterface.OnClickListener) null);
        b.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$showDiagnostics$37(SystemDiagnostics.Report report, DialogInterface dialog, int which) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService("clipboard");
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("tvto-diag", report.summary));
                toast(R.string.toast_system_diag_copied);
            }
        } catch (Throwable th) {
        }
    }

    private void wireFocusGraph() {
        wireFocus(R.id.btn_toggle, -1, 0, 0, R.id.btn_toggle_specs);
        wireFocus(R.id.btn_toggle_specs, -1, 0, R.id.btn_toggle, -1);
        if (RevivalSetup.supportsKeepAlive()) {
            wireFocus(R.id.btn_grant_overlay, R.id.btn_toggle, R.id.btn_autostart, R.id.tab_perms, R.id.btn_grant_usage);
            wireFocus(R.id.btn_grant_usage, R.id.btn_toggle, R.id.btn_autostart, R.id.btn_grant_overlay, R.id.btn_grant_accessibility);
            wireFocus(R.id.btn_grant_accessibility, R.id.btn_toggle, R.id.btn_shizuku_auth, R.id.btn_grant_usage, R.id.btn_grant_notify);
            wireFocus(R.id.btn_grant_notify, R.id.btn_toggle, R.id.btn_system_diag, R.id.btn_grant_accessibility, -1);
            wireFocus(R.id.btn_autostart, R.id.btn_grant_overlay, R.id.btn_shizuku_auth, R.id.tab_perms, R.id.btn_shizuku_auth);
            wireFocus(R.id.btn_shizuku_auth, R.id.btn_grant_accessibility, -1, R.id.btn_autostart, R.id.btn_system_diag);
            wireFocus(R.id.btn_system_diag, R.id.btn_grant_notify, -1, R.id.btn_shizuku_auth, -1);
        } else {
            wireFocus(R.id.btn_grant_overlay, R.id.btn_toggle, R.id.btn_autostart, R.id.tab_perms, R.id.btn_grant_usage);
            wireFocus(R.id.btn_grant_usage, R.id.btn_toggle, R.id.btn_autostart, R.id.btn_grant_overlay, -1);
            wireFocus(R.id.btn_autostart, R.id.btn_grant_overlay, R.id.btn_shizuku_auth, R.id.tab_perms, R.id.btn_shizuku_auth);
            wireFocus(R.id.btn_shizuku_auth, R.id.btn_grant_usage, -1, R.id.btn_autostart, R.id.btn_system_diag);
            wireFocus(R.id.btn_system_diag, R.id.btn_grant_usage, -1, R.id.btn_shizuku_auth, -1);
        }
        wireFocus(R.id.btn_lock, R.id.btn_toggle, R.id.btn_specs_layout, R.id.tab_layout, -1);
        wireFocus(R.id.btn_specs_layout, R.id.btn_lock, R.id.btn_usage, R.id.btn_ne, -1);
        wireFocus(R.id.btn_usage, R.id.btn_specs_layout, -1, R.id.btn_right, -1);
        wireFocus(R.id.btn_nw, R.id.btn_lock, R.id.btn_left, R.id.tab_layout, R.id.btn_up);
        wireFocus(R.id.btn_up, R.id.btn_lock, R.id.btn_center, R.id.btn_nw, R.id.btn_ne);
        wireFocus(R.id.btn_ne, R.id.btn_lock, R.id.btn_right, R.id.btn_up, R.id.btn_specs_layout);
        wireFocus(R.id.btn_left, R.id.btn_nw, R.id.btn_sw, R.id.tab_layout, R.id.btn_center);
        wireFocus(R.id.btn_center, R.id.btn_up, R.id.btn_down, R.id.btn_left, R.id.btn_right);
        wireFocus(R.id.btn_right, R.id.btn_ne, R.id.btn_se, R.id.btn_center, R.id.btn_usage);
        wireFocus(R.id.btn_sw, R.id.btn_left, -1, R.id.tab_layout, R.id.btn_down);
        wireFocus(R.id.btn_down, R.id.btn_center, R.id.btn_keypad_target, R.id.btn_sw, R.id.btn_se);
        wireFocus(R.id.btn_se, R.id.btn_right, -1, R.id.btn_down, -1);
        wireFocus(R.id.btn_keypad_target, R.id.btn_down, R.id.btn_step, R.id.tab_layout, -1);
        wireFocus(R.id.btn_step, R.id.btn_keypad_target, -1, R.id.tab_layout, -1);
        wireFocus(R.id.btn_bg, R.id.btn_toggle, 0, R.id.tab_style, R.id.btn_size_minus);
        wireFocus(R.id.btn_size_minus, R.id.btn_toggle, -1, R.id.btn_bg, R.id.btn_size_plus);
        wireFocus(R.id.btn_size_plus, R.id.btn_toggle, -1, R.id.btn_size_minus, R.id.btn_spec_values_only);
        wireFocus(R.id.btn_spec_values_only, R.id.btn_toggle_specs, R.id.btn_net_estimate, R.id.btn_size_plus, R.id.btn_spec_hide_empty);
        wireFocus(R.id.btn_spec_hide_empty, R.id.btn_toggle_specs, R.id.btn_net_estimate, R.id.btn_spec_values_only, -1);
        wireFocus(R.id.btn_net_estimate, R.id.btn_spec_values_only, R.id.btn_specs_size_minus, -1, -1);
        wireFocus(R.id.btn_specs_size_minus, R.id.btn_net_estimate, 0, R.id.btn_size_plus, R.id.btn_specs_size_plus);
        wireFocus(R.id.btn_specs_size_plus, R.id.btn_net_estimate, 0, R.id.btn_specs_size_minus, -1);
        wireFocus(R.id.btn_spec_source, 0, R.id.btn_spec_video, R.id.tab_style, R.id.btn_spec_mode);
        wireFocus(R.id.btn_spec_mode, 0, R.id.btn_spec_audio, R.id.btn_spec_source, R.id.btn_spec_res);
        wireFocus(R.id.btn_spec_res, 0, R.id.btn_spec_decoder, R.id.btn_spec_mode, R.id.btn_spec_fps);
        wireFocus(R.id.btn_spec_fps, 0, R.id.btn_spec_depth, R.id.btn_spec_res, R.id.btn_spec_total);
        wireFocus(R.id.btn_spec_total, 0, R.id.btn_spec_pixfmt, R.id.btn_spec_fps, -1);
        wireFocus(R.id.btn_spec_video, R.id.btn_spec_source, -1, R.id.tab_style, R.id.btn_spec_audio);
        wireFocus(R.id.btn_spec_audio, R.id.btn_spec_mode, -1, R.id.btn_spec_video, R.id.btn_spec_decoder);
        wireFocus(R.id.btn_spec_decoder, R.id.btn_spec_res, -1, R.id.btn_spec_audio, R.id.btn_spec_depth);
        wireFocus(R.id.btn_spec_depth, R.id.btn_spec_fps, -1, R.id.btn_spec_decoder, R.id.btn_spec_pixfmt);
        wireFocus(R.id.btn_spec_pixfmt, R.id.btn_spec_total, -1, R.id.btn_spec_depth, -1);
        wireFocus(R.id.btn_update, R.id.btn_toggle, -1, R.id.tab_about, R.id.btn_github);
        wireFocus(R.id.btn_github, R.id.btn_update, R.id.help_scroll, R.id.btn_update, R.id.help_scroll);
        wireFocus(R.id.help_scroll, -1, -1, R.id.btn_github, -1);
        wirePaletteEntryKeys();
    }

    private void wirePaletteEntryKeys() {
        View bg = findViewById(R.id.btn_bg);
        if (bg != null) {
            bg.setOnKeyListener(new View.OnKeyListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda32
                @Override // android.view.View.OnKeyListener
                public final boolean onKey(View view, int i, KeyEvent keyEvent) {
                    return MainActivity.this.lambda$wirePaletteEntryKeys$38(view, i, keyEvent);
                }
            });
        }
        wireSpecSizeDown(R.id.btn_specs_size_minus, 0);
        wireSpecSizeDown(R.id.btn_specs_size_plus, 7);
        wireChipUp(R.id.btn_spec_source, 0);
        wireChipUp(R.id.btn_spec_mode, 1);
        wireChipUp(R.id.btn_spec_res, 3);
        wireChipUp(R.id.btn_spec_fps, 6);
        wireChipUp(R.id.btn_spec_total, 7);
        View help = findViewById(R.id.help_scroll);
        if (help != null) {
            help.setOnKeyListener(new View.OnKeyListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda34
                @Override // android.view.View.OnKeyListener
                public final boolean onKey(View view, int i, KeyEvent keyEvent) {
                    return MainActivity.this.lambda$wirePaletteEntryKeys$39(view, i, keyEvent);
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ boolean lambda$wirePaletteEntryKeys$38(View v, int keyCode, KeyEvent event) {
        if (event.getAction() != 0 || keyCode != 20) {
            return false;
        }
        focusPaletteDot(R.id.palette_down, 0);
        return true;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ boolean lambda$wirePaletteEntryKeys$39(View v, int keyCode, KeyEvent event) {
        if (event.getAction() != 0) {
            return false;
        }
        if (keyCode == 20) {
            ((ScrollView) v).smoothScrollBy(0, dp(56.0f));
            return true;
        }
        if (keyCode != 19) {
            return false;
        }
        ((ScrollView) v).smoothScrollBy(0, -dp(56.0f));
        return true;
    }

    private void wireSpecSizeDown(int viewId, final int dotIdx) {
        View v = findViewById(viewId);
        if (v == null) {
            return;
        }
        v.setOnKeyListener(new View.OnKeyListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda36
            @Override // android.view.View.OnKeyListener
            public final boolean onKey(View view, int i, KeyEvent keyEvent) {
                return MainActivity.this.lambda$wireSpecSizeDown$40(dotIdx, view, i, keyEvent);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ boolean lambda$wireSpecSizeDown$40(int dotIdx, View view, int keyCode, KeyEvent event) {
        if (event.getAction() == 0 && keyCode == 20) {
            focusPaletteDot(R.id.palette_specs, dotIdx);
            return true;
        }
        return false;
    }

    private void wireChipUp(int viewId, final int dotIdx) {
        View v = findViewById(viewId);
        if (v == null) {
            return;
        }
        v.setOnKeyListener(new View.OnKeyListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda37
            @Override // android.view.View.OnKeyListener
            public final boolean onKey(View view, int i, KeyEvent keyEvent) {
                return MainActivity.this.lambda$wireChipUp$41(dotIdx, view, i, keyEvent);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ boolean lambda$wireChipUp$41(int dotIdx, View view, int keyCode, KeyEvent event) {
        if (event.getAction() == 0 && keyCode == 19) {
            focusPaletteDot(R.id.palette_specs, dotIdx);
            return true;
        }
        return false;
    }

    private void focusPaletteDot(int rowId, int index) {
        LinearLayout row = (LinearLayout) findViewById(rowId);
        if (row == null || row.getChildCount() == 0) {
            return;
        }
        if (index < 0) {
            index = 0;
        }
        if (index >= row.getChildCount()) {
            index = row.getChildCount() - 1;
        }
        row.getChildAt(index).requestFocus();
    }

    private void wireFocus(int id, int up, int down, int left, int right) {
        View v = findViewById(id);
        if (v == null) {
            return;
        }
        if (up != 0) {
            v.setNextFocusUpId(up < 0 ? id : up);
        }
        if (down != 0) {
            v.setNextFocusDownId(down < 0 ? id : down);
        }
        if (left != 0) {
            v.setNextFocusLeftId(left < 0 ? id : left);
        }
        if (right != 0) {
            v.setNextFocusRightId(right < 0 ? id : right);
        }
    }

    private void buildPalette(final LinearLayout row, final int target) {
        int selected;
        row.removeAllViews();
        if (target == 0) {
            selected = this.prefs.colorDown();
        } else {
            Prefs prefs = this.prefs;
            selected = target == 1 ? prefs.colorUp() : prefs.specsColor();
        }
        int size = dp(17.0f);
        int[] iArr = PALETTE;
        int length = iArr.length;
        for (int i = 0; i < length; i++) {
            final int color = iArr[i];
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.rightMargin = dp(5.0f);
            dot.setLayoutParams(lp);
            dot.setTag(Integer.valueOf(color));
            dot.setFocusable(true);
            dot.setClickable(true);
            Compat.setBg(dot, dotBackground(color, color == selected));
            dot.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.MainActivity.17
                @Override // android.view.View.OnClickListener
                public void onClick(View v) {
                    if (target == 0) {
                        MainActivity.this.prefs.setColorDown(color);
                    } else if (target == 1) {
                        MainActivity.this.prefs.setColorUp(color);
                    } else {
                        MainActivity.this.prefs.setSpecsColor(color);
                        OverlayService.requestSpecsRefresh();
                    }
                    MainActivity.this.refreshPalette(row, color);
                    MainActivity.this.updatePreviews();
                }
            });
            row.addView(dot);
        }
        final int count = row.getChildCount();
        for (int i2 = 0; i2 < count; i2++) {
            final int idx = i2;
            row.getChildAt(i2).setOnKeyListener(new View.OnKeyListener() { // from class: com.tv.overlay.MainActivity$$ExternalSyntheticLambda31
                @Override // android.view.View.OnKeyListener
                public final boolean onKey(View view, int i3, KeyEvent keyEvent) {
                    return MainActivity.this.lambda$buildPalette$42(idx, row, count, target, view, i3, keyEvent);
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ boolean lambda$buildPalette$42(int idx, LinearLayout row, int count, int target, View v, int keyCode, KeyEvent event) {
        if (event.getAction() != 0) {
            return false;
        }
        LinearLayout downRow = (LinearLayout) findViewById(R.id.palette_down);
        LinearLayout upRow = (LinearLayout) findViewById(R.id.palette_up);
        if (keyCode == 21) {
            if (idx > 0) {
                row.getChildAt(idx - 1).requestFocus();
            }
            return true;
        }
        if (keyCode == 22) {
            if (idx < count - 1) {
                row.getChildAt(idx + 1).requestFocus();
            }
            return true;
        }
        if (keyCode == 19) {
            if (target == 0) {
                focusView(R.id.btn_bg);
            } else if (target == 1 && downRow != null && idx < downRow.getChildCount()) {
                downRow.getChildAt(idx).requestFocus();
            } else if (target == 2) {
                focusView(idx < 4 ? R.id.btn_specs_size_minus : R.id.btn_specs_size_plus);
            }
            return true;
        }
        if (keyCode != 20) {
            return false;
        }
        if (target == 0 && upRow != null && idx < upRow.getChildCount()) {
            upRow.getChildAt(idx).requestFocus();
        } else if (target == 2) {
            focusSpecChipForPalette(idx);
        }
        return true;
    }

    private void focusView(int id) {
        View v = findViewById(id);
        if (v != null) {
            v.requestFocus();
        }
    }

    private void focusSpecChipForPalette(int idx) {
        int[] ids = {R.id.btn_spec_source, R.id.btn_spec_mode, R.id.btn_spec_mode, R.id.btn_spec_res, R.id.btn_spec_res, R.id.btn_spec_res, R.id.btn_spec_fps, R.id.btn_spec_total};
        if (idx < 0) {
            idx = 0;
        }
        if (idx >= ids.length) {
            idx = ids.length - 1;
        }
        focusView(ids[idx]);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refreshPalette(LinearLayout row, int selected) {
        for (int i = 0; i < row.getChildCount(); i++) {
            View v = row.getChildAt(i);
            int color = ((Integer) v.getTag()).intValue();
            Compat.setBg(v, dotBackground(color, color == selected));
        }
    }

    private Drawable dotBackground(int color, boolean selected) {
        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_focused}, flatDot(color, -34235, dp(2.0f), dp(3.0f)));
        sld.addState(new int[0], flatDot(color, selected ? -1 : 1157627903, selected ? dp(2.0f) : Math.max(1, dp(1.0f)), selected ? dp(3.0f) : dp(2.0f)));
        return sld;
    }

    private Drawable flatDot(int color, int ringColor, int ringWidth, int inset) {
        GradientDrawable outer = new GradientDrawable();
        outer.setShape(1);
        outer.setColor(0);
        outer.setStroke(Math.max(1, ringWidth), ringColor);
        GradientDrawable inner = new GradientDrawable();
        inner.setShape(1);
        inner.setColor(color);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{outer, inner});
        ld.setLayerInset(1, inset, inset, inset, inset);
        return ld;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dp(float v) {
        return Math.round(TypedValue.applyDimension(1, v, getResources().getDisplayMetrics()));
    }

    private String adbHint() {
        return getString(R.string.adb_hint_fmt, new Object[]{getPackageName()});
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void toast(int resId) {
        Toast.makeText(this, resId, 0).show();
    }
}
