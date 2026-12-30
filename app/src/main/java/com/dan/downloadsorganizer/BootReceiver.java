package com.dan.downloadsorganizer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restarts the watcher foreground service after boot when the user left it enabled. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        Context app = context.getApplicationContext();
        OrganizerWidgetProvider.updateAll(app);
        if (!OrganizerPrefs.isWatcherEnabled(app)) {
            return;
        }
        try {
            Intent service = new Intent(app, DownloadWatcherService.class)
                    .setAction(DownloadWatcherService.ACTION_START);
            app.startForegroundService(service);
        } catch (RuntimeException ignored) {
            // Some ROMs block FGS launch from boot; user can reopen the app.
        }
    }
}
