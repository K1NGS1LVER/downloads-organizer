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
        bindStatus(context, views, R.id.widgetRoot, R.id.widgetStatusTitle,
                R.id.widgetStatusDetail);
        bindActions(context, views, new ButtonIds(
                R.id.widgetOrganize, R.id.widgetOrganizeLabel,
                R.id.widgetPreview, 0, R.id.widgetUndo, 0, R.id.widgetUndoIcon));
        return views;
    }

    public static RemoteViews renderQuick(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(),
                R.layout.widget_organizer_quick);
        bindStatus(context, views, R.id.widgetQuickRoot, R.id.widgetQuickStatusTitle,
                R.id.widgetQuickStatusDetail);
        bindActions(context, views, new ButtonIds(
                R.id.widgetQuickOrganize, R.id.widgetQuickOrganizeLabel,
                R.id.widgetQuickPreview, 0, R.id.widgetQuickUndo, 0,
                R.id.widgetQuickUndoIcon));
        return views;
    }

    private static void bindStatus(Context context, RemoteViews views, int rootId,
                                   int titleId, int detailId) {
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
        views.setTextViewText(titleId, title);
        views.setTextViewText(detailId, detail);
        PendingIntent openApp = PendingIntent.getActivity(
                context, 2000,
                new Intent(context, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(rootId, openApp);
        views.setOnClickPendingIntent(titleId, openApp);
        views.setOnClickPendingIntent(detailId, openApp);
    }

    private static void bindActions(Context context, RemoteViews views, ButtonIds ids) {
        boolean access = OrganizerRuntime.hasStorageAccess(context);
        boolean canUndo = access && !OrganizerPrefs.getLastMoves(context).isEmpty();

        setActionButton(context, views, ids.organize, ids.organizeLabel, access, true,
                OrganizerWidgetProvider.ACTION_ORGANIZE, 1001);
        setActionButton(context, views, ids.preview, ids.previewLabel, access, false,
                OrganizerWidgetProvider.ACTION_PREVIEW, 1002);
        if (canUndo) {
            setActionButton(context, views, ids.undo, ids.undoLabel, true, false,
                    OrganizerWidgetProvider.ACTION_UNDO, 1003);
            if (ids.undoIcon != 0) {
                views.setImageViewResource(ids.undoIcon, R.drawable.ic_widget_undo);
            }
        } else {
            setNoOp(context, views, ids.undo, 1099);
            views.setInt(ids.undo, "setBackgroundResource",
                    R.drawable.bg_widget_button_disabled);
            if (ids.undoLabel != 0) {
                views.setTextColor(ids.undoLabel, context.getColor(R.color.overlay0));
            }
            if (ids.undoIcon != 0) {
                views.setImageViewResource(ids.undoIcon, R.drawable.ic_widget_undo_disabled);
            }
        }
    }

    private static void setActionButton(Context context, RemoteViews views, int viewId,
                                        int labelId, boolean access, boolean primary,
                                        String action, int requestCode) {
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
        if (labelId != 0) {
            views.setTextColor(labelId, contrastTextColor(context, primary));
        }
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

    private static final class ButtonIds {
        final int organize;
        final int organizeLabel;
        final int preview;
        final int previewLabel;
        final int undo;
        final int undoLabel;
        final int undoIcon;

        ButtonIds(int organize, int organizeLabel, int preview, int previewLabel,
                  int undo, int undoLabel, int undoIcon) {
            this.organize = organize;
            this.organizeLabel = organizeLabel;
            this.preview = preview;
            this.previewLabel = previewLabel;
            this.undo = undo;
            this.undoLabel = undoLabel;
            this.undoIcon = undoIcon;
        }
    }
}
