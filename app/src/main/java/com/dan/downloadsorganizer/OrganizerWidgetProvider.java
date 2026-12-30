package com.dan.downloadsorganizer;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.RemoteViews;

/** Home-screen widget receiver. Normal actions stay in-process without opening the app. */
public class OrganizerWidgetProvider extends AppWidgetProvider {

    static final String ACTION_ORGANIZE = "com.dan.downloadsorganizer.action.WIDGET_ORGANIZE";
    static final String ACTION_PREVIEW = "com.dan.downloadsorganizer.action.WIDGET_PREVIEW";
    static final String ACTION_UNDO = "com.dan.downloadsorganizer.action.WIDGET_UNDO";
    static final String ACTION_NOOP = "com.dan.downloadsorganizer.action.WIDGET_NOOP";

    protected RemoteViews render(Context context) {
        return WidgetRenderer.render(context);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateWidgets(context, appWidgetManager, appWidgetIds);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager,
                                          int appWidgetId, Bundle newOptions) {
        updateWidgets(context, appWidgetManager, new int[]{appWidgetId});
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_NOOP.equals(action)) {
            return;
        }
        if (ACTION_ORGANIZE.equals(action) || ACTION_PREVIEW.equals(action)
                || ACTION_UNDO.equals(action)) {
            handleAction(context.getApplicationContext(), action, goAsync());
            return;
        }
        super.onReceive(context, intent);
    }

    private static void handleAction(Context context, String action,
                                     PendingResult pendingResult) {
        if (!OrganizerRuntime.hasStorageAccess(context)) {
            try {
                Intent open = new Intent(context, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                context.startActivity(open);
            } catch (Exception ignored) {
                // If background launch is blocked, the next widget refresh shows access needed.
            }
            OrganizerWidgetProvider.updateAll(context);
            pendingResult.finish();
            return;
        }
        try {
            if (ACTION_UNDO.equals(action)) {
                OrganizerRuntime.undo(context, result -> pendingResult.finish());
            } else {
                boolean dryRun = ACTION_PREVIEW.equals(action);
                OrganizerRuntime.organize(context, dryRun, result -> pendingResult.finish());
            }
        } catch (RuntimeException e) {
            pendingResult.finish();
        }
    }

    public static void updateAll(Context context) {
        Context app = context.getApplicationContext();
        AppWidgetManager manager = AppWidgetManager.getInstance(app);
        updateProvider(app, manager, OrganizerWidgetProvider.class);
        updateProvider(app, manager, OrganizerQuickWidgetProvider.class);
    }

    private static void updateProvider(Context context, AppWidgetManager manager,
                                       Class<?> providerClass) {
        ComponentName component = new ComponentName(context, providerClass);
        int[] ids = manager.getAppWidgetIds(component);
        if (ids == null || ids.length == 0) {
            return;
        }
        RemoteViews views = providerClass == OrganizerQuickWidgetProvider.class
                ? WidgetRenderer.renderQuick(context) : WidgetRenderer.render(context);
        for (int id : ids) {
            manager.updateAppWidget(id, views);
        }
    }

    private void updateWidgets(Context context, AppWidgetManager manager, int[] ids) {
        if (ids == null || ids.length == 0) {
            return;
        }
        RemoteViews views = render(context);
        for (int id : ids) {
            manager.updateAppWidget(id, views);
        }
    }
}
