package com.dan.downloadsorganizer;

import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.FileObserver;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Foreground watcher that auto-organizes new downloads after they settle. */
public class DownloadWatcherService extends Service {

    public static final String ACTION_START = "com.dan.downloadsorganizer.action.WATCHER_START";
    public static final String ACTION_STOP = "com.dan.downloadsorganizer.action.WATCHER_STOP";
    public static final String ACTION_ORGANIZE_NOW =
            "com.dan.downloadsorganizer.action.WATCHER_ORGANIZE_NOW";

    static final long SETTLE_MS = 5_000L;
    private static final long POLL_IDLE_MS = 10_000L;
    private static final long POLL_PENDING_MS = 1_500L;
    private static final long PURGE_INTERVAL_MS = 6L * 60L * 60L * 1000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SettleTracker tracker;
    private FileObserver observer;
    private File downloadsDir;
    private boolean organizing = false;
    private boolean foregroundStarted = false;
    private long lastPurgeAt = 0L;

    private final Runnable tick = () -> runTick();

    private final Runnable purgeTask = new Runnable() {
        @Override
        public void run() {
            OrganizerRuntime.purgeTrash(DownloadWatcherService.this);
            lastPurgeAt = System.currentTimeMillis();
            handler.postDelayed(this, PURGE_INTERVAL_MS);
        }
    };

    public static void start(Context context) {
        Context app = context.getApplicationContext();
        OrganizerPrefs.setWatcherEnabled(app, true);
        Intent intent = new Intent(app, DownloadWatcherService.class).setAction(ACTION_START);
        app.startForegroundService(intent);
    }

    public static void stop(Context context) {
        Context app = context.getApplicationContext();
        OrganizerPrefs.setWatcherEnabled(app, false);
        app.stopService(new Intent(app, DownloadWatcherService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        tracker = new SettleTracker(SETTLE_MS);
        NotificationHelper.ensureChannel(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            OrganizerPrefs.setWatcherEnabled(this, false);
            stopWatcher();
            return START_NOT_STICKY;
        }

        if (ACTION_START.equals(action)) {
            OrganizerPrefs.setWatcherEnabled(this, true);
        }
        boolean access = OrganizerRuntime.hasStorageAccess(this);
        startForegroundCompat(NotificationHelper.build(this, access, organizing));
        foregroundStarted = true;

        OrganizerWidgetProvider.updateAll(this);
        downloadsDir = OrganizerPaths.downloadsDir(this);
        startObserver();
        handler.removeCallbacks(tick);
        handler.removeCallbacks(purgeTask);
        if (lastPurgeAt == 0L || System.currentTimeMillis() - lastPurgeAt >= PURGE_INTERVAL_MS) {
            handler.post(purgeTask);
        } else {
            handler.postDelayed(purgeTask, PURGE_INTERVAL_MS);
        }

        if (ACTION_ORGANIZE_NOW.equals(action)) {
            if (access) {
                triggerOrganize();
            } else {
                handler.post(tick);
                tryOpenPermissionGate();
            }
        } else {
            handler.post(tick);
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(purgeTask);
        stopObserver();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void startForegroundCompat(android.app.Notification notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NotificationHelper.NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NotificationHelper.NOTIFICATION_ID, notification);
        }
    }

    private void stopWatcher() {
        if (foregroundStarted) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            foregroundStarted = false;
        }
        stopSelf();
    }

    private void tryOpenPermissionGate() {
        try {
            Intent open = new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(open);
        } catch (Exception ignored) {
            // Notification content intent remains the fallback route to the app.
        }
    }

    private void startObserver() {
        stopObserver();
        if (downloadsDir == null || !downloadsDir.isDirectory()) {
            return;
        }
        try {
            observer = new FileObserver(downloadsDir.getAbsolutePath(),
                    FileObserver.CREATE | FileObserver.CLOSE_WRITE | FileObserver.MOVED_TO
                            | FileObserver.MOVED_FROM | FileObserver.DELETE | FileObserver.ATTRIB) {
                @Override
                public void onEvent(int event, String path) {
                    handler.removeCallbacks(tick);
                    handler.post(tick);
                }
            };
            observer.startWatching();
        } catch (RuntimeException e) {
            observer = null;
        }
    }

    private void stopObserver() {
        if (observer != null) {
            try {
                observer.stopWatching();
            } catch (RuntimeException ignored) {
                // Observer was already gone.
            }
            observer = null;
        }
    }

    private void runTick() {
        boolean access = OrganizerRuntime.hasStorageAccess(this);
        if (!access) {
            updateNotification(false);
            scheduleNext(POLL_IDLE_MS);
            return;
        }
        if (downloadsDir == null) {
            downloadsDir = OrganizerPaths.downloadsDir(this);
            startObserver();
        }
        Map<String, String> snapshot = snapshotLooseFiles(downloadsDir);
        boolean settled = tracker.observe(snapshot, System.currentTimeMillis());
        updateNotification(false);
        if (settled && !organizing) {
            triggerOrganize();
            return;
        }
        scheduleNext(tracker.isPending() ? POLL_PENDING_MS : POLL_IDLE_MS);
    }

    private void triggerOrganize() {
        if (organizing) {
            return;
        }
        organizing = true;
        handler.removeCallbacks(tick);
        updateNotification(true);
        OrganizerRuntime.organize(this, false, result -> {
            organizing = false;
            updateNotification(false);
            handler.removeCallbacks(tick);
            handler.postDelayed(tick, POLL_IDLE_MS);
        });
    }

    private void scheduleNext(long delayMs) {
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, delayMs);
    }

    private void updateNotification(boolean working) {
        if (!foregroundStarted) {
            return;
        }
        boolean access = OrganizerRuntime.hasStorageAccess(this);
        android.app.Notification notification = NotificationHelper.build(this, access, working);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.notify(NotificationHelper.NOTIFICATION_ID, notification);
        }
    }

    private static Map<String, String> snapshotLooseFiles(File dir) {
        Map<String, String> snapshot = new HashMap<>();
        if (dir == null) {
            return snapshot;
        }
        File[] entries = dir.listFiles();
        if (entries == null) {
            return snapshot;
        }
        for (File file : entries) {
            if (!file.isFile()) {
                continue;
            }
            String name = file.getName();
            if (name.startsWith(".") || OrganizerEngine.isIgnoredFile(name)) {
                continue;
            }
            snapshot.put(name, file.length() + ":" + file.lastModified());
        }
        return snapshot;
    }
}
