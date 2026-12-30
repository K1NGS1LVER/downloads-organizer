package com.dan.downloadsorganizer;

/** One deleted file that can be restored until its 7-day purge deadline. */
public final class TrashEntry {

    public final String originalPath;
    public final String trashPath;
    public final long deletedAt;

    public TrashEntry(String originalPath, String trashPath, long deletedAt) {
        this.originalPath = originalPath;
        this.trashPath = trashPath;
        this.deletedAt = deletedAt;
    }
}
