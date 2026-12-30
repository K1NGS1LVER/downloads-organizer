package com.dan.downloadsorganizer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;

/** Persistent low-importance notification for the always-on watcher. */
final class NotificationHelper {

    static final String CHANNEL_ID = "organizer_watcher";
    static final int NOTIFICATION_ID = 1001;

    private NotificationHelper() {
    }

    static void ensureChannel(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.watcher_channel_name),
                NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(context.getString(R.string.watcher_channel_description));
        channel.setShowBadge(false);
        channel.enableVibration(false);
        channel.setSound(null, null);
        manager.createNotificationChannel(channel);
    }

    static Notification build(Context context, boolean access, boolean organizing) {
        ensureChannel(context);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

        Intent openIntent = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent open = PendingIntent.getActivity(context, 10, openIntent, flags);

        PendingIntent organizeNow = PendingIntent.getService(
                context, 11,
                new Intent(context, DownloadWatcherService.class)
                        .setAction(DownloadWatcherService.ACTION_ORGANIZE_NOW),
                flags);
        PendingIntent stop = PendingIntent.getService(
                context, 12,
                new Intent(context, DownloadWatcherService.class)
                        .setAction(DownloadWatcherService.ACTION_STOP),
                flags);

        String title;
        String text;
        if (!access) {
            title = context.getString(R.string.status_permission_title);
            text = context.getString(R.string.watcher_notification_permission);
        } else if (organizing) {
            title = context.getString(R.string.status_working_title);
            text = context.getString(R.string.watcher_notification_working);
        } else {
            title = context.getString(R.string.watcher_notification_title);
            text = context.getString(R.string.watcher_notification_text);
        }

        Icon icon = Icon.createWithResource(context, R.drawable.ic_stat_organizer);
        Notification.Builder builder = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_organizer)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setColor(context.getColor(R.color.mauve))
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(new Notification.Action.Builder(
                        icon, context.getString(R.string.watcher_action_open), open).build())
                .addAction(new Notification.Action.Builder(
                        icon, context.getString(R.string.watcher_action_organize), organizeNow).build())
                .addAction(new Notification.Action.Builder(
                        icon, context.getString(R.string.watcher_action_stop), stop).build());
        return builder.build();
    }
}
