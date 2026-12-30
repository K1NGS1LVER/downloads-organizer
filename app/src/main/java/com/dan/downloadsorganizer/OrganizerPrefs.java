package com.dan.downloadsorganizer;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Typed access to the app's single SharedPreferences file. */
public final class OrganizerPrefs {

    public static final String PREFS = "organizer_prefs";
    static final String KEY_LAST_MOVES = "last_moves";
    static final String KEY_WATCHER_ENABLED = "watcher_enabled";
    static final String KEY_KEPT_PATHS = "kept_paths";
    static final String KEY_PROTECTED_PATHS = "protected_paths";
    static final String KEY_TRASH_RECORDS = "trash_records";
    static final String KEY_STATUS_TITLE = "status_title";
    static final String KEY_STATUS_DETAIL = "status_detail";

    private OrganizerPrefs() {
    }

    static SharedPreferences get(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static List<OrganizerEngine.Move> getLastMoves(Context context) {
        return RunStore.parse(get(context).getString(KEY_LAST_MOVES, ""));
    }

    static void setLastMoves(Context context, List<OrganizerEngine.Move> moves) {
        if (moves == null || moves.isEmpty()) {
            return;
        }
        get(context).edit().putString(KEY_LAST_MOVES, RunStore.serialize(moves)).apply();
    }

    static void setRemainingUndo(Context context, List<OrganizerEngine.Move> remaining) {
        if (remaining == null || remaining.isEmpty()) {
            get(context).edit().remove(KEY_LAST_MOVES).apply();
        } else {
            get(context).edit().putString(KEY_LAST_MOVES, RunStore.serialize(remaining)).apply();
        }
    }

    public static Set<String> getKeptPaths(Context context) {
        return new HashSet<>(get(context).getStringSet(KEY_KEPT_PATHS, Collections.emptySet()));
    }

    public static Set<String> getProtectedPaths(Context context) {
        return new HashSet<>(get(context).getStringSet(KEY_PROTECTED_PATHS, Collections.emptySet()));
    }

    static void markKept(Context context, String path) {
        if (path == null) {
            return;
        }
        Set<String> paths = getKeptPaths(context);
        if (paths.add(path)) {
            get(context).edit().putStringSet(KEY_KEPT_PATHS, paths).apply();
        }
    }

    static void markProtected(Context context, String path) {
        if (path == null) {
            return;
        }
        Set<String> paths = getProtectedPaths(context);
        if (paths.add(path)) {
            get(context).edit().putStringSet(KEY_PROTECTED_PATHS, paths).apply();
        }
    }

    public static List<TrashEntry> getTrashEntries(Context context) {
        return TrashStore.parse(get(context).getString(KEY_TRASH_RECORDS, ""));
    }

    static void setTrashEntries(Context context, List<TrashEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            get(context).edit().remove(KEY_TRASH_RECORDS).apply();
        } else {
            get(context).edit().putString(KEY_TRASH_RECORDS, TrashStore.serialize(entries)).apply();
        }
    }

    public static boolean isWatcherEnabled(Context context) {
        return get(context).getBoolean(KEY_WATCHER_ENABLED, false);
    }

    static void setWatcherEnabled(Context context, boolean enabled) {
        get(context).edit().putBoolean(KEY_WATCHER_ENABLED, enabled).apply();
    }

    public static String getStatusTitle(Context context) {
        return get(context).getString(KEY_STATUS_TITLE, null);
    }

    public static String getStatusDetail(Context context) {
        return get(context).getString(KEY_STATUS_DETAIL, null);
    }

    static void setStatus(Context context, String title, String detail) {
        get(context).edit()
                .putString(KEY_STATUS_TITLE, title == null ? "" : title)
                .putString(KEY_STATUS_DETAIL, detail == null ? "" : detail)
                .apply();
    }

    static List<TrashEntry> copyOf(List<TrashEntry> entries) {
        return entries == null ? new ArrayList<>() : new ArrayList<>(entries);
    }
}
