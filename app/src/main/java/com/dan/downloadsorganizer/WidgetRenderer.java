package com.dan.downloadsorganizer;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Builds Catppuccin Mocha RemoteViews for the Organizer widgets. */
public final class WidgetRenderer {

    private WidgetRenderer() {
    }

    public static RemoteViews render(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_organizer);
        boolean access = OrganizerRuntime.hasStorageAccess(context);
        bindStatusText(context, views, access, R.id.widgetStatusTitle,
                R.id.widgetStatusDetail);

        PendingIntent openApp = openAppIntent(context, 2000);
        views.setOnClickPendingIntent(R.id.widgetOrbitBubble, openApp);
        views.setOnClickPendingIntent(R.id.widgetStatusTitle, openApp);
        views.setOnClickPendingIntent(R.id.widgetStatusDetail, openApp);

        PendingIntent organize = actionIntent(context, access,
                OrganizerWidgetProvider.ACTION_ORGANIZE, 1001);
        views.setOnClickPendingIntent(R.id.widgetOrbitOrganize, organize);

        PendingIntent preview = actionIntent(context, access,
                OrganizerWidgetProvider.ACTION_PREVIEW, 1002);
        views.setOnClickPendingIntent(R.id.widgetPreview, preview);
        views.setInt(R.id.widgetPreview, "setBackgroundResource",
                R.drawable.bg_widget_moon);

        boolean canUndo = access && !OrganizerPrefs.getLastMoves(context).isEmpty();
        if (canUndo) {
            views.setOnClickPendingIntent(R.id.widgetUndo, actionIntent(context, true,
                    OrganizerWidgetProvider.ACTION_UNDO, 1003));
            views.setInt(R.id.widgetUndo, "setBackgroundResource",
                    R.drawable.bg_widget_moon);
            views.setImageViewResource(R.id.widgetUndo, R.drawable.ic_widget_undo);
        } else {
            setNoOp(context, views, R.id.widgetUndo, 1099);
            views.setInt(R.id.widgetUndo, "setBackgroundResource",
                    R.drawable.bg_widget_moon_disabled);
            views.setImageViewResource(R.id.widgetUndo, R.drawable.ic_widget_undo_disabled);
        }
        return views;
    }

    public static RemoteViews renderQuick(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(),
                R.layout.widget_organizer_quick);
        bindStatus(context, views, R.id.widgetQuickRoot, R.id.widgetQuickStatusTitle,
                R.id.widgetQuickStatusDetail);
        bindQuickActions(context, views);
        return views;
    }

    private static void bindStatus(Context context, RemoteViews views, int rootId,
                                   int titleId, int detailId) {
        boolean access = OrganizerRuntime.hasStorageAccess(context);
        bindStatusText(context, views, access, titleId, detailId);
        PendingIntent openApp = openAppIntent(context, 2000);
        views.setOnClickPendingIntent(rootId, openApp);
        views.setOnClickPendingIntent(titleId, openApp);
        views.setOnClickPendingIntent(detailId, openApp);
    }

    private static void bindStatusText(Context context, RemoteViews views, boolean access,
                                       int titleId, int detailId) {
        String title;
        String detail;
        if (access) {
            title = OrganizerRuntime.defaultWidgetTitle(context);
            detail = OrganizerRuntime.defaultWidgetDetail(context);
        } else {
            title = context.getString(R.string.status_permission_title);
            detail = context.getString(R.string.widget_permission_detail);
        }
        views.setTextViewText(titleId, title);
        views.setTextViewText(detailId, detail);
    }

    private static void bindQuickActions(Context context, RemoteViews views) {
        boolean access = OrganizerRuntime.hasStorageAccess(context);
        boolean canUndo = access && !OrganizerPrefs.getLastMoves(context).isEmpty();

        setSquareButton(context, views, R.id.widgetQuickOrganize,
                R.id.widgetQuickOrganizeLabel, access, true,
                OrganizerWidgetProvider.ACTION_ORGANIZE, 1001);
        setSquareButton(context, views, R.id.widgetQuickPreview, 0, access, false,
                OrganizerWidgetProvider.ACTION_PREVIEW, 1002);
        if (canUndo) {
            setSquareButton(context, views, R.id.widgetQuickUndo, 0, true, false,
                    OrganizerWidgetProvider.ACTION_UNDO, 1003);
            views.setImageViewResource(R.id.widgetQuickUndoIcon, R.drawable.ic_widget_undo);
        } else {
            setNoOp(context, views, R.id.widgetQuickUndo, 1099);
            views.setInt(R.id.widgetQuickUndo, "setBackgroundResource",
                    R.drawable.bg_widget_button_disabled);
            views.setImageViewResource(R.id.widgetQuickUndoIcon,
                    R.drawable.ic_widget_undo_disabled);
        }
    }

    private static void setSquareButton(Context context, RemoteViews views, int viewId,
                                        int labelId, boolean access, boolean primary,
                                        String action, int requestCode) {
        views.setOnClickPendingIntent(viewId,
                actionIntent(context, access, action, requestCode));
        if (labelId != 0) {
            views.setTextColor(labelId,
                    context.getColor(primary ? R.color.crust : R.color.text_primary));
        }
        views.setInt(viewId, "setBackgroundResource",
                primary ? R.drawable.bg_widget_button_primary : R.drawable.bg_widget_button);
    }

    private static PendingIntent actionIntent(Context context, boolean access,
                                              String action, int requestCode) {
        if (access) {
            Intent intent = new Intent(context, OrganizerWidgetProvider.class)
                    .setAction(action);
            return PendingIntent.getBroadcast(
                    context, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        Intent intent = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(
                context, 2000 + requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent openAppIntent(Context context, int requestCode) {
        Intent intent = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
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
