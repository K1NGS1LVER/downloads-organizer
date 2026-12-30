package com.dan.downloadsorganizer;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pure Java scan, trash, restore, and purge logic for Useful files. */
public final class ReviewEngine {

    public static final long TRASH_MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L;

    public static final class ReviewItem {
        public final File file;
        public final String name;
        public final String relativePath;
        public final long size;
        public final long lastModified;

        ReviewItem(File file, String relativePath) {
            this.file = file;
            this.name = file.getName();
            this.relativePath = relativePath;
            this.size = file.length();
            this.lastModified = file.lastModified();
        }
    }

    public static final class RestoreResult {
        public final File restoredFile;
        public final String error;

        RestoreResult(File restoredFile, String error) {
            this.restoredFile = restoredFile;
            this.error = error;
        }

        public boolean success() {
            return restoredFile != null;
        }
    }

    public static final class PurgeResult {
        public final List<TrashEntry> remaining;
        public final int purged;
        public final List<String> errors;

        PurgeResult(List<TrashEntry> remaining, int purged, List<String> errors) {
            this.remaining = Collections.unmodifiableList(remaining);
            this.purged = purged;
            this.errors = Collections.unmodifiableList(errors);
        }
    }

    private ReviewEngine() {
    }

    public static List<ReviewItem> scanUseful(File usefulDir, Set<String> keptPaths,
                                              Set<String> protectedPaths) {
        List<ReviewItem> items = new ArrayList<>();
        if (usefulDir == null || !usefulDir.isDirectory()) {
            return items;
        }
        Set<String> kept = keptPaths == null ? Collections.emptySet() : keptPaths;
        Set<String> protectedSet = protectedPaths == null ? Collections.emptySet() : protectedPaths;
        collect(usefulDir, usefulDir, kept, protectedSet, items);
        Collections.sort(items, (a, b) -> {
            int byTime = Long.compare(b.lastModified, a.lastModified);
            if (byTime != 0) {
                return byTime;
            }
            return a.relativePath.compareTo(b.relativePath);
        });
        return items;
    }

    private static void collect(File dir, File root, Set<String> kept,
                                Set<String> protectedPaths, List<ReviewItem> out) {
        File[] entries = dir.listFiles();
        if (entries == null) {
            return;
        }
        for (File entry : entries) {
            Path path = entry.toPath();
            if (Files.isSymbolicLink(path)) {
                continue;
            }
            if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                collect(entry, root, kept, protectedPaths, out);
                continue;
            }
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                continue;
            }
            String absolute = entry.getAbsolutePath();
            if (kept.contains(absolute) || protectedPaths.contains(absolute)) {
                continue;
            }
            out.add(new ReviewItem(entry, root.toPath().relativize(path).toString()));
        }
    }

    public static TrashEntry moveToTrash(File file, File trashDir, long now) {
        if (file == null || trashDir == null || !file.isFile()) {
            return null;
        }
        if (!trashDir.isDirectory() && !trashDir.mkdirs()) {
            return null;
        }
        File destination = uniqueTrashDestination(trashDir, now, file.getName());
        if (!file.renameTo(destination)) {
            return null;
        }
        // mtime becomes deletion time so orphaned trash still purges after 7 days.
        //noinspection ResultOfMethodCallIgnored
        destination.setLastModified(now);
        return new TrashEntry(file.getAbsolutePath(), destination.getAbsolutePath(), now);
    }

    private static File uniqueTrashDestination(File trashDir, long now, String name) {
        File dest = new File(trashDir, now + "__" + name);
        int counter = 1;
        while (dest.exists()) {
            dest = new File(trashDir, now + "_" + counter + "__" + name);
            counter++;
        }
        return dest;
    }

    public static RestoreResult restore(TrashEntry entry) {
        if (entry == null || entry.trashPath == null || entry.originalPath == null) {
            return new RestoreResult(null, "Trash record is invalid");
        }
        File trashed = new File(entry.trashPath);
        if (!trashed.isFile()) {
            return new RestoreResult(null, "Trashed file is missing");
        }
        File original = new File(entry.originalPath);
        File parent = original.getParentFile();
        if (parent == null) {
            return new RestoreResult(null, "Original folder is invalid");
        }
        if (!parent.isDirectory() && !parent.mkdirs()) {
            return new RestoreResult(null, "Could not recreate original folder");
        }
        File dest = original;
        if (dest.exists()) {
            dest = OrganizerEngine.uniqueDestination(parent, original.getName());
        }
        if (!trashed.renameTo(dest)) {
            return new RestoreResult(null, "Could not restore file");
        }
        return new RestoreResult(dest, null);
    }

    public static PurgeResult purgeExpired(List<TrashEntry> entries, File trashDir, long now) {
        List<TrashEntry> remaining = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int purged = 0;
        Set<String> recordedPaths = new HashSet<>();
        if (entries != null) {
            for (TrashEntry entry : entries) {
                if (entry == null) {
                    continue;
                }
                boolean expired = now - entry.deletedAt >= TRASH_MAX_AGE_MS;
                if (!expired) {
                    remaining.add(entry);
                    recordedPaths.add(new File(entry.trashPath).getAbsolutePath());
                    continue;
                }
                File file = new File(entry.trashPath);
                if (!file.exists() || file.delete()) {
                    purged++;
                } else {
                    errors.add("Could not purge: " + file.getName());
                    remaining.add(entry);
                    recordedPaths.add(file.getAbsolutePath());
                }
            }
        }
        if (trashDir != null && trashDir.isDirectory()) {
            File[] files = trashDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (!file.isFile()) {
                        continue;
                    }
                    if (recordedPaths.contains(file.getAbsolutePath())) {
                        continue;
                    }
                    if (now - file.lastModified() >= TRASH_MAX_AGE_MS) {
                        if (file.delete()) {
                            purged++;
                        } else {
                            errors.add("Could not purge: " + file.getName());
                        }
                    }
                }
            }
        }
        return new PurgeResult(remaining, purged, errors);
    }
}
