package com.dan.downloadsorganizer;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Single shared background runtime for app, widget, and watcher actions. */
public final class OrganizerRuntime {

    public interface Callback<T> {
        void onResult(T value);
    }

    public static final class Counts {
        public final int reviewCount;
        public final int trashCount;

        Counts(int reviewCount, int trashCount) {
            this.reviewCount = reviewCount;
            this.trashCount = trashCount;
        }
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile UsefulClassifier cachedClassifier;

    private OrganizerRuntime() {
    }

    public static boolean hasStorageAccess(Context context) {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        return context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static UsefulClassifier classifier(Context context) {
        UsefulClassifier local = cachedClassifier;
        if (local != null) {
            return local;
        }
        synchronized (OrganizerRuntime.class) {
            local = cachedClassifier;
            if (local == null) {
                try (InputStream in = context.getApplicationContext().getAssets()
                        .open("useful_classifier.tsv")) {
                    local = UsefulClassifier.load(in);
                } catch (Exception e) {
                    local = UsefulClassifier.disabled();
                }
                cachedClassifier = local;
            }
            return local;
        }
    }

    public static void organize(Context context, boolean dryRun,
                                Callback<OrganizerEngine.Result> callback) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            if (!dryRun) {
                purgeTrashInternal(app);
            }
            OrganizerEngine.Result result = OrganizerEngine.organize(
                    OrganizerPaths.downloadsDir(app), dryRun, classifier(app));
            if (!dryRun && result.moved > 0) {
                OrganizerPrefs.setLastMoves(app, result.moves);
            }
            persistResultStatus(app, result);
            postMain(callback, result);
        });
    }

    public static void undo(Context context, Callback<OrganizerEngine.UndoResult> callback) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            purgeTrashInternal(app);
            List<OrganizerEngine.Move> stored = OrganizerPrefs.getLastMoves(app);
            if (stored.isEmpty()) {
                postMain(callback, null);
                return;
            }
            OrganizerEngine.UndoResult undo = OrganizerEngine.undo(stored);
            OrganizerPrefs.setRemainingUndo(app, undo.remaining);
            persistUndoStatus(app, undo);
            postMain(callback, undo);
        });
    }

    public static void refreshCounts(Context context, Callback<Counts> callback) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            purgeTrashInternal(app);
            List<ReviewEngine.ReviewItem> items = ReviewEngine.scanUseful(
                    OrganizerPaths.usefulDir(app),
                    OrganizerPrefs.getKeptPaths(app),
                    OrganizerPrefs.getProtectedPaths(app));
            int trashCount = OrganizerPrefs.getTrashEntries(app).size();
            postMain(callback, new Counts(items.size(), trashCount));
        });
    }

    public static void scanUseful(Context context,
                                  Callback<List<ReviewEngine.ReviewItem>> callback) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            purgeTrashInternal(app);
            List<ReviewEngine.ReviewItem> items = ReviewEngine.scanUseful(
                    OrganizerPaths.usefulDir(app),
                    OrganizerPrefs.getKeptPaths(app),
                    OrganizerPrefs.getProtectedPaths(app));
            postMain(callback, items);
        });
    }

    public static void loadTrash(Context context, Callback<List<TrashEntry>> callback) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            purgeTrashInternal(app);
            postMain(callback, OrganizerPrefs.getTrashEntries(app));
        });
    }

    public static void moveToTrash(Context context, File file, Callback<TrashEntry> callback) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            List<TrashEntry> entries = OrganizerPrefs.getTrashEntries(app);
            TrashEntry entry = ReviewEngine.moveToTrash(
                    file, OrganizerPaths.trashDir(app), System.currentTimeMillis());
            if (entry != null) {
                entries.add(entry);
                OrganizerPrefs.setTrashEntries(app, entries);
            }
            postMain(callback, entry);
        });
    }

    public static void restoreTrash(Context context, TrashEntry entry,
                                    Callback<ReviewEngine.RestoreResult> callback) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            ReviewEngine.RestoreResult result = ReviewEngine.restore(entry);
            if (result.success()) {
                List<TrashEntry> entries = OrganizerPrefs.getTrashEntries(app);
                Iterator<TrashEntry> it = entries.iterator();
                while (it.hasNext()) {
                    TrashEntry candidate = it.next();
                    if (candidate.trashPath.equals(entry.trashPath)) {
                        it.remove();
                    }
                }
                OrganizerPrefs.setTrashEntries(app, entries);
            }
            postMain(callback, result);
        });
    }

    public static void purgeTrash(Context context) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> purgeTrashInternal(app));
    }

    static void markKept(Context context, String path) {
        OrganizerPrefs.markKept(context.getApplicationContext(), path);
    }

    static void markProtected(Context context, String path) {
        OrganizerPrefs.markProtected(context.getApplicationContext(), path);
    }

    public static UsefulClassifier.Prediction classifyFile(Context context, String filename,
                                                           long size) {
        return classifier(context).classify(filename, size);
    }

    public static String defaultWidgetTitle(Context context) {
        String saved = OrganizerPrefs.getStatusTitle(context);
        if (saved != null && !saved.isEmpty()) {
            return saved;
        }
        return context.getString(R.string.status_ready_title);
    }

    public static String defaultWidgetDetail(Context context) {
        String saved = OrganizerPrefs.getStatusDetail(context);
        if (saved != null && !saved.isEmpty()) {
            return saved;
        }
        return context.getString(R.string.widget_status_default_detail);
    }

    private static void purgeTrashInternal(Context app) {
        List<TrashEntry> before = OrganizerPrefs.getTrashEntries(app);
        ReviewEngine.PurgeResult purged = ReviewEngine.purgeExpired(
                before, OrganizerPaths.trashDir(app), System.currentTimeMillis());
        String oldSerialized = TrashStore.serialize(before);
        String newSerialized = TrashStore.serialize(purged.remaining);
        if (!oldSerialized.equals(newSerialized)) {
            OrganizerPrefs.setTrashEntries(app, purged.remaining);
        }
    }

    private static void persistResultStatus(Context app, OrganizerEngine.Result result) {
        Resources res = app.getResources();
        String title;
        String detail;
        if (result.moved == 0 && result.errors.isEmpty()) {
            title = res.getString(R.string.status_nothing_title);
            detail = res.getString(R.string.status_nothing_detail);
        } else if (result.moved == 0) {
            title = res.getString(R.string.status_error_organize);
            detail = result.errors.isEmpty()
                    ? res.getString(R.string.status_error_generic) : result.errors.get(0);
        } else {
            title = res.getQuantityString(
                    result.dryRun ? R.plurals.status_preview_title : R.plurals.status_organized_title,
                    result.moved, result.moved);
            detail = res.getString(R.string.status_detail_counts,
                    result.processed, result.moved, result.skipped);
        }
        persistStatus(app, title, detail);
    }

    private static void persistUndoStatus(Context app, OrganizerEngine.UndoResult undo) {
        Resources res = app.getResources();
        String title;
        String detail;
        if (undo.restored == 0) {
            title = res.getString(R.string.status_error_restore);
            detail = undo.errors.isEmpty()
                    ? res.getString(R.string.status_error_generic) : undo.errors.get(0);
        } else {
            title = res.getQuantityString(
                    R.plurals.status_restored_title, undo.restored, undo.restored);
            detail = res.getString(R.string.status_detail_restore, undo.restored, undo.failed);
        }
        persistStatus(app, title, detail);
    }

    private static void persistStatus(Context app, String title, String detail) {
        OrganizerPrefs.setStatus(app, title, detail);
        OrganizerWidgetProvider.updateAll(app);
    }

    private static <T> void postMain(Callback<T> callback, T value) {
        if (callback == null) {
            return;
        }
        MAIN.post(() -> callback.onResult(value));
    }
}
