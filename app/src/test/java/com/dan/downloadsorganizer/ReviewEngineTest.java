package com.dan.downloadsorganizer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ReviewEngineTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private File write(File dir, String name, String content, long mtime) throws Exception {
        File file = new File(dir, name);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Could not create " + dir);
        }
        Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
        //noinspection ResultOfMethodCallIgnored
        file.setLastModified(mtime);
        return file;
    }

    @Test
    public void scanIsRecursiveNewestFirstAndExcludesKeptAndProtected() throws Exception {
        File useful = tmp.newFolder("Useful");
        File old = write(useful, "old.txt", "old", 1_000L);
        File mid = write(new File(useful, "nested/deep"), "mid.txt", "mid", 2_000L);
        File newest = write(useful, "new.txt", "new", 3_000L);
        write(new File(useful, "empty"), "zero.txt", "", 500L);

        Set<String> kept = new HashSet<>(Collections.singletonList(old.getAbsolutePath()));
        Set<String> protectedPaths = new HashSet<>(Collections.singletonList(mid.getAbsolutePath()));
        List<ReviewEngine.ReviewItem> items =
                ReviewEngine.scanUseful(useful, kept, protectedPaths);

        assertEquals(2, items.size());
        assertEquals(newest.getName(), items.get(0).name);
        assertEquals("new.txt", items.get(0).relativePath);
        assertEquals("empty/zero.txt", items.get(1).relativePath);
        assertFalse(items.contains(newest.getName()));
        assertEquals(3_000L, items.get(0).lastModified);
    }

    @Test
    public void moveToTrashAndRestoreRoundTrip() throws Exception {
        File downloads = tmp.newFolder("Download");
        File useful = new File(downloads, "Things/Useful");
        File trash = new File(downloads, ".OrganizerTrash");
        File file = write(useful, "notes.txt", "hello", 1_000L);

        TrashEntry entry = ReviewEngine.moveToTrash(file, trash, 10_000L);
        assertNotNull(entry);
        assertFalse(file.exists());
        assertTrue(new File(entry.trashPath).isFile());
        assertEquals("hello", new String(Files.readAllBytes(
                new File(entry.trashPath).toPath()), StandardCharsets.UTF_8));
        assertEquals(10_000L, new File(entry.trashPath).lastModified());
        assertEquals(file.getAbsolutePath(), entry.originalPath);

        ReviewEngine.RestoreResult restored = ReviewEngine.restore(entry);
        assertTrue(restored.success());
        assertTrue(file.isFile());
        assertFalse(new File(entry.trashPath).exists());
        assertEquals("hello", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void restoreAddsCollisionSuffixWhenOriginalOccupied() throws Exception {
        File downloads = tmp.newFolder("Download2");
        File useful = new File(downloads, "Things/Useful");
        File trash = new File(downloads, ".OrganizerTrash");
        File file = write(useful, "report.pdf", "old", 1_000L);
        TrashEntry entry = ReviewEngine.moveToTrash(file, trash, 10_000L);
        assertNotNull(entry);
        write(useful, "report.pdf", "new", 2_000L);

        ReviewEngine.RestoreResult restored = ReviewEngine.restore(entry);
        assertTrue(restored.success());
        assertNotNull(restored.restoredFile);
        assertFalse(restored.restoredFile.getAbsolutePath().equals(file.getAbsolutePath()));
        assertTrue(restored.restoredFile.getName().matches("report_\\d{8}_\\d{6}\\.pdf"));
        assertEquals("new", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        assertEquals("old", new String(Files.readAllBytes(
                restored.restoredFile.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void purgeRemovesExpiredRecordsAndOrphanFilesButKeepsRecent() throws Exception {
        File trash = tmp.newFolder(".OrganizerTrash");
        long now = 100L * 24L * 60L * 60L * 1000L;
        File oldFile = write(trash, "old__a.txt", "old", now - ReviewEngine.TRASH_MAX_AGE_MS - 1);
        File boundaryFile = write(trash, "boundary__b.txt", "boundary", now);
        File orphanOld = write(trash, "orphan_old", "orphan", now - ReviewEngine.TRASH_MAX_AGE_MS);
        File orphanNew = write(trash, "orphan_new", "orphan", now - 1_000L);

        TrashEntry oldEntry = new TrashEntry("/orig/a.txt", oldFile.getAbsolutePath(),
                now - ReviewEngine.TRASH_MAX_AGE_MS);
        TrashEntry boundaryEntry = new TrashEntry("/orig/b.txt", boundaryFile.getAbsolutePath(), now);
        List<TrashEntry> entries = List.of(oldEntry, boundaryEntry);

        ReviewEngine.PurgeResult result = ReviewEngine.purgeExpired(entries, trash, now);
        assertEquals(1, result.remaining.size());
        assertEquals(boundaryEntry.trashPath, result.remaining.get(0).trashPath);
        assertTrue(result.purged >= 2);
        assertFalse(oldFile.exists());
        assertFalse(orphanOld.exists());
        assertTrue(boundaryFile.exists());
        assertTrue(orphanNew.exists());
    }

    @Test
    public void purgeTreatsMissingFileAsAlreadyGone() throws Exception {
        File trash = tmp.newFolder("trashFail");
        long now = 20L * 24L * 60L * 60L * 1000L;
        TrashEntry missing = new TrashEntry("/orig/gone.txt",
                new File(trash, "gone__gone.txt").getAbsolutePath(),
                now - ReviewEngine.TRASH_MAX_AGE_MS - 1);
        ReviewEngine.PurgeResult result =
                ReviewEngine.purgeExpired(List.of(missing), trash, now);
        // Missing files are treated as already purged, not retained.
        assertEquals(0, result.remaining.size());
        assertEquals(1, result.purged);
    }

    @Test
    public void missingUsefulDirectoryReturnsEmptyList() throws Exception {
        File missing = new File(tmp.getRoot(), "nope");
        assertTrue(ReviewEngine.scanUseful(missing, null, null).isEmpty());
        assertNull(ReviewEngine.moveToTrash(null, tmp.getRoot(), 1L));
    }
}
