package com.tv.overlay;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.format.Formatter;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Custom update dialog: available -> downloading -> verifying -> installer, or failed. */
final class UpdateDialog {
    interface Host {
        void onInstallRequested();

        void onOpenReleases();

        void onDismissed();
    }

    private static final int MODE_AUTO = 0;
    private static final int MODE_GITHUB = 1;
    private static final int MODE_PROXY = 2;

    private static final int PROXY_FAST = 0;
    private static final int PROXY_ORG = 1;

    private static final int STATE_AVAILABLE = 0;
    private static final int STATE_DOWNLOADING = 1;
    private static final int STATE_VERIFYING = 2;
    private static final int STATE_FAILED = 3;

    private final Activity activity;
    private final Context ctx;
    private final UpdateChecker.Info info;
    private final Host host;
    private final boolean chinese;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Dialog dialog;

    private LinearLayout panel;
    private View stateAvailable;
    private View stateDownloading;
    private View stateVerifying;
    private View stateFailed;

    private Button btnAuto;
    private Button btnGithub;
    private Button btnProxy;
    private Button btnProxyFast;
    private Button btnProxyOrg;
    private Button btnLater;
    private Button btnUpdateNow;
    private Button btnCancel;
    private Button btnFailedClose;
    private Button btnFailedReleases;
    private Button btnFailedRetry;
    private View proxyRow;
    private TextView tvSourceState;
    private TextView tvHelper;
    private TextView tvChangelog;
    private ScrollView changelogScroll;
    private TextView tvUpdateBadgeVersion;
    private TextView tvDownloadBadgeVersion;
    private TextView tvVerifyBadgeVersion;
    private TextView tvCurrentVersion;
    private TextView tvNewVersion;
    private TextView tvDownloadSub;
    private TextView tvDownloadStatus;
    private TextView tvDownloadPercent;
    private TextView tvDownloadSize;
    private TextView tvDownloadSpeed;
    private TextView tvSourcePill;
    private TextView tvSourceNote;
    private TextView tvFailedDetail;
    private UpdateProgressView progressView;
    private UpdateProgressView verifyProgressView;

    private int state = STATE_AVAILABLE;
    private int sourceMode = MODE_AUTO;
    private int proxyChoice = PROXY_FAST;
    private UpdateInstaller.DownloadTask task;
    private UpdateInstaller.Source currentSource;
    private long verifyingShownAt;
    private boolean installRequested;
    private boolean closed;
    private boolean dismissNotified;

    UpdateDialog(Activity activity, UpdateChecker.Info info, Host host) {
        this.activity = activity;
        this.ctx = activity;
        this.info = info;
        this.host = host;
        this.chinese = L10n.isChinese(activity);
        this.dialog = new Dialog(activity);
    }

    boolean isShowing() {
        return !closed && dialog.isShowing();
    }

    void close() {
        dismissQuietly();
    }

    void show() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_update);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setCancelable(true);
        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface d) {
                handleBack();
            }
        });
        dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                    handleBack();
                    return true;
                }
                return false;
            }
        });
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                closed = true;
                cancelTask();
                handler.removeCallbacksAndMessages(null);
                if (!dismissNotified) {
                    dismissNotified = true;
                    host.onDismissed();
                }
            }
        });
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            UiScale.applyImmersive(w);
        }
        bindViews();
        try {
            Fonts.apply(ctx, w == null ? dialog.getWindow().getDecorView() : w.getDecorView());
        } catch (Throwable ignored) {
        }
        bindInfo();
        bindListeners();
        updateSourceUi();
        showState(STATE_AVAILABLE);
        w.getDecorView().post(new Runnable() {
            @Override
            public void run() {
                if (!closed && btnUpdateNow != null) {
                    btnUpdateNow.requestFocus();
                }
            }
        });
    }

    private void bindViews() {
        panel = (LinearLayout) dialog.findViewById(R.id.update_panel);
        stateAvailable = dialog.findViewById(R.id.update_state_available);
        stateDownloading = dialog.findViewById(R.id.update_state_downloading);
        stateVerifying = dialog.findViewById(R.id.update_state_verifying);
        stateFailed = dialog.findViewById(R.id.update_state_failed);

        btnAuto = (Button) dialog.findViewById(R.id.btn_update_auto);
        btnGithub = (Button) dialog.findViewById(R.id.btn_update_github);
        btnProxy = (Button) dialog.findViewById(R.id.btn_update_proxy);
        btnProxyFast = (Button) dialog.findViewById(R.id.btn_update_proxy_fast);
        btnProxyOrg = (Button) dialog.findViewById(R.id.btn_update_proxy_org);
        btnLater = (Button) dialog.findViewById(R.id.btn_update_later);
        btnUpdateNow = (Button) dialog.findViewById(R.id.btn_update_now);
        btnCancel = (Button) dialog.findViewById(R.id.btn_update_cancel);
        btnFailedClose = (Button) dialog.findViewById(R.id.btn_failed_close);
        btnFailedReleases = (Button) dialog.findViewById(R.id.btn_failed_releases);
        btnFailedRetry = (Button) dialog.findViewById(R.id.btn_failed_retry);

        proxyRow = dialog.findViewById(R.id.update_proxy_row);
        tvSourceState = (TextView) dialog.findViewById(R.id.tv_update_source_state);
        tvHelper = (TextView) dialog.findViewById(R.id.tv_update_helper);
        tvChangelog = (TextView) dialog.findViewById(R.id.tv_update_changelog);
        changelogScroll = (ScrollView) dialog.findViewById(R.id.update_changelog_scroll);

        tvUpdateBadgeVersion = (TextView) dialog.findViewById(R.id.tv_update_badge_version);
        tvDownloadBadgeVersion = (TextView) dialog.findViewById(R.id.tv_download_badge_version);
        tvVerifyBadgeVersion = (TextView) dialog.findViewById(R.id.tv_verify_badge_version);
        tvCurrentVersion = (TextView) dialog.findViewById(R.id.tv_update_current_version);
        tvNewVersion = (TextView) dialog.findViewById(R.id.tv_update_new_version);
        tvDownloadSub = (TextView) dialog.findViewById(R.id.tv_download_sub);
        tvDownloadStatus = (TextView) dialog.findViewById(R.id.tv_download_status);
        tvDownloadPercent = (TextView) dialog.findViewById(R.id.tv_download_percent);
        tvDownloadSize = (TextView) dialog.findViewById(R.id.tv_download_size);
        tvDownloadSpeed = (TextView) dialog.findViewById(R.id.tv_download_speed);
        tvSourcePill = (TextView) dialog.findViewById(R.id.tv_source_pill);
        tvSourceNote = (TextView) dialog.findViewById(R.id.tv_source_note);
        tvFailedDetail = (TextView) dialog.findViewById(R.id.tv_failed_detail);
        progressView = (UpdateProgressView) dialog.findViewById(R.id.update_progress);
        verifyProgressView = (UpdateProgressView) dialog.findViewById(R.id.update_verify_progress);
        verifyProgressView.setMint(true);
        verifyProgressView.setFraction(1f);
    }

    private void bindInfo() {
        String v = "v" + info.versionName;
        tvUpdateBadgeVersion.setText(v);
        tvDownloadBadgeVersion.setText(v);
        tvVerifyBadgeVersion.setText(v);
        long curCode = 0;
        String curName = "?";
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            curCode = UpdateInstaller.versionCodeOf(pi);
            curName = pi.versionName == null ? "?" : pi.versionName;
        } catch (Throwable ignored) {
        }
        tvCurrentVersion.setText(ctx.getString(R.string.update_version_value_fmt, curName, curCode));
        tvNewVersion.setText(ctx.getString(R.string.update_version_value_fmt, info.versionName, info.versionCode));
        tvDownloadSub.setText(ctx.getString(R.string.update_downloading_sub_fmt, info.versionName));
        String log = info.changelogFor(chinese);
        if (log == null || log.trim().isEmpty()) {
            log = ctx.getString(R.string.update_no_changelog);
        }
        tvChangelog.setText(formatChangelog(log));
    }

    private void bindListeners() {
        btnAuto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sourceMode = MODE_AUTO;
                updateSourceUi();
            }
        });
        btnGithub.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sourceMode = MODE_GITHUB;
                updateSourceUi();
            }
        });
        btnProxy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sourceMode = MODE_PROXY;
                updateSourceUi();
            }
        });
        btnProxyFast.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                proxyChoice = PROXY_FAST;
                updateSourceUi();
            }
        });
        btnProxyOrg.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                proxyChoice = PROXY_ORG;
                updateSourceUi();
            }
        });
        btnLater.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissQuietly();
            }
        });
        btnUpdateNow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startDownload();
            }
        });
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cancelAndDismiss();
            }
        });
        btnFailedClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissQuietly();
            }
        });
        btnFailedReleases.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.onOpenReleases();
            }
        });
        btnFailedRetry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startDownload();
            }
        });
    }

    private void updateSourceUi() {
        btnAuto.setSelected(sourceMode == MODE_AUTO);
        btnGithub.setSelected(sourceMode == MODE_GITHUB);
        btnProxy.setSelected(sourceMode == MODE_PROXY);
        btnProxyFast.setSelected(proxyChoice == PROXY_FAST);
        btnProxyOrg.setSelected(proxyChoice == PROXY_ORG);
        proxyRow.setVisibility(sourceMode == MODE_PROXY ? View.VISIBLE : View.GONE);
        String sourceName;
        int helper;
        if (sourceMode == MODE_AUTO) {
            sourceName = ctx.getString(R.string.update_source_auto);
            helper = R.string.update_mode_auto_note;
        } else if (sourceMode == MODE_GITHUB) {
            sourceName = ctx.getString(R.string.update_source_github);
            helper = R.string.update_mode_github_note;
        } else {
            sourceName = ctx.getString(R.string.update_source_proxy);
            helper = R.string.update_mode_proxy_note;
        }
        tvSourceState.setText(ctx.getString(R.string.update_source_state_fmt, sourceName));
        tvHelper.setText(helper);
        wireAvailableFocus();
    }

    private void wireAvailableFocus() {
        boolean proxyVisible = sourceMode == MODE_PROXY;
        int downFromSource = proxyVisible ? btnProxyFast.getId() : changelogScroll.getId();

        btnAuto.setNextFocusRightId(btnGithub.getId());
        btnGithub.setNextFocusLeftId(btnAuto.getId());
        btnGithub.setNextFocusRightId(btnProxy.getId());
        btnProxy.setNextFocusLeftId(btnGithub.getId());
        btnProxy.setNextFocusRightId(btnProxy.getId());

        btnAuto.setNextFocusDownId(downFromSource);
        btnGithub.setNextFocusDownId(downFromSource);
        btnProxy.setNextFocusDownId(downFromSource);
        btnProxyFast.setNextFocusRightId(btnProxyOrg.getId());
        btnProxyOrg.setNextFocusLeftId(btnProxyFast.getId());
        btnProxyOrg.setNextFocusRightId(btnProxyOrg.getId());
        btnProxyFast.setNextFocusDownId(changelogScroll.getId());
        btnProxyOrg.setNextFocusDownId(changelogScroll.getId());

        changelogScroll.setNextFocusUpId(proxyVisible ? btnProxyFast.getId() : btnAuto.getId());
        changelogScroll.setNextFocusDownId(btnUpdateNow.getId());

        btnUpdateNow.setNextFocusUpId(changelogScroll.getId());
        btnUpdateNow.setNextFocusLeftId(btnLater.getId());
        btnUpdateNow.setNextFocusRightId(btnUpdateNow.getId());
        btnUpdateNow.setNextFocusDownId(btnUpdateNow.getId());
        btnLater.setNextFocusUpId(changelogScroll.getId());
        btnLater.setNextFocusLeftId(btnLater.getId());
        btnLater.setNextFocusRightId(btnUpdateNow.getId());
        btnLater.setNextFocusDownId(btnLater.getId());
    }

    private void wireFailedFocus() {
        btnFailedClose.setNextFocusRightId(btnFailedReleases.getId());
        btnFailedReleases.setNextFocusLeftId(btnFailedClose.getId());
        btnFailedReleases.setNextFocusRightId(btnFailedRetry.getId());
        btnFailedRetry.setNextFocusLeftId(btnFailedReleases.getId());
        btnFailedRetry.setNextFocusRightId(btnFailedRetry.getId());
    }

    private void setPanelWidth(boolean compact) {
        ViewGroup.LayoutParams lp = panel.getLayoutParams();
        int target = dp(compact ? 460 : 625);
        if (lp.width != target) {
            lp.width = target;
            panel.setLayoutParams(lp);
        }
    }

    private void showState(int st) {
        state = st;
        stateAvailable.setVisibility(st == STATE_AVAILABLE ? View.VISIBLE : View.GONE);
        stateDownloading.setVisibility(st == STATE_DOWNLOADING ? View.VISIBLE : View.GONE);
        stateVerifying.setVisibility(st == STATE_VERIFYING ? View.VISIBLE : View.GONE);
        stateFailed.setVisibility(st == STATE_FAILED ? View.VISIBLE : View.GONE);
        setPanelWidth(st == STATE_VERIFYING || st == STATE_FAILED);
        Window w = dialog.getWindow();
        if (w != null) {
            final View focusTarget;
            if (st == STATE_AVAILABLE) {
                focusTarget = btnUpdateNow;
            } else if (st == STATE_DOWNLOADING) {
                focusTarget = btnCancel;
            } else if (st == STATE_FAILED) {
                focusTarget = btnFailedRetry;
            } else {
                focusTarget = null;
            }
            if (focusTarget != null) {
                w.getDecorView().post(new Runnable() {
                    @Override
                    public void run() {
                        if (!closed) {
                            focusTarget.requestFocus();
                        }
                    }
                });
            }
        }
    }

    private void startDownload() {
        if (closed) {
            return;
        }
        if (task != null) {
            task.cancel();
            task = null;
        }
        installRequested = false;
        verifyingShownAt = 0;
        progressView.setMint(false);
        progressView.setFraction(0f);
        tvDownloadPercent.setText("0%");
        tvDownloadSize.setText(ctx.getString(R.string.update_size_unknown_fmt, formatSize(0)));
        tvDownloadSpeed.setText("—");
        showState(STATE_DOWNLOADING);
        wireFailedFocus();
        List<UpdateInstaller.Source> sources = buildSources();
        if (sources.isEmpty()) {
            showFailed("unknown error");
            return;
        }
        currentSource = sources.get(0);
        applySourceDisplay(currentSource);
        resetProgressForSource();
        task = UpdateInstaller.download(ctx, sources, new UpdateInstaller.DownloadListener() {
            @Override
            public void onSource(UpdateInstaller.Source source) {
                if (closed) {
                    return;
                }
                currentSource = source;
                applySourceDisplay(source);
                resetProgressForSource();
            }

            @Override
            public void onProgress(long downloaded, long total, long speedBps) {
                if (closed) {
                    return;
                }
                updateProgress(downloaded, total, speedBps);
            }

            @Override
            public void onVerifying() {
                if (closed) {
                    return;
                }
                if (state == STATE_VERIFYING) {
                    return;
                }
                showState(STATE_VERIFYING);
                verifyingShownAt = SystemClock.elapsedRealtime();
                progressView.setFraction(1f);
                tvDownloadPercent.setText("100%");
                verifyProgressView.setMint(true);
                verifyProgressView.setFraction(1f);
            }

            @Override
            public void onDone(File file, String error) {
                if (closed) {
                    return;
                }
                if (error != null) {
                    showFailed(error);
                    return;
                }
                if (state != STATE_VERIFYING) {
                    showState(STATE_VERIFYING);
                    verifyingShownAt = SystemClock.elapsedRealtime();
                }
                long elapsed = SystemClock.elapsedRealtime() - verifyingShownAt;
                long delay = Math.max(0L, 520L - elapsed);
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        launchInstaller();
                    }
                }, delay);
            }

            @Override
            public void onCancelled() {
                if (closed) {
                    return;
                }
                dismissQuietly();
            }
        });
    }

    private List<UpdateInstaller.Source> buildSources() {
        String base = info.apkUrl;
        List<UpdateInstaller.Source> list = new ArrayList<>();
        UpdateInstaller.Source github = new UpdateInstaller.Source(
                UpdateInstaller.SOURCE_GITHUB, "GitHub", base);
        UpdateInstaller.Source fast = new UpdateInstaller.Source(
                UpdateInstaller.SOURCE_PROXY, UpdateInstaller.PROXY_FAST_HOST,
                UpdateInstaller.PROXY_FAST_BASE + base);
        UpdateInstaller.Source org = new UpdateInstaller.Source(
                UpdateInstaller.SOURCE_PROXY, UpdateInstaller.PROXY_ORG_HOST,
                UpdateInstaller.PROXY_ORG_BASE + base);
        if (sourceMode == MODE_GITHUB) {
            list.add(github);
        } else if (sourceMode == MODE_PROXY) {
            if (proxyChoice == PROXY_ORG) {
                list.add(org);
                list.add(fast);
            } else {
                list.add(fast);
                list.add(org);
            }
        } else {
            list.add(github);
            list.add(fast);
            list.add(org);
        }
        return list;
    }

    private void applySourceDisplay(UpdateInstaller.Source source) {
        if (source.kind == UpdateInstaller.SOURCE_GITHUB) {
            tvDownloadStatus.setText(R.string.update_downloading_status_github);
            tvSourcePill.setText(R.string.update_pill_github);
            tvSourcePill.setBackgroundResource(R.drawable.bg_update_pill_gray);
            tvSourcePill.setTextColor(0xffb8c0cc);
            tvSourceNote.setText(R.string.update_downloading_github_note);
        } else {
            String other = UpdateInstaller.PROXY_FAST_HOST.equals(source.label)
                    ? UpdateInstaller.PROXY_ORG_HOST : UpdateInstaller.PROXY_FAST_HOST;
            tvDownloadStatus.setText(ctx.getString(R.string.update_downloading_status_proxy_fmt, source.label));
            tvSourcePill.setText(R.string.update_pill_proxy);
            tvSourcePill.setBackgroundResource(R.drawable.bg_update_pill);
            tvSourcePill.setTextColor(0xff63e0b3);
            tvSourceNote.setText(ctx.getString(R.string.update_downloading_proxy_note_fmt, source.label, other));
        }
    }

    private void resetProgressForSource() {
        progressView.setFraction(0f);
        tvDownloadPercent.setText("0%");
        tvDownloadSize.setText(ctx.getString(R.string.update_size_unknown_fmt, formatSize(0)));
        tvDownloadSpeed.setText("—");
    }

    private void updateProgress(long downloaded, long total, long speedBps) {
        if (state != STATE_DOWNLOADING) {
            return;
        }
        int pct = 0;
        if (total > 0) {
            pct = (int) Math.min(100L, downloaded * 100L / total);
            progressView.setFraction(Math.min(1f, (float) downloaded / (float) total));
            tvDownloadSize.setText(ctx.getString(R.string.update_size_fmt,
                    formatSize(downloaded), formatSize(total)));
        } else {
            tvDownloadSize.setText(ctx.getString(R.string.update_size_unknown_fmt, formatSize(downloaded)));
        }
        tvDownloadPercent.setText(pct + "%");
        if (speedBps > 0) {
            String speed = formatSize(speedBps);
            if (total > 0 && downloaded < total) {
                long remain = Math.max(1L, (total - downloaded) / Math.max(1L, speedBps));
                String remainText;
                if (remain < 60) {
                    remainText = ctx.getString(R.string.update_remaining_sec_fmt, remain);
                } else {
                    remainText = ctx.getString(R.string.update_remaining_min_fmt, remain / 60, remain % 60);
                }
                tvDownloadSpeed.setText(ctx.getString(R.string.update_speed_remain_fmt, speed, remainText));
            } else {
                tvDownloadSpeed.setText(ctx.getString(R.string.update_speed_only_fmt, speed));
            }
        } else {
            tvDownloadSpeed.setText("—");
        }
    }

    private void showFailed(String detail) {
        if (closed) {
            return;
        }
        cancelTask();
        String msg = ctx.getString(R.string.update_failed_reason_sub);
        if (detail != null && !detail.trim().isEmpty()) {
            msg = msg + "\n" + detail.trim();
        }
        tvFailedDetail.setText(msg);
        wireFailedFocus();
        showState(STATE_FAILED);
    }

    private void launchInstaller() {
        if (closed || installRequested) {
            return;
        }
        installRequested = true;
        dismissQuietly();
        host.onInstallRequested();
    }

    private void cancelTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void cancelAndDismiss() {
        if (state == STATE_VERIFYING) {
            return;
        }
        cancelTask();
        dismissQuietly();
    }

    private void handleBack() {
        if (state == STATE_VERIFYING) {
            return;
        }
        if (state == STATE_DOWNLOADING) {
            cancelAndDismiss();
        } else {
            dismissQuietly();
        }
    }

    private void dismissQuietly() {
        try {
            if (dialog.isShowing()) {
                dialog.dismiss();
            } else {
                closed = true;
                cancelTask();
                handler.removeCallbacksAndMessages(null);
                if (!dismissNotified) {
                    dismissNotified = true;
                    host.onDismissed();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private String formatSize(long bytes) {
        if (bytes <= 0) {
            return "0 B";
        }
        return Formatter.formatShortFileSize(ctx, bytes);
    }

    private int dp(float v) {
        return Math.round(android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    private CharSequence formatChangelog(String log) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        String[] lines = log.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        boolean firstLine = true;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) {
                if (!firstLine && out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                    out.append("\n");
                }
                continue;
            }
            boolean heading = line.startsWith("#");
            if (heading) {
                while (line.startsWith("#")) {
                    line = line.substring(1).trim();
                }
            }
            boolean bullet = line.startsWith("- ") || line.startsWith("* ") || line.startsWith("· ");
            if (bullet) {
                line = line.substring(2).trim();
            }
            line = line.replace("**", "").replace("__", "").replace("`", "");
            if (!firstLine) {
                if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                    out.append("\n");
                }
            }
            firstLine = false;
            int start = out.length();
            if (heading) {
                out.append(line);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(0xffffb38c), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new RelativeSizeSpan(1.04f), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (bullet) {
                out.append("• ").append(line);
                int colon = line.indexOf('：');
                int ascii = line.indexOf(':');
                if (colon < 0 || (ascii >= 0 && ascii < colon)) {
                    colon = ascii;
                }
                if (colon > 0 && colon <= 34) {
                    int leadEnd = start + 2 + colon + 1;
                    if (leadEnd <= out.length()) {
                        out.setSpan(new StyleSpan(Typeface.BOLD), start + 2, leadEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }
            } else {
                out.append(line);
            }
        }
        return out;
    }
}