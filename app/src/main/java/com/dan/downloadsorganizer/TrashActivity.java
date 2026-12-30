package com.dan.downloadsorganizer;

import android.app.Activity;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Lists deleted files with expiry and one-tap restore. */
public class TrashActivity extends Activity {

    private LinearLayout trashContent;
    private TextView tvTrashEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trash);

        Ui.applyInsets(findViewById(R.id.root));
        ImageButton back = findViewById(R.id.btnTrashBack);
        trashContent = findViewById(R.id.trashContent);
        tvTrashEmpty = findViewById(R.id.tvTrashEmpty);
        back.setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTrash();
    }

    private void loadTrash() {
        OrganizerRuntime.loadTrash(this, entries -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            render(entries);
        });
    }

    private void render(List<TrashEntry> entries) {
        for (int i = trashContent.getChildCount() - 1; i >= 0; i--) {
            View child = trashContent.getChildAt(i);
            if (child != tvTrashEmpty) {
                trashContent.removeViewAt(i);
            }
        }
        if (entries.isEmpty()) {
            tvTrashEmpty.setVisibility(View.VISIBLE);
            return;
        }
        tvTrashEmpty.setVisibility(View.GONE);
        long now = System.currentTimeMillis();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < entries.size(); i++) {
            TrashEntry entry = entries.get(i);
            View row = inflater.inflate(R.layout.item_trash, trashContent, false);
            TextView name = row.findViewById(R.id.tvTrashName);
            TextView path = row.findViewById(R.id.tvTrashPath);
            TextView expiry = row.findViewById(R.id.tvTrashExpiry);
            Button restore = row.findViewById(R.id.btnRestore);

            File trashed = new File(entry.trashPath);
            String filename = trashed.getName();
            int split = filename.indexOf("__");
            name.setText(split >= 0 ? filename.substring(split + 2) : filename);
            path.setText(entry.originalPath);
            long remainingMs = entry.deletedAt + ReviewEngine.TRASH_MAX_AGE_MS - now;
            long days = Math.max(0L,
                    TimeUnit.MILLISECONDS.toDays(remainingMs + TimeUnit.DAYS.toMillis(1) - 1));
            expiry.setText(getResources().getQuantityString(
                    R.plurals.trash_days_left, (int) days, (int) days));
            restore.setOnClickListener(v -> restore(entry));
            trashContent.addView(row);
        }
    }

    private void restore(TrashEntry entry) {
        OrganizerRuntime.restoreTrash(this, entry, result -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (result.success()) {
                File restored = result.restoredFile;
                String folder = restored.getParent() == null ? "" : restored.getParent();
                Toast.makeText(this, getString(R.string.trash_restored, folder),
                        Toast.LENGTH_SHORT).show();
                loadTrash();
            } else {
                Toast.makeText(this, R.string.trash_restore_failed, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
