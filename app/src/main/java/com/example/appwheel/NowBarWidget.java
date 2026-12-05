package com.example.appwheel;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import com.example.appwheel.Prefs.N;

/** A pill-shaped bar. Its only setting is how see-through it is. */
public class NowBarWidget extends AppWidgetProvider {
    static RemoteViews build(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.now_bar);
        v.setInt(R.id.now_bg, "setImageAlpha", Math.round(Prefs.get(c, N.NOW_OPACITY) * 2.55f));
        v.setOnClickPendingIntent(R.id.now_root, PendingIntent.getActivity(c, 7,
                new Intent(c, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, build(c));
    }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, NowBarWidget.class));
        if (ids.length > 0) new NowBarWidget().onUpdate(c, m, ids);
    }
}
