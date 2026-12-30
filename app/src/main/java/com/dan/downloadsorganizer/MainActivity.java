package com.dan.downloadsorganizer;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    static final String PREFS = "organizer_prefs";
    static final String KEY_LAST_MOVES = "last_moves";
    private static final int REQ_LEGACY_STORAGE = 41;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private SharedPreferences prefs;
    private File downloadsDir;

    private TextView tvStatusTitle;
    private TextView tvStatusDetail;
    private TextView tvCategorySummary;
    private TextView tvDetails;
    private Button btnOrganize;
    private Button btnPreview;
    private Button btnUndo;

    private boolean busy = false;
    private boolean resultVisible = false;
    private boolean showingPermissionGate = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        downloadsDir = new File(Environment.getExternalStorageDirectory(), "Download");

        ScrollView root = findViewById(R.id.root);
        tvStatusTitle = findViewById(R.id.tvStatusTitle);
        tvStatusDetail = findViewById(R.id.tvStatusDetail);
        tvCategorySummary = findViewById(R.id.tvCategorySummary);
        tvDetails = findViewById(R.id.tvDetails);
        btnOrganize = findViewById(R.id.btnOrganize);
        btnPreview = findViewById(R.id.btnPreview);
        btnUndo = findViewById(R.id.btnUndo);

        applyWindowInsets(root);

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

        refreshAccessState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAccessState();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void applyWindowInsets(ScrollView root) {
        final int baseLeft = root.getPaddingLeft();
        final int baseTop = root.getPaddingTop();
        final int baseRight = root.getPaddingRight();
        final int baseBottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int left;
            int top;
            int right;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                left = bars.left;
                top = bars.top;
                right = bars.right;
                bottom = bars.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(baseLeft + left, baseTop + top, baseRight + right, baseBottom + bottom);
            return insets;
        });
        root.requestApplyInsets();
    }

    private boolean hasStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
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

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshAccessState();
    }

    private void refreshAccessState() {
        if (busy) {
            return;
        }
        if (!hasStorageAccess()) {
            if (!showingPermissionGate) {
                showingPermissionGate = true;
                showPermissionGate();
            }
        } else if (showingPermissionGate) {
            showingPermissionGate = false;
            showIdle();
        }
        applyControls();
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

    private void applyControls() {
        boolean access = hasStorageAccess();
        if (busy) {
            btnOrganize.setEnabled(false);
            btnPreview.setEnabled(false);
            btnUndo.setEnabled(false);
        } else if (!access) {
            btnOrganize.setText(R.string.grant_button);
            btnOrganize.setEnabled(true);
            btnPreview.setEnabled(false);
            btnUndo.setEnabled(false);
        } else {
            btnOrganize.setText(R.string.organize_button);
            btnOrganize.setEnabled(true);
            btnPreview.setEnabled(true);
            btnUndo.setEnabled(!loadLastMoves().isEmpty());
        }
        setEnabledAlpha(btnOrganize);
        setEnabledAlpha(btnPreview);
        setEnabledAlpha(btnUndo);
    }

    private void setEnabledAlpha(Button button) {
        button.setAlpha(button.isEnabled() ? 1f : 0.38f);
    }

    private List<OrganizerEngine.Move> loadLastMoves() {
        return RunStore.parse(prefs.getString(KEY_LAST_MOVES, ""));
    }

    private void showIdle() {
        resultVisible = false;
        tvStatusTitle.setText(R.string.status_ready_title);
        tvStatusDetail.setText(R.string.status_ready_detail);
        hideResultsViews();
    }

    private void showPermissionGate() {
        resultVisible = false;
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
        resultVisible = false;
        tvStatusTitle.setText(dryRun ? R.string.status_previewing_title : R.string.status_working_title);
        tvStatusDetail.setText(dryRun ? R.string.status_previewing_detail : R.string.status_working_detail);
        hideResultsViews();
        applyControls();

        final File target = downloadsDir;
        executor.execute(() -> {
            OrganizerEngine.Result result = OrganizerEngine.organize(target, dryRun);
            if (!dryRun && result.moved > 0) {
                prefs.edit().putString(KEY_LAST_MOVES, RunStore.serialize(result.moves)).apply();
            }
            runOnUiThread(() -> {
                busy = false;
                showRunResult(result);
                applyControls();
            });
        });
    }

    private void showRunResult(OrganizerEngine.Result result) {
        resultVisible = true;

        if (result.moved == 0 && result.errors.isEmpty()) {
            tvStatusTitle.setText(R.string.status_nothing_title);
            tvStatusDetail.setText(R.string.status_nothing_detail);
            hideResultsViews();
            return;
        }

        if (result.moved == 0) {
            tvStatusTitle.setText(R.string.status_error_organize);
        } else if (result.dryRun) {
            tvStatusTitle.setText(getResources().getQuantityString(
                    R.plurals.status_preview_title, result.moved, result.moved));
        } else {
            tvStatusTitle.setText(getResources().getQuantityString(
                    R.plurals.status_organized_title, result.moved, result.moved));
        }

        tvStatusDetail.setText(String.format(
                Locale.US, "Processed %d  •  Moved %d  •  Skipped %d",
                result.processed, result.moved, result.skipped));

        StringBuilder categories = new StringBuilder();
        for (Map.Entry<String, Integer> entry : result.categoryCounts.entrySet()) {
            if (entry.getValue() > 0) {
                categories.append(String.format(Locale.US, "%-18s %d", entry.getKey(), entry.getValue()));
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
        final List<OrganizerEngine.Move> stored = loadLastMoves();
        if (stored.isEmpty()) {
            return;
        }
        busy = true;
        resultVisible = false;
        tvStatusTitle.setText(R.string.status_restoring_title);
        tvStatusDetail.setText(R.string.status_restoring_detail);
        hideResultsViews();
        applyControls();

        executor.execute(() -> {
            OrganizerEngine.UndoResult undo = OrganizerEngine.undo(stored);
            if (undo.remaining.isEmpty()) {
                prefs.edit().remove(KEY_LAST_MOVES).apply();
            } else {
                prefs.edit().putString(KEY_LAST_MOVES, RunStore.serialize(undo.remaining)).apply();
            }
            runOnUiThread(() -> {
                busy = false;
                showUndoResult(undo);
                applyControls();
            });
        });
    }

    private void showUndoResult(OrganizerEngine.UndoResult undo) {
        resultVisible = true;
        if (undo.restored > 0) {
            tvStatusTitle.setText(getResources().getQuantityString(
                    R.plurals.status_restored_title, undo.restored, undo.restored));
        } else {
            tvStatusTitle.setText(R.string.status_error_restore);
        }
        if (undo.failed > 0) {
            tvStatusDetail.setText(String.format(
                    Locale.US, "Restored %d  •  Failed %d", undo.restored, undo.failed));
        } else {
            tvStatusDetail.setText(String.format(
                    Locale.US, "Processed %d  •  Moved %d  •  Skipped %d",
                    undo.restored, undo.restored, 0));
        }
        tvCategorySummary.setVisibility(View.GONE);
        tvCategorySummary.setText("");

        if (!undo.errors.isEmpty()) {
            StringBuilder details = new StringBuilder();
            for (String error : undo.errors) {
                details.append("! ").append(error).append('\n');
            }
            tvDetails.setText(details.toString().trim());
            tvDetails.setVisibility(View.VISIBLE);
        } else {
            tvDetails.setVisibility(View.GONE);
            tvDetails.setText("");
        }
    }
}
