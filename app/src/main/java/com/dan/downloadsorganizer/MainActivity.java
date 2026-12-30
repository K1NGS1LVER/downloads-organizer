package com.dan.downloadsorganizer;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;
import java.util.Map;

/** Dashboard for organizing, preview, undo, watcher, sync, review, and trash. */
public class MainActivity extends Activity {

    static final String PREFS = OrganizerPrefs.PREFS;
    static final String KEY_LAST_MOVES = OrganizerPrefs.KEY_LAST_MOVES;
    private static final int REQ_LEGACY_STORAGE = 41;
    private static final int REQ_NOTIFICATIONS = 42;

    private TextView tvStatusTitle;
    private TextView tvStatusDetail;
    private TextView tvCategorySummary;
    private TextView tvDetails;
    private Button btnOrganize;
    private Button btnPreview;
    private Button btnUndo;
    private View rowReview;
    private TextView tvReviewCount;
    private Switch switchWatcher;
    private TextView tvWatcherSubtitle;
    private View rowSync;
    private View rowTrash;
    private TextView tvTrashCount;

    private boolean busy = false;
    private boolean updatingWatcher = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        ScrollView root = findViewById(R.id.root);
        tvStatusTitle = findViewById(R.id.tvStatusTitle);
        tvStatusDetail = findViewById(R.id.tvStatusDetail);
        tvCategorySummary = findViewById(R.id.tvCategorySummary);
        tvDetails = findViewById(R.id.tvDetails);
        btnOrganize = findViewById(R.id.btnOrganize);
        btnPreview = findViewById(R.id.btnPreview);
        btnUndo = findViewById(R.id.btnUndo);
        rowReview = findViewById(R.id.rowReview);
        tvReviewCount = findViewById(R.id.tvReviewCount);
        switchWatcher = findViewById(R.id.switchWatcher);
        tvWatcherSubtitle = findViewById(R.id.tvWatcherSubtitle);
        rowSync = findViewById(R.id.rowSync);
        rowTrash = findViewById(R.id.rowTrash);
        tvTrashCount = findViewById(R.id.tvTrashCount);

        Ui.applyInsets(root);

        btnOrganize.setOnClickListener(v -> onPrimaryClick());
        btnPreview.setOnClickListener(v -> {
            if (!busy && hasStorageAccess()) {
                startRun(true);
            }
        });
        btnUndo.setOnClickListener(v -> {
            if (!busy && hasStorageAccess()) {
                startUndo();
            }
        });
        rowReview.setOnClickListener(v -> {
            if (requireStorageAccess()) {
                startActivity(new Intent(this, ReviewActivity.class));
            }
        });
        rowTrash.setOnClickListener(v -> {
            if (requireStorageAccess()) {
                startActivity(new Intent(this, TrashActivity.class));
            }
        });
        rowSync.setOnClickListener(v -> {
            if (!SyncLauncher.open(this)) {
                Toast.makeText(this, R.string.sync_missing, Toast.LENGTH_SHORT).show();
            }
        });
        switchWatcher.setOnCheckedChangeListener((button, checked) -> {
            if (updatingWatcher) {
                return;
            }
            if (checked) {
                if (!OrganizerRuntime.hasStorageAccess(this)) {
                    syncWatcherUi();
                    requestStorageAccess();
                    return;
                }
                DownloadWatcherService.start(this);
                requestNotificationPermissionIfNeeded();
            } else {
                DownloadWatcherService.stop(this);
            }
            updateWatcherSubtitle();
            OrganizerWidgetProvider.updateAll(this);
        });

        loadSavedStatus();
        refreshAccessState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAccessState();
        syncWatcherUi();
        refreshCounts();
    }

    private boolean hasStorageAccess() {
        return OrganizerRuntime.hasStorageAccess(this);
    }

    private boolean requireStorageAccess() {
        if (hasStorageAccess()) {
            return true;
        }
        requestStorageAccess();
        return false;
    }

    private void requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            Intent intent = new Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            try {
                startActivity(intent);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else {
            requestPermissions(
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQ_LEGACY_STORAGE);
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LEGACY_STORAGE) {
            refreshAccessState();
        } else if (requestCode == REQ_NOTIFICATIONS) {
            updateWatcherSubtitle();
        }
    }

    private void refreshAccessState() {
        if (busy) {
            return;
        }
        if (!hasStorageAccess()) {
            showPermissionGate();
        }
        applyControls();
        OrganizerWidgetProvider.updateAll(this);
    }

    private void applyControls() {
        boolean access = hasStorageAccess();
        if (busy) {
            Ui.setEnabledAlpha(btnOrganize, false);
            Ui.setEnabledAlpha(btnPreview, false);
            Ui.setEnabledAlpha(btnUndo, false);
        } else if (!access) {
            btnOrganize.setText(R.string.grant_button);
            Ui.setEnabledAlpha(btnOrganize, true);
            Ui.setEnabledAlpha(btnPreview, false);
            Ui.setEnabledAlpha(btnUndo, false);
        } else {
            btnOrganize.setText(R.string.organize_button);
            Ui.setEnabledAlpha(btnOrganize, true);
            Ui.setEnabledAlpha(btnPreview, true);
            Ui.setEnabledAlpha(btnUndo, !OrganizerPrefs.getLastMoves(this).isEmpty());
        }
        rowReview.setAlpha(access ? 1f : 0.55f);
        rowTrash.setAlpha(access ? 1f : 0.55f);
    }

    private void onPrimaryClick() {
        if (busy) {
            return;
        }
        if (!hasStorageAccess()) {
            requestStorageAccess();
            return;
        }
        startRun(false);
    }

    private void loadSavedStatus() {
        String title = OrganizerPrefs.getStatusTitle(this);
        String detail = OrganizerPrefs.getStatusDetail(this);
        if (title != null && !title.isEmpty()) {
            tvStatusTitle.setText(title);
            tvStatusDetail.setText(detail == null ? "" : detail);
        } else {
            tvStatusTitle.setText(R.string.status_ready_title);
            tvStatusDetail.setText(R.string.status_ready_detail);
        }
    }

    private void showPermissionGate() {
        tvStatusTitle.setText(R.string.status_permission_title);
        tvStatusDetail.setText(R.string.status_permission_detail);
        hideResultsViews();
    }

    private void hideResultsViews() {
        tvCategorySummary.setVisibility(View.GONE);
        tvDetails.setVisibility(View.GONE);
        tvCategorySummary.setText("");
        tvDetails.setText("");
    }

    private void startRun(boolean dryRun) {
        busy = true;
        tvStatusTitle.setText(dryRun ? R.string.status_previewing_title
                : R.string.status_working_title);
        tvStatusDetail.setText(dryRun ? R.string.status_previewing_detail
                : R.string.status_working_detail);
        hideResultsViews();
        applyControls();

        OrganizerRuntime.organize(this, dryRun, result -> {
            busy = false;
            showRunResult(result);
            applyControls();
            refreshCounts();
        });
    }

    private void showRunResult(OrganizerEngine.Result result) {
        String title = OrganizerPrefs.getStatusTitle(this);
        String detail = OrganizerPrefs.getStatusDetail(this);
        if (title != null && !title.isEmpty()) {
            tvStatusTitle.setText(title);
            tvStatusDetail.setText(detail == null ? "" : detail);
        }

        if (result.moved == 0) {
            hideResultsViews();
            if (!result.errors.isEmpty()) {
                tvDetails.setText(android.text.TextUtils.join("\n", result.errors));
                tvDetails.setVisibility(View.VISIBLE);
            }
            return;
        }

        StringBuilder categories = new StringBuilder();
        for (Map.Entry<String, Integer> entry : result.categoryCounts.entrySet()) {
            if (entry.getValue() > 0) {
                categories.append(String.format(Locale.US, "%-18s %d",
                        entry.getKey(), entry.getValue()));
                categories.append('\n');
            }
        }
        if (categories.length() > 0) {
            tvCategorySummary.setText(categories.toString().trim());
            tvCategorySummary.setVisibility(View.VISIBLE);
        } else {
            tvCategorySummary.setVisibility(View.GONE);
            tvCategorySummary.setText("");
        }

        StringBuilder details = new StringBuilder();
        String marker = result.dryRun ? "↷ " : "✓ ";
        for (OrganizerEngine.Move move : result.moves) {
            details.append(marker)
                    .append(move.filename)
                    .append("  →  ")
                    .append(move.category)
                    .append('\n');
        }
        for (String error : result.errors) {
            details.append("! ").append(error).append('\n');
        }
        if (details.length() > 0) {
            tvDetails.setText(details.toString().trim());
            tvDetails.setVisibility(View.VISIBLE);
        } else {
            tvDetails.setVisibility(View.GONE);
            tvDetails.setText("");
        }
    }

    private void startUndo() {
        if (OrganizerPrefs.getLastMoves(this).isEmpty()) {
            Toast.makeText(this, R.string.nothing_to_undo, Toast.LENGTH_SHORT).show();
            return;
        }
        busy = true;
        tvStatusTitle.setText(R.string.status_restoring_title);
        tvStatusDetail.setText(R.string.status_restoring_detail);
        hideResultsViews();
        applyControls();

        OrganizerRuntime.undo(this, undo -> {
            busy = false;
            if (undo == null) {
                Toast.makeText(this, R.string.nothing_to_undo, Toast.LENGTH_SHORT).show();
                loadSavedStatus();
            } else {
                showUndoResult(undo);
            }
            applyControls();
            refreshCounts();
        });
    }

    private void showUndoResult(OrganizerEngine.UndoResult undo) {
        String title = OrganizerPrefs.getStatusTitle(this);
        String detail = OrganizerPrefs.getStatusDetail(this);
        if (title != null && !title.isEmpty()) {
            tvStatusTitle.setText(title);
            tvStatusDetail.setText(detail == null ? "" : detail);
        }
        tvCategorySummary.setVisibility(View.GONE);
        tvCategorySummary.setText("");
        if (!undo.errors.isEmpty()) {
            tvDetails.setText(android.text.TextUtils.join("\n", undo.errors));
            tvDetails.setVisibility(View.VISIBLE);
        } else {
            tvDetails.setVisibility(View.GONE);
            tvDetails.setText("");
        }
    }

    private void refreshCounts() {
        if (!hasStorageAccess()) {
            tvReviewCount.setText("0");
            tvTrashCount.setText("0");
            return;
        }
        OrganizerRuntime.refreshCounts(this, counts -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            tvReviewCount.setText(String.valueOf(counts.reviewCount));
            tvTrashCount.setText(String.valueOf(counts.trashCount));
        });
    }

    private void syncWatcherUi() {
        updatingWatcher = true;
        switchWatcher.setChecked(OrganizerPrefs.isWatcherEnabled(this));
        updatingWatcher = false;
        updateWatcherSubtitle();
    }

    private void updateWatcherSubtitle() {
        boolean enabled = OrganizerPrefs.isWatcherEnabled(this);
        if (!enabled) {
            tvWatcherSubtitle.setText(R.string.watcher_subtitle_off);
        } else if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            tvWatcherSubtitle.setText(R.string.watcher_subtitle_no_notifications);
        } else {
            tvWatcherSubtitle.setText(R.string.watcher_subtitle_on);
        }
    }
}
