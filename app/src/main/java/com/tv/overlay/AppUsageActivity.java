package com.tv.overlay;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/* JADX INFO: loaded from: classes.dex */
public class AppUsageActivity extends Activity {
    private static final int MODE_30D = 2;
    private static final int MODE_7D = 1;
    private static final int MODE_BOOT = 0;
    private static final int SORT_NAME_ASC = 2;
    private static final int SORT_NAME_DESC = 3;
    private static final int SORT_TRAFFIC_ASC = 1;
    private static final int SORT_TRAFFIC_DESC = 0;
    static volatile boolean isActive = false;
    private Adapter adapter;
    private Button btnRange;
    private ListView list;
    private Prefs prefs;
    private long rangeStart;
    private EditText searchBox;
    private String selectedPkg;
    private TextView sortNameChip;
    private TextView sortTrafficChip;
    private TextView tvEmpty;
    private TextView tvSummaryHead;
    private TextView tvSummaryRx;
    private TextView tvSummarySource;
    private TextView tvSummarySplit;
    private TextView tvSummaryTotal;
    private TextView tvSummaryTx;
    private int mode = 0;
    private int sort = 0;
    private boolean nameDesc = false;
    private boolean trafficDesc = true;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<AppUsageRepository.AppUsage> allData = new ArrayList();
    private final List<AppUsageRepository.AppUsage> data = new ArrayList();
    private String query = "";
    private boolean firstLoad = true;
    private volatile boolean loading = false;
    private int reloadSeq = 0;
    private volatile boolean alive = true;
    private boolean uiResumed = false;
    private final Collator collator = Collator.getInstance(Locale.getDefault());
    private final Runnable refreshTask = new Runnable() { // from class: com.tv.overlay.AppUsageActivity.1
        @Override // java.lang.Runnable
        public void run() {
            AppUsageActivity.this.reload();
            if (AppUsageActivity.this.alive) {
                AppUsageActivity.this.handler.postDelayed(this, 10000L);
            }
        }
    };

    @Override // android.app.Activity, android.view.ContextThemeWrapper, android.content.ContextWrapper
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(UiScale.wrapBaseContext(base));
    }

    @Override // android.app.Activity, android.view.Window.Callback
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            UiScale.applyImmersive(this);
        }
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle savedInstanceState) {
        UiScale.applyImmersive(this);
        super.onCreate(savedInstanceState);
        isActive = true;
        setContentView(R.layout.activity_app_usage);
        UiScale.applyImmersive(this);
        Compat.setBg(findViewById(R.id.usage_root), new DeckBackgroundDrawable(this));
        Fonts.apply(this, getWindow().getDecorView());
        ShizukuController.init(this);
        TrafficSplitTracker.ensureStarted(this);
        this.prefs = new Prefs(this);
        this.sort = this.prefs.usageSort();
        this.nameDesc = this.sort == 3;
        this.trafficDesc = this.sort != 1;
        this.tvSummaryHead = (TextView) findViewById(R.id.tv_summary_head);
        this.tvSummarySource = (TextView) findViewById(R.id.tv_summary_source);
        this.tvSummaryTotal = (TextView) findViewById(R.id.tv_summary_total);
        this.tvSummaryRx = (TextView) findViewById(R.id.tv_summary_rx);
        this.tvSummaryTx = (TextView) findViewById(R.id.tv_summary_tx);
        this.tvSummarySplit = (TextView) findViewById(R.id.tv_summary_split);
        this.tvEmpty = (TextView) findViewById(R.id.tv_empty);
        this.searchBox = (EditText) findViewById(R.id.et_search);
        this.btnRange = (Button) findViewById(R.id.btn_range);
        this.list = (ListView) findViewById(R.id.list);
        this.searchBox.setCompoundDrawablesWithIntrinsicBounds(new UsageGlyphDrawable(this, 0, -7498077), (Drawable) null, (Drawable) null, (Drawable) null);
        this.searchBox.setCompoundDrawablePadding(dp(10));
        this.btnRange.setCompoundDrawablesWithIntrinsicBounds(new UsageGlyphDrawable(this, 1, -10231629), (Drawable) null, (Drawable) null, (Drawable) null);
        this.btnRange.setCompoundDrawablePadding(dp(7));
        Button btnBack = (Button) findViewById(R.id.btn_back);
        btnBack.setCompoundDrawablesWithIntrinsicBounds(new UsageGlyphDrawable(this, 2, -4669236), (Drawable) null, (Drawable) null, (Drawable) null);
        btnBack.setCompoundDrawablePadding(dp(7));
        this.sortNameChip = (TextView) findViewById(R.id.sort_name);
        this.sortTrafficChip = (TextView) findViewById(R.id.sort_traffic);
        this.sortNameChip.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda0
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                AppUsageActivity.this.lambda$onCreate$0(view);
            }
        });
        this.sortTrafficChip.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda7
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                AppUsageActivity.this.lambda$onCreate$1(view);
            }
        });
        this.adapter = new Adapter();
        this.list.setAdapter((ListAdapter) this.adapter);
        this.list.setItemsCanFocus(false);
        this.list.setEmptyView(this.tvEmpty);
        this.list.setOnItemClickListener(new AdapterView.OnItemClickListener() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda8
            @Override // android.widget.AdapterView.OnItemClickListener
            public final void onItemClick(AdapterView adapterView, View view, int i, long j) {
                AppUsageActivity.this.lambda$onCreate$2(adapterView, view, i, j);
            }
        });
        this.searchBox.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda9
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                AppUsageActivity.this.lambda$onCreate$3(view);
            }
        });
        this.searchBox.setOnEditorActionListener(new TextView.OnEditorActionListener() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda10
            @Override // android.widget.TextView.OnEditorActionListener
            public final boolean onEditorAction(TextView textView, int i, KeyEvent keyEvent) {
                return AppUsageActivity.this.lambda$onCreate$4(textView, i, keyEvent);
            }
        });
        this.searchBox.addTextChangedListener(new TextWatcher() { // from class: com.tv.overlay.AppUsageActivity.2
            @Override // android.text.TextWatcher
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override // android.text.TextWatcher
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override // android.text.TextWatcher
            public void afterTextChanged(Editable s) {
                String q = s == null ? "" : s.toString();
                if (!q.equals(AppUsageActivity.this.query)) {
                    AppUsageActivity.this.query = q;
                    AppUsageActivity.this.applyView();
                }
            }
        });
        this.btnRange.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda11
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                AppUsageActivity.this.lambda$onCreate$5(view);
            }
        });
        if (Compat.isLegacyUsage()) {
            this.mode = 0;
            this.btnRange.setEnabled(false);
            this.btnRange.setAlpha(0.6f);
        }
        btnBack.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda12
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                AppUsageActivity.this.lambda$onCreate$6(view);
            }
        });
        updateRangeButton();
        updateSortChips();
        reload();
        this.list.postDelayed(new Runnable() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda13
            @Override // java.lang.Runnable
            public final void run() {
                AppUsageActivity.this.lambda$onCreate$7();
            }
        }, 500L);
        this.handler.postDelayed(new Runnable() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda14
            @Override // java.lang.Runnable
            public final void run() {
                AppUsageActivity.this.lambda$onCreate$8();
            }
        }, 2800L);
        this.handler.postDelayed(this.refreshTask, 10000L);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$0(View v) {
        onSortChipClick(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$1(View v) {
        onSortChipClick(false);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$2(AdapterView parent, View view, int position, long id) {
        if (position < 0 || position >= this.data.size()) {
            return;
        }
        showAppDialog(this.data.get(position));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$3(View v) {
        this.searchBox.requestFocus();
        showIme();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ boolean lambda$onCreate$4(TextView v, int actionId, KeyEvent event) {
        if (actionId != 3 && actionId != 6 && actionId != 2) {
            return false;
        }
        hideIme();
        if (!this.data.isEmpty()) {
            this.list.requestFocus();
            if (this.list.getSelectedItemPosition() < 0) {
                this.list.setSelection(0);
                return true;
            }
            return true;
        }
        this.sortNameChip.requestFocus();
        return true;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$5(View v) {
        if (Compat.isLegacyUsage()) {
            toastLegacy();
            return;
        }
        this.mode = (this.mode + 1) % 3;
        updateRangeButton();
        reload();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$6(View v) {
        finish();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$7() {
        if (this.alive) {
            this.searchBox.setFocusable(true);
            this.searchBox.setFocusableInTouchMode(true);
            if (!this.searchBox.hasFocus()) {
                this.list.requestFocus();
                if (this.list.getSelectedItemPosition() >= 0 || this.data.isEmpty()) {
                    return;
                }
                this.list.setSelection(0);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onCreate$8() {
        if (!this.alive || this.mode != 0) {
            return;
        }
        reload();
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        this.uiResumed = true;
        final View decor = getWindow().getDecorView();
        decor.post(new Runnable() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda6
            @Override // java.lang.Runnable
            public final void run() {
                AppUsageActivity.this.lambda$onResume$9(decor);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onResume$9(View decor) {
        if (this.uiResumed && !isFinishing()) {
            OverlayService.attachUiHost(getApplicationContext(), getWindowManager(), decor.getWindowToken());
        }
    }

    @Override // android.app.Activity
    protected void onPause() {
        this.uiResumed = false;
        OverlayService.detachUiHost();
        super.onPause();
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        this.alive = false;
        isActive = false;
        if (!OverlayService.running) {
            TrafficSplitTracker.stop();
        }
        this.handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void showIme() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService("input_method");
            if (imm != null) {
                imm.showSoftInput(this.searchBox, 1);
            }
        } catch (Throwable th) {
        }
    }

    private void hideIme() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService("input_method");
            if (imm != null) {
                imm.hideSoftInputFromWindow(this.searchBox.getWindowToken(), 0);
            }
        } catch (Throwable th) {
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void updateRangeButton() {
        switch (this.mode) {
            case 1:
                this.btnRange.setText(R.string.btn_range_7d);
                break;
            case 2:
                this.btnRange.setText(R.string.btn_range_30d);
                break;
            default:
                this.btnRange.setText(R.string.btn_range_boot);
                break;
        }
    }

    private void onSortChipClick(boolean z) {
        if (!z) {
            if (this.sort == 1 || this.sort == 0) {
                this.trafficDesc = !this.trafficDesc;
            }
            this.sort = 1 ^ (this.trafficDesc ? 1 : 0);
        } else {
            if (this.sort == 2 || this.sort == 3) {
                this.nameDesc = true ^ this.nameDesc;
            }
            this.sort = this.nameDesc ? 3 : 2;
        }
        this.prefs.setUsageSort(this.sort);
        updateSortChips();
        // 切换排序后回到新列表顶部，不沿用旧排序下的选中项，避免列表滚动定位到旧应用
        this.selectedPkg = null;
        applyView(false);
    }

    private void updateSortChips() {
        if (this.sortNameChip != null) {
            boolean active = this.sort == 2 || this.sort == 3;
            this.sortNameChip.setSelected(active);
            // 名称↑ 表示 A→Z，名称↓ 表示 Z→A
            this.sortNameChip.setText(this.nameDesc ? R.string.sort_name_desc : R.string.sort_name_asc);
            this.sortNameChip.setTextColor(active ? -1441800 : -3550757);
        }
        if (this.sortTrafficChip != null) {
            boolean active2 = this.sort == 1 || this.sort == 0;
            this.sortTrafficChip.setSelected(active2);
            this.sortTrafficChip.setText(this.trafficDesc ? R.string.sort_traffic_desc : R.string.sort_traffic_asc);
            this.sortTrafficChip.setTextColor(active2 ? -1441800 : -3550757);
        }
    }

    private long startTime() {
        long now = System.currentTimeMillis();
        switch (this.mode) {
            case 1:
                return now - 604800000;
            case 2:
                return now - 2592000000L;
            default:
                return AppUsageRepository.bootTimeMillis();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void reload() {
        final long start = startTime();
        final long end = System.currentTimeMillis();
        final int seq = ++this.reloadSeq;
        this.loading = true;
        this.rangeStart = start;
        new Thread(new Runnable() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda5
            @Override // java.lang.Runnable
            public final void run() {
                AppUsageActivity.this.lambda$reload$12(start, end, seq);
            }
        }, "usage-query").start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$reload$12(long start, long end, final int seq) {
        try {
            final List<AppUsageRepository.AppUsage> result = AppUsageRepository.query(getApplicationContext(), start, end);
            runOnUiThread(new Runnable() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda3
                @Override // java.lang.Runnable
                public final void run() {
                    AppUsageActivity.this.lambda$reload$11(result, seq);
                }
            });
        } catch (Throwable t) {
            runOnUiThread(new Runnable() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda2
                @Override // java.lang.Runnable
                public final void run() {
                    AppUsageActivity.this.lambda$reload$10(t, seq);
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$reload$10(Throwable t, int seq) {
        if (seq != this.reloadSeq || !this.alive) {
            return;
        }
        this.loading = false;
        this.tvSummaryHead.setText(getString(R.string.load_failed_fmt, new Object[]{t.getClass().getSimpleName()}));
        this.tvSummaryHead.setTextColor(-804789);
        this.tvSummarySource.setVisibility(8);
        this.tvSummaryTotal.setText("--");
        this.tvSummaryRx.setText("--");
        this.tvSummaryTx.setText("--");
        this.tvSummarySplit.setText("--");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$reload$11(List result, int seq) {
        if (seq != this.reloadSeq || !this.alive) {
            return;
        }
        this.loading = false;
        this.allData.clear();
        this.allData.addAll(result);
        applyView();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyView() {
        applyView(true);
    }

    private void applyView(boolean preserveSelection) {
        String keepPkg = preserveSelection ? this.selectedPkg : null;
        int sel = preserveSelection ? this.list.getSelectedItemPosition() : -1;
        if (preserveSelection && sel >= 0 && sel < this.data.size()) {
            keepPkg = this.data.get(sel).packageName;
        }
        sortData();
        rebuildVisible();
        this.adapter.notifyDataSetChanged();
        String q = this.query.trim();
        this.tvEmpty.setText(q.isEmpty() ? R.string.usage_empty : R.string.usage_empty_search);
        updateSummary();
        boolean restored = false;
        if (preserveSelection && keepPkg != null) {
            this.selectedPkg = keepPkg;
            for (int i = 0; i < this.data.size(); i++) {
                if (keepPkg.equals(this.data.get(i).packageName)) {
                    this.list.setSelection(i);
                    restored = true;
                    break;
                }
            }
        } else if (!preserveSelection) {
            this.selectedPkg = null;
        }
        if (!restored && !this.data.isEmpty()) {
            this.list.setSelection(0);
        }
        if (this.firstLoad && !this.data.isEmpty()) {
            this.firstLoad = false;
            this.list.post(new Runnable() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda4
                @Override // java.lang.Runnable
                public final void run() {
                    AppUsageActivity.this.lambda$applyView$13();
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$applyView$13() {
        if (this.alive && !this.searchBox.hasFocus()) {
            this.list.requestFocus();
            this.list.setSelection(0);
        }
    }

    private void rebuildVisible() {
        this.data.clear();
        String q = this.query.trim().toLowerCase(Locale.getDefault());
        if (q.isEmpty()) {
            this.data.addAll(this.allData);
            return;
        }
        for (AppUsageRepository.AppUsage u : this.allData) {
            if (matches(u, q)) {
                this.data.add(u);
            }
        }
    }

    private boolean matches(AppUsageRepository.AppUsage u, String lowerQuery) {
        String label = nameOf(u).toLowerCase(Locale.getDefault());
        if (label.contains(lowerQuery)) {
            return true;
        }
        return u.packageName != null && u.packageName.toLowerCase(Locale.getDefault()).contains(lowerQuery);
    }

    private void sortData() {
        Collections.sort(this.allData, new Comparator<AppUsageRepository.AppUsage>() { // from class: com.tv.overlay.AppUsageActivity.3
            @Override // java.util.Comparator
            public int compare(AppUsageRepository.AppUsage a, AppUsageRepository.AppUsage b) {
                int mode = AppUsageActivity.this.sort;
                // 名称排序必须覆盖全部应用（含当前区间无流量的应用），不能把它们固定按 A→Z 放在尾部
                if (mode == 2 || mode == 3) {
                    int nc = AppUsageActivity.this.collator.compare(AppUsageActivity.this.nameOf(a), AppUsageActivity.this.nameOf(b));
                    if (mode == 3) {
                        nc = -nc;
                    }
                    return nc != 0 ? nc : Compat.cmp(b.total(), a.total());
                }
                boolean at = a.hasTraffic();
                boolean bt = b.hasTraffic();
                if (at != bt) {
                    return at ? -1 : 1;
                }
                if (!at) {
                    return AppUsageActivity.this.collator.compare(AppUsageActivity.this.nameOf(a), AppUsageActivity.this.nameOf(b));
                }
                switch (mode) {
                    case 1:
                        int c = Compat.cmp(a.total(), b.total());
                        return c != 0 ? c : AppUsageActivity.this.nameOf(a).compareToIgnoreCase(AppUsageActivity.this.nameOf(b));
                    default:
                        int c4 = Compat.cmp(b.total(), a.total());
                        return c4 != 0 ? c4 : AppUsageActivity.this.collator.compare(AppUsageActivity.this.nameOf(a), AppUsageActivity.this.nameOf(b));
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String nameOf(AppUsageRepository.AppUsage u) {
        String s = u.label == null ? u.packageName : u.label;
        return s == null ? "" : s;
    }

    private void updateSummary() {
        int sourceRes;
        String splitPart;
        Set<Integer> counted = new HashSet<>();
        long rx = 0;
        long tx = 0;
        long lan = 0;
        long wan = 0;
        boolean anySplit = false;
        int withTraffic = 0;
        for (AppUsageRepository.AppUsage u : this.data) {
            if (u.hasTraffic()) {
                withTraffic++;
                if (counted.add(Integer.valueOf(u.uid))) {
                    rx += u.rx;
                    tx += u.tx;
                    if (this.mode == 0 && u.split != null) {
                        lan += u.split.lanTotal();
                        wan += u.split.wanTotal();
                        anySplit = true;
                    }
                }
            }
        }
        Object from = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(new Date(this.rangeStart));
        if (AppUsageRepository.lastFromSystemStats) {
            sourceRes = R.string.source_system;
        } else if (Compat.isLegacyUsage()) {
            sourceRes = R.string.source_legacy;
        } else {
            sourceRes = R.string.source_fallback;
        }
        String source = getString(sourceRes);
        String q = this.query.trim();
        String head = q.isEmpty() ? getString(R.string.summary_head_fmt, new Object[]{from, Integer.valueOf(this.data.size()), Integer.valueOf(withTraffic)}) : getString(R.string.summary_head_filter_fmt, new Object[]{q, Integer.valueOf(this.data.size()), Integer.valueOf(withTraffic)});
        boolean granted = ShizukuController.isGranted(this);
        if (this.mode != 0) {
            splitPart = getString(R.string.summary_split_boot_only);
        } else if (!granted) {
            splitPart = getString(R.string.summary_split_need_shizuku);
        } else {
            splitPart = !anySplit ? getString(R.string.summary_split_pending) : getString(R.string.summary_split_fmt, new Object[]{Fmt.volume(lan), Fmt.volume(wan)});
        }
        boolean sourceOk = AppUsageRepository.lastFromSystemStats;
        this.tvSummaryHead.setText(head);
        this.tvSummaryHead.setTextColor(sourceOk ? -4669236 : -804789);
        this.tvSummarySource.setVisibility(0);
        this.tvSummarySource.setText(source);
        this.tvSummarySource.setTextColor(sourceOk ? -7540780 : -804789);
        this.tvSummarySource.setBackgroundResource(sourceOk ? R.drawable.bg_usage_tag : R.drawable.bg_usage_tag_warn);
        this.tvSummaryTotal.setText(Fmt.volume(rx + tx));
        this.tvSummaryRx.setText(Fmt.volume(rx));
        this.tvSummaryTx.setText(Fmt.volume(tx));
        this.tvSummarySplit.setText(splitPart);
        boolean splitReady = this.mode == 0 && granted && anySplit;
        this.tvSummarySplit.setTextColor(splitReady ? -3550757 : -7498077);
    }

    private void toastLegacy() {
        Toast.makeText(this, R.string.toast_usage_legacy, 0).show();
    }

    private SpannableStringBuilder arrowLine(long rx, long tx) {
        String down = "↓ " + Fmt.volume(rx);
        String up = "↑ " + Fmt.volume(tx);
        String line = down + "\u3000" + up;
        SpannableStringBuilder rich = new SpannableStringBuilder(line);
        rich.setSpan(new ForegroundColorSpan(-7678721), 0, down.length(), 33);
        rich.setSpan(new ForegroundColorSpan(-23428), down.length() + 1, line.length(), 33);
        return rich;
    }

    private void showAppDialog(AppUsageRepository.AppUsage u) {
        String hint;
        this.selectedPkg = u.packageName;
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(1);
        dialog.setContentView(R.layout.dialog_app_usage);
        dialog.setCanceledOnTouchOutside(true);
        ImageView icon = (ImageView) dialog.findViewById(R.id.dlg_icon);
        if (u.icon != null) {
            icon.setImageDrawable(u.icon);
        } else {
            icon.setImageResource(android.R.drawable.sym_def_app_icon);
        }
        TextView name = (TextView) dialog.findViewById(R.id.dlg_name);
        name.setText(nameOf(u));
        TextView pkg = (TextView) dialog.findViewById(R.id.dlg_pkg);
        String pkgText = u.packageName;
        if (u.shared) {
            pkgText = pkgText + " · " + getString(R.string.dialog_uid_shared);
        }
        pkg.setText(pkgText);
        TextView type = (TextView) dialog.findViewById(R.id.dlg_type);
        if (u.system) {
            type.setText(R.string.type_system);
            type.setBackgroundResource(R.drawable.bg_usage_tag_neutral);
            type.setTextColor(-4669236);
        } else {
            type.setText(R.string.type_user);
            type.setBackgroundResource(R.drawable.bg_usage_tag);
            type.setTextColor(-7540780);
        }
        ((TextView) dialog.findViewById(R.id.dlg_total)).setText(Fmt.volume(u.total()));
        ((TextView) dialog.findViewById(R.id.dlg_rx)).setText(Fmt.volume(u.rx));
        ((TextView) dialog.findViewById(R.id.dlg_tx)).setText(Fmt.volume(u.tx));
        LinearLayout splitBoxes = (LinearLayout) dialog.findViewById(R.id.dlg_split_boxes);
        TextView splitStatus = (TextView) dialog.findViewById(R.id.dlg_split_status);
        boolean showSplit = this.mode == 0 && u.split != null;
        if (!showSplit) {
            splitBoxes.setVisibility(8);
            splitStatus.setVisibility(0);
            if (this.mode != 0) {
                hint = getString(R.string.dialog_split_boot_only);
            } else {
                hint = !ShizukuController.isGranted(this) ? getString(R.string.dialog_split_need_shizuku) : getString(R.string.dialog_split_pending);
            }
            splitStatus.setText(hint);
        } else {
            splitBoxes.setVisibility(0);
            splitStatus.setVisibility(8);
            ((TextView) dialog.findViewById(R.id.dlg_lan_total)).setText(Fmt.volume(u.split.lanTotal()));
            ((TextView) dialog.findViewById(R.id.dlg_wan_total)).setText(Fmt.volume(u.split.wanTotal()));
            ((TextView) dialog.findViewById(R.id.dlg_lan_detail)).setText(arrowLine(u.split.lanRx, u.split.lanTx));
            ((TextView) dialog.findViewById(R.id.dlg_wan_detail)).setText(arrowLine(u.split.wanRx, u.split.wanTx));
        }
        dialog.findViewById(R.id.dlg_no_traffic).setVisibility(u.hasTraffic() ? 8 : 0);
        Button close = (Button) dialog.findViewById(R.id.dlg_close);
        close.setOnClickListener(new View.OnClickListener() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda15
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                dialog.dismiss();
            }
        });
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() { // from class: com.tv.overlay.AppUsageActivity$$ExternalSyntheticLambda1
            @Override // android.content.DialogInterface.OnDismissListener
            public final void onDismiss(DialogInterface dialogInterface) {
                AppUsageActivity.this.lambda$showAppDialog$15(dialogInterface);
            }
        });
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.addFlags(2);
            w.setDimAmount(0.66f);
        }
        dialog.show();
        if (w != null) {
            float density = getResources().getDisplayMetrics().density;
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int width = Math.min(screenW - ((int) (40.0f * density)), (int) (560.0f * density));
            if (width < ((int) (280.0f * density))) {
                width = screenW - ((int) (24.0f * density));
            }
            w.setLayout(width, -2);
            w.setGravity(17);
        }
        try {
            Fonts.apply(this, dialog.getWindow().getDecorView());
        } catch (Throwable th) {
        }
        close.requestFocus();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$showAppDialog$15(DialogInterface d) {
        if (this.list != null) {
            this.list.requestFocus();
        }
    }

    private class Adapter extends BaseAdapter {
        private Adapter() {
        }

        @Override // android.widget.Adapter
        public int getCount() {
            return AppUsageActivity.this.data.size();
        }

        @Override // android.widget.Adapter
        public Object getItem(int position) {
            return AppUsageActivity.this.data.get(position);
        }

        @Override // android.widget.Adapter
        public long getItemId(int position) {
            return position;
        }

        @Override // android.widget.Adapter
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = LayoutInflater.from(AppUsageActivity.this).inflate(R.layout.item_app, parent, false);
            }
            AppUsageRepository.AppUsage u = (AppUsageRepository.AppUsage) AppUsageActivity.this.data.get(position);
            ImageView icon = (ImageView) v.findViewById(R.id.iv_icon);
            TextView name = (TextView) v.findViewById(R.id.tv_name);
            TextView pkg = (TextView) v.findViewById(R.id.tv_pkg);
            TextView total = (TextView) v.findViewById(R.id.tv_total);
            TextView detail = (TextView) v.findViewById(R.id.tv_detail);
            TextView split = (TextView) v.findViewById(R.id.tv_split);
            if (u.icon != null) {
                icon.setImageDrawable(u.icon);
            } else {
                icon.setImageResource(android.R.drawable.sym_def_app_icon);
            }
            name.setTypeface(Fonts.bold(AppUsageActivity.this));
            pkg.setTypeface(Fonts.regular(AppUsageActivity.this));
            total.setTypeface(Fonts.bold(AppUsageActivity.this));
            detail.setTypeface(Fonts.regular(AppUsageActivity.this));
            split.setTypeface(Fonts.regular(AppUsageActivity.this));
            name.setText(AppUsageActivity.this.nameOf(u));
            String pkgText = u.packageName;
            if (u.shared) {
                pkgText = pkgText + AppUsageActivity.this.getString(R.string.item_shared_suffix);
            }
            pkg.setText(pkgText);
            boolean has = u.hasTraffic();
            name.setTextColor(has ? -724502 : -7365720);
            pkg.setTextColor(has ? -7498077 : -8878959);
            total.setTextColor(has ? -724502 : -7892064);
            detail.setTextColor(has ? -5589822 : -7892064);
            total.setText(has ? Fmt.volume(u.total()) : "0 B");
            if (has) {
                String down = "↓ " + Fmt.volume(u.rx);
                String up = "↑ " + Fmt.volume(u.tx);
                String line = down + "\u3000" + up;
                SpannableStringBuilder rich = new SpannableStringBuilder(line);
                rich.setSpan(new ForegroundColorSpan(-7678721), 0, down.length(), 33);
                rich.setSpan(new ForegroundColorSpan(-23428), down.length() + 1, line.length(), 33);
                detail.setText(rich);
            } else {
                detail.setText(R.string.item_no_traffic);
            }
            if (AppUsageActivity.this.mode == 0) {
                split.setVisibility(0);
                if (has && u.split != null) {
                    split.setText(AppUsageActivity.this.getString(R.string.item_split_fmt, new Object[]{Fmt.volume(u.split.lanTotal()), Fmt.volume(u.split.wanTotal())}));
                    split.setTextColor(-5258282);
                } else {
                    split.setText(R.string.item_split_empty);
                    split.setTextColor(has ? -7562841 : -7892064);
                }
            } else {
                split.setVisibility(8);
            }
            return v;
        }
    }
}
