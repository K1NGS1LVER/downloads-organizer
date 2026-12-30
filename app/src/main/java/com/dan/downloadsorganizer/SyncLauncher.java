package com.dan.downloadsorganizer;

import android.content.Context;
import android.content.Intent;

/** Opens the installed Syncthing-Fork app; Organizer never implements cloud sync itself. */
final class SyncLauncher {

    static final String SYNC_PACKAGE = "com.github.catfriend1.syncthingfork";

    private SyncLauncher() {
    }

    static Intent launchIntent(Context context) {
        Intent launch = context.getPackageManager().getLaunchIntentForPackage(SYNC_PACKAGE);
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        return launch;
    }

    static boolean open(Context context) {
        Intent launch = launchIntent(context);
        if (launch == null) {
            return false;
        }
        try {
            context.startActivity(launch);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
