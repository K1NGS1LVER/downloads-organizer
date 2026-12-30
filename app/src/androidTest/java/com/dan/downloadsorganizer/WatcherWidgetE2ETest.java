package com.dan.downloadsorganizer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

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
public class WatcherWidgetE2ETest {

    private Context context;
    private File root;

    @Before
    public void setUp() throws Exception {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        grantAllFilesAccess();
        assertTrue("MANAGE_EXTERNAL_STORAGE not granted", Environment.isExternalStorageManager());
        root = new File(context.getExternalFilesDir(null), "e2e_watcher_" + System.currentTimeMillis());
        assertTrue(root.mkdirs() || root.isDirectory());
        OrganizerPaths.setDownloadsDirForTest(root);
        context.getSharedPreferences(OrganizerPrefs.PREFS, Context.MODE_PRIVATE)
                .edit().clear().commit();
    }

    @After
    public void tearDown() throws Exception {
        DownloadWatcherService.stop(context);
        OrganizerPaths.clearDownloadsDirForTest();
        context.getSharedPreferences(OrganizerPrefs.PREFS, Context.MODE_PRIVATE)
                .edit().clear().commit();
        deleteRecursively(root);
    }

    private File write(File dir, String name, String content) throws Exception {
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Could not create " + dir);
        }
        File file = new File(dir, name);
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    @Test
    public void watcherAutoOrganizesSettledDownload() throws Exception {
        File loose = write(root, "notes.txt", "watcher notes");
        ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class);
        try {
            DownloadWatcherService.start(context);
            waitForExists(new File(root, "Things/Useful/Documents/notes.txt"), true, 20_000);
            assertFalse(loose.exists());
            assertTrue(OrganizerPrefs.isWatcherEnabled(context));
        } finally {
            DownloadWatcherService.stop(context);
            scenario.close();
        }
        long deadline = SystemClock.uptimeMillis() + 5_000;
        while (SystemClock.uptimeMillis() < deadline && OrganizerPrefs.isWatcherEnabled(context)) {
            SystemClock.sleep(100);
        }
        assertFalse(OrganizerPrefs.isWatcherEnabled(context));
    }

    @Test
    public void widgetRendersAndActionsRunWithoutOpeningApp() throws Exception {
        RemoteViews initial = WidgetRenderer.render(context);
        View view = initial.apply(context, new FrameLayout(context));
        TextView title = view.findViewById(R.id.widgetStatusTitle);
        TextView detail = view.findViewById(R.id.widgetStatusDetail);
        assertNotNull(title);
        assertEquals(context.getString(R.string.status_ready_title), title.getText().toString());
        assertNotNull(view.findViewById(R.id.widgetOrbitOrganize));
        assertNotNull(view.findViewById(R.id.widgetOrbitBubble));
        assertNotNull(view.findViewById(R.id.widgetPreview));
        assertNotNull(view.findViewById(R.id.widgetUndo));

        RemoteViews quick = WidgetRenderer.renderQuick(context);
        View quickView = quick.apply(context, new FrameLayout(context));
        assertNotNull(quickView.findViewById(R.id.widgetQuickStatusTitle));
        assertNotNull(quickView.findViewById(R.id.widgetQuickOrganize));
        assertNotNull(quickView.findViewById(R.id.widgetQuickPreview));
        assertNotNull(quickView.findViewById(R.id.widgetQuickUndo));

        File loose = write(root, "notes.txt", "widget notes");
        context.sendBroadcast(new Intent(context, OrganizerWidgetProvider.class)
                .setAction(OrganizerWidgetProvider.ACTION_ORGANIZE));
        waitForExists(new File(root, "Things/Useful/Documents/notes.txt"), true, 10_000);
        assertFalse(loose.exists());

        waitForStatusTitle("Organized 1 file");
        assertFalse(OrganizerPrefs.getLastMoves(context).isEmpty());

        File previewLoose = write(root, "preview.txt", "preview");
        context.sendBroadcast(new Intent(context, OrganizerWidgetProvider.class)
                .setAction(OrganizerWidgetProvider.ACTION_PREVIEW));
        waitForStatusTitle("Preview: 1 file would move");
        assertTrue(previewLoose.exists());

        context.sendBroadcast(new Intent(context, OrganizerWidgetProvider.class)
                .setAction(OrganizerWidgetProvider.ACTION_UNDO));
        waitForExists(loose, true, 10_000);
        assertFalse(new File(root, "Things/Useful/Documents/notes.txt").exists());
    }

    @Test
    public void syncthingLaunchIntentResolvesToExpectedPackage() {
        Intent launch = SyncLauncher.launchIntent(context);
        if (launch == null) {
            assertNull(context.getPackageManager()
                    .getLaunchIntentForPackage(SyncLauncher.SYNC_PACKAGE));
        } else {
            assertEquals(SyncLauncher.SYNC_PACKAGE, launch.getComponent().getPackageName());
            assertTrue((launch.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0);
        }
    }

    private void grantAllFilesAccess() throws Exception {
        if (Build.VERSION.SDK_INT < 30) {
            return;
        }
        String command = "appops set " + context.getPackageName()
                + " MANAGE_EXTERNAL_STORAGE allow";
        ParcelFileDescriptor pfd = InstrumentationRegistry.getInstrumentation()
                .getUiAutomation().executeShellCommand(command);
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
        for (int i = 0; i < 50 && !Environment.isExternalStorageManager(); i++) {
            SystemClock.sleep(100);
        }
    }

    private void waitForStatusTitle(String expected) {
        long deadline = SystemClock.uptimeMillis() + 10_000;
        while (SystemClock.uptimeMillis() < deadline) {
            String title = OrganizerPrefs.getStatusTitle(context);
            if (expected.equals(title)) {
                return;
            }
            SystemClock.sleep(100);
        }
        throw new AssertionError("Status title never became: " + expected
                + " (was " + OrganizerPrefs.getStatusTitle(context) + ")");
    }

    private void waitForExists(File file, boolean exists, long timeoutMs) {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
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
