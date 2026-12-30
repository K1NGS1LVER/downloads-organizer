package com.dan.downloadsorganizer;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.text.TextUtils;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RunWith(AndroidJUnit4.class)
public class OrganizerE2ETest {

    private Context targetContext;
    private File downloadsDir;
    private File thingsDir;
    private String prefix;
    private File audioFixture;
    private File bookFixture;
    private File unknownFixture;
    private File aiFixture;
    private File partialFixture;
    private ActivityScenario<MainActivity> scenario;

    @Before
    public void setUp() throws Exception {
        targetContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        downloadsDir = new File(Environment.getExternalStorageDirectory(), "Download");
        thingsDir = new File(downloadsDir, "Things");
        grantAllFilesAccess();

        assertTrue("MANAGE_EXTERNAL_STORAGE not granted", Environment.isExternalStorageManager());
        assertTrue("Download folder missing", downloadsDir.isDirectory());

        targetContext.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
                .edit().clear().commit();

        prefix = "e2etest_" + System.currentTimeMillis() + "_";
        audioFixture = writeFixture(prefix + "track.opus", "audio-bytes");
        bookFixture = writeFixture(prefix + "book.epub", "book-bytes");
        unknownFixture = writeFixture(prefix + "mystery.xyz", "mystery-bytes");
        aiFixture = writeFixture(prefix + "notes.txt", "notes-bytes");
        partialFixture = writeFixture(prefix + "movie.mp4.part", "partial-bytes");
    }

    @After
    public void tearDown() throws Exception {
        if (scenario != null) {
            scenario.close();
            scenario = null;
        }
        cleanupFixtures(downloadsDir);
        targetContext.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
                .edit().clear().commit();
    }

    @Test
    public void previewOrganizeAndUndoWorkEndToEnd() throws Exception {
        scenario = ActivityScenario.launch(MainActivity.class);

        onView(withId(R.id.btnOrganize)).check(matches(withText("Organize Downloads")));
        onView(withId(R.id.btnPreview)).check(matches(isEnabled()));

        // Preview: UI updates, nothing moves.
        onView(withId(R.id.btnPreview)).perform(click());
        waitForStatus("Preview:");
        assertTrue(audioFixture.exists());
        assertTrue(bookFixture.exists());
        assertTrue(unknownFixture.exists());
        assertTrue(aiFixture.exists());
        onView(withId(R.id.tvDetails)).check(matches(withText(containsString("Audio staging"))));
        onView(withId(R.id.tvDetails)).check(matches(withText(containsString("Useful"))));

        // Organize: files are moved into Things.
        onView(withId(R.id.btnOrganize)).perform(click());
        waitForStatus("Organized ");
        waitForFilesMoved(true);

        File movedAudio = new File(thingsDir, "Audio staging /" + audioFixture.getName());
        File movedBook = new File(thingsDir, "Books/" + bookFixture.getName());
        File movedUnknown = new File(thingsDir, "Useful/" + unknownFixture.getName());
        File movedAi = new File(thingsDir, "Useful/Documents/" + aiFixture.getName());
        assertTrue(movedAudio.isFile());
        assertTrue(movedBook.isFile());
        assertTrue(movedUnknown.isFile());
        assertTrue(movedAi.isFile());
        assertTrue("partial download must be skipped", partialFixture.isFile());
        assertFalse(audioFixture.exists());
        assertFalse(bookFixture.exists());
        assertFalse(unknownFixture.exists());
        assertFalse(aiFixture.exists());
        onView(withId(R.id.tvStatusTitle)).check(matches(isDisplayed()));
        onView(withId(R.id.btnUndo)).check(matches(isEnabled()));

        // Undo history is persisted, so it survives the activity being recreated.
        scenario.recreate();
        onView(withId(R.id.btnUndo)).check(matches(isEnabled()));

        // Undo: files return to Download.
        onView(withId(R.id.btnUndo)).perform(click());
        waitForStatus("Restored ");
        waitForFilesMoved(false);

        assertTrue(audioFixture.isFile());
        assertTrue(bookFixture.isFile());
        assertTrue(unknownFixture.isFile());
        assertTrue(aiFixture.isFile());
        assertFalse(movedAudio.exists());
        assertFalse(movedBook.exists());
        assertFalse(movedUnknown.exists());
        assertFalse(movedAi.exists());
        onView(withId(R.id.btnUndo)).check(matches(not(isEnabled())));
    }

    private File writeFixture(String name, String content) throws IOException {
        File file = new File(downloadsDir, name);
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    private void grantAllFilesAccess() throws Exception {
        if (Build.VERSION.SDK_INT < 30) {
            return;
        }
        String command = "appops set " + targetContext.getPackageName()
                + " MANAGE_EXTERNAL_STORAGE allow";
        ParcelFileDescriptor pfd = InstrumentationRegistry.getInstrumentation()
                .getUiAutomation().executeShellCommand(command);
        drain(pfd);
        for (int i = 0; i < 50 && !Environment.isExternalStorageManager(); i++) {
            SystemClock.sleep(100);
        }
    }

    private static void drain(ParcelFileDescriptor pfd) throws IOException {
        try (FileInputStream in = new FileInputStream(pfd.getFileDescriptor());
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[256];
            int n;
            while ((n = in.read(buf)) >= 0) {
                out.write(buf, 0, n);
            }
        } finally {
            pfd.close();
        }
    }

    private void waitForStatus(String expected) {
        long deadline = SystemClock.uptimeMillis() + 10000;
        AssertionError last = null;
        while (SystemClock.uptimeMillis() < deadline) {
            try {
                onView(withId(R.id.tvStatusTitle)).check(matches(withText(containsString(expected))));
                return;
            } catch (AssertionError e) {
                last = e;
                SystemClock.sleep(100);
            }
        }
        throw last;
    }

    private void waitForFilesMoved(boolean moved) {
        long deadline = SystemClock.uptimeMillis() + 10000;
        while (SystemClock.uptimeMillis() < deadline) {
            boolean rootExists = audioFixture.exists() && bookFixture.exists()
                    && unknownFixture.exists() && aiFixture.exists();
            boolean destExists = new File(thingsDir, "Audio staging /" + audioFixture.getName()).exists()
                    && new File(thingsDir, "Books/" + bookFixture.getName()).exists()
                    && new File(thingsDir, "Useful/" + unknownFixture.getName()).exists()
                    && new File(thingsDir, "Useful/Documents/" + aiFixture.getName()).exists();
            if ((moved && !rootExists && destExists) || (!moved && rootExists && !destExists)) {
                return;
            }
            SystemClock.sleep(100);
        }
        throw new AssertionError("Timed out waiting for fixtures to be " + (moved ? "moved" : "restored"));
    }

    private void cleanupFixtures(File dir) {
        File[] entries = dir.listFiles();
        if (entries == null) {
            return;
        }
        for (File entry : entries) {
            if (entry.isDirectory()) {
                String name = entry.getName();
                if (name.equals("Things") || name.equals("YTDLnis")) {
                    cleanupFixtures(entry);
                }
                continue;
            }
            if (entry.getName().startsWith(prefix)) {
                //noinspection ResultOfMethodCallIgnored
                entry.delete();
            }
        }
    }
}
