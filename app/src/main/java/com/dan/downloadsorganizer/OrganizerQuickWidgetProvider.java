package com.dan.downloadsorganizer;

import android.content.Context;
import android.widget.RemoteViews;

/** Compact 4x1 Organizer widget. */
public class OrganizerQuickWidgetProvider extends OrganizerWidgetProvider {
    @Override
    protected RemoteViews render(Context context) {
        return WidgetRenderer.renderQuick(context);
    }
}
