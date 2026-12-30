package com.dan.downloadsorganizer;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.view.View;
import android.widget.RemoteViews;

/** Builds Catppuccin Mocha RemoteViews for the Organizer widget. */
public final class WidgetRenderer {

    private WidgetRenderer() {
    }

    public static RemoteViews render(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_organizer);
        boolean access = OrganizerRuntime.hasStorageAccess(context);

        String title;
        String detail;
        if (access) {
            title = OrganizerRuntime.defaultWidgetTitle(context);
            detail = OrganizerRuntime.defaultWidgetDetail(context);
        } else {
            title = context.getString(R.string.status_permission_title);
            detail = context.getString(R.string.widget_permission_detail);
        }
        views.setTextViewText(R.id.widgetStatusTitle, title);
        views.setTextViewText(R.id.widgetStatusDetail, detail);
        PendingIntent openApp = PendingIntent.getActivity(
                context, 2000,
                new Intent(context, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widgetRoot, openApp);
        views.setOnClickPendingIntent(R.id.widgetStatusTitle, openApp);
        views.setOnClickPendingIntent(R.id.widgetStatusDetail, openApp);

        boolean canUndo = access && !OrganizerPrefs.getLastMoves(context).isEmpty();
        setButton(context, views, R.id.widgetOrganize, access, true,
                OrganizerWidgetProvider.ACTION_ORGANIZE, 1001);
        setButton(context, views, R.id.widgetPreview, access, false,
                OrganizerWidgetProvider.ACTION_PREVIEW, 1002);
        if (canUndo) {
            setButton(context, views, R.id.widgetUndo, true, false,
                    OrganizerWidgetProvider.ACTION_UNDO, 1003);
            views.setTextColor(R.id.widgetUndo, context.getColor(R.color.text_primary));
            views.setInt(R.id.widgetUndo, "setBackgroundResource", R.drawable.bg_widget_button);
        } else {
            setNoOp(context, views, R.id.widgetUndo, 1099);
            views.setTextColor(R.id.widgetUndo, context.getColor(R.color.overlay0));
            views.setInt(R.id.widgetUndo, "setBackgroundResource",
                    R.drawable.bg_widget_button_disabled);
        }
        return views;
    }

    private static void setButton(Context context, RemoteViews views, int viewId, boolean access,
                                  boolean primary, String action, int requestCode) {
        PendingIntent pendingIntent;
        if (access) {
            Intent intent = new Intent(context, OrganizerWidgetProvider.class)
                    .setAction(action);
            pendingIntent = PendingIntent.getBroadcast(
                    context, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            Intent intent = new Intent(context, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            pendingIntent = PendingIntent.getActivity(
                    context, 2000 + requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        views.setOnClickPendingIntent(viewId, pendingIntent);
        views.setTextColor(viewId, context.getColor(primary ? R.color.crust : R.color.text_primary));
        views.setInt(viewId, "setBackgroundResource",
                primary ? R.drawable.bg_widget_button_primary : R.drawable.bg_widget_button);
    }

    private static void setNoOp(Context context, RemoteViews views, int viewId, int requestCode) {
        Intent intent = new Intent(context, OrganizerWidgetProvider.class)
                .setAction(OrganizerWidgetProvider.ACTION_NOOP);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(viewId, pendingIntent);
    }

    static int contrastTextColor(Context context, boolean primary) {
        return context.getColor(primary ? R.color.crust : R.color.text_primary);
    }
}
