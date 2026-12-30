package com.dan.downloadsorganizer;

import android.content.Context;
import android.os.Environment;

import java.io.File;

/** Central filesystem locations, with a test-only override for isolated E2E roots. */
public final class OrganizerPaths {

    static final String TRASH_DIR_NAME = ".OrganizerTrash";

    private static volatile File testDownloadsDir;

    private OrganizerPaths() {
    }

    public static File downloadsDir(Context context) {
        File override = testDownloadsDir;
        if (override != null) {
            return override;
        }
        return new File(Environment.getExternalStorageDirectory(), "Download");
    }

    public static File thingsDir(Context context) {
        return new File(downloadsDir(context), "Things");
    }

    public static File usefulDir(Context context) {
        return new File(thingsDir(context), OrganizerEngine.CAT_USEFUL);
    }

    public static File trashDir(Context context) {
        return new File(downloadsDir(context), TRASH_DIR_NAME);
    }

    public static void setDownloadsDirForTest(File dir) {
        testDownloadsDir = dir;
    }

    public static void clearDownloadsDirForTest() {
        testDownloadsDir = null;
    }
}
