package com.dan.downloadsorganizer;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.swipeRight;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Environment;
import android.os.SystemClock;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class ReviewTrashE2ETest {

    private Context context;
    private File root;

    @Before
    public void setUp() throws Exception {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        root = new File(context.getExternalFilesDir(null), "e2e_review_" + System.currentTimeMillis());
        assertTrue(root.mkdirs() || root.isDirectory());
        OrganizerPaths.setDownloadsDirForTest(root);
        context.getSharedPreferences(OrganizerPrefs.PREFS, Context.MODE_PRIVATE)
                .edit().clear().commit();
    }

    @After
    public void tearDown() throws Exception {
        OrganizerPaths.clearDownloadsDirForTest();
        context.getSharedPreferences(OrganizerPrefs.PREFS, Context.MODE_PRIVATE)
                .edit().clear().commit();
        deleteRecursively(root);
    }

    private File write(File dir, String name, long mtime) throws Exception {
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Could not create " + dir);
        }
        File file = new File(dir, name);
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(name.getBytes(StandardCharsets.UTF_8));
        }
        //noinspection ResultOfMethodCallIgnored
        file.setLastModified(mtime);
        return file;
    }

    @Test
    public void reviewButtonsAndSwipeGesturesDecideAllFiles() throws Exception {
        File useful = new File(root, "Things/Useful");
        long now = System.currentTimeMillis();
        File deleteFile = write(new File(useful, "nested"), "a_delete.txt", now - 1000);
        File protectButtonFile = write(useful, "b_protect.txt", now - 2000);
        File protectSwipeFile = write(useful, "c_protect_swipe.txt", now - 3000);
        File keepButtonFile = write(useful, "d_keep.txt", now - 4000);
        File keepSwipeFile = write(useful, "e_keep_swipe.txt", now - 5000);

        ActivityScenario<ReviewActivity> scenario = ActivityScenario.launch(ReviewActivity.class);
        try {
            waitForCard("a_delete.txt");

            // Delete -> snackbar -> undo restores the file.
            onView(withId(R.id.btnReviewDelete)).perform(click());
            onView(withId(R.id.reviewSnackbar)).check(matches(isDisplayed()));
            assertFalse(deleteFile.exists());
            onView(withId(R.id.btnSnackbarUndo)).perform(click());
            waitForFile(deleteFile, true);
            waitForCard("a_delete.txt");

            // Protect via button.
            onView(withId(R.id.btnReviewProtect)).perform(click());
            waitForCard("b_protect.txt");
            assertTrue(OrganizerPrefs.getProtectedPaths(context)
                    .contains(deleteFile.getAbsolutePath()));

            // Protect via up swipe.
            onView(withId(R.id.reviewCard)).perform(swipeUp());
            waitForCard("c_protect_swipe.txt");
            assertTrue(OrganizerPrefs.getProtectedPaths(context)
                    .contains(protectButtonFile.getAbsolutePath()));

            // Keep via button.
            onView(withId(R.id.btnReviewKeep)).perform(click());
            waitForCard("d_keep.txt");
            assertTrue(OrganizerPrefs.getKeptPaths(context)
                    .contains(protectSwipeFile.getAbsolutePath()));

            // Keep via right swipe.
            onView(withId(R.id.reviewCard)).perform(swipeRight());
            waitForCard("e_keep_swipe.txt");
            waitForKept(keepButtonFile);
            onView(withId(R.id.reviewCard)).perform(swipeRight());
            waitForKept(keepSwipeFile);
            waitForEmptyState();
            onView(withId(R.id.emptyState)).check(matches(isDisplayed()));
            onView(withId(R.id.tvReviewProgress)).check(matches(withText("0 to review")));
        } finally {
            scenario.close();
        }
        assertTrue(deleteFile.isFile());
    }

    @Test
    public void trashListRestoresFileToOriginalLocation() throws Exception {
        File original = write(new File(root, "Things/Useful/sub"), "restore_me.txt",
                System.currentTimeMillis());
        long now = System.currentTimeMillis();
        TrashEntry entry = ReviewEngine.moveToTrash(original, OrganizerPaths.trashDir(context), now);
        assertTrue(entry != null);
        OrganizerPrefs.setTrashEntries(context, List.of(entry));
        assertFalse(original.exists());

        ActivityScenario<TrashActivity> scenario = ActivityScenario.launch(TrashActivity.class);
        try {
            waitForText(R.id.tvTrashName, "restore_me.txt");
            onView(withId(R.id.btnRestore)).perform(click());
            waitForFile(original, true);
            waitForText(R.id.tvTrashEmpty, "Trash is empty");
            assertTrue(OrganizerPrefs.getTrashEntries(context).isEmpty());
        } finally {
            scenario.close();
        }
    }

    private void waitForEmptyState() {
        long deadline = SystemClock.uptimeMillis() + 10_000;
        while (SystemClock.uptimeMillis() < deadline) {
            try {
                onView(withId(R.id.emptyState)).check(matches(isDisplayed()));
                return;
            } catch (AssertionError e) {
                SystemClock.sleep(100);
            }
        }
        throw new AssertionError("Empty state never appeared");
    }

    private void waitForCard(String name) {
        waitForText(R.id.tvCardName, name);
    }

    private void waitForText(int viewId, String expected) {
        long deadline = SystemClock.uptimeMillis() + 10_000;
        AssertionError last = null;
        while (SystemClock.uptimeMillis() < deadline) {
            try {
                onView(withId(viewId)).check(matches(withText(expected)));
                return;
            } catch (AssertionError e) {
                last = e;
                SystemClock.sleep(100);
            }
        }
        throw last;
    }

    private void waitForKept(File file) {
        long deadline = SystemClock.uptimeMillis() + 10_000;
        while (SystemClock.uptimeMillis() < deadline) {
            if (OrganizerPrefs.getKeptPaths(context).contains(file.getAbsolutePath())) {
                return;
            }
            SystemClock.sleep(100);
        }
        throw new AssertionError("File was not kept: " + file.getName());
    }

    private void waitForFile(File file, boolean exists) {
        long deadline = SystemClock.uptimeMillis() + 10_000;
        while (SystemClock.uptimeMillis() < deadline) {
            if (file.exists() == exists) {
                return;
            }
            SystemClock.sleep(100);
        }
        throw new AssertionError("Timed out waiting for " + file + " exists=" + exists);
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
