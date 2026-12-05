package com.example.appwheel;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;
import com.example.appwheel.Prefs.N;

/** A pill-shaped weather bar whose color and icon follow the weather. */
public class NowBarWidget extends AppWidgetProvider {
    private static final String REFRESH = "com.example.appwheel.NOW_REFRESH";

    static RemoteViews build(Context c) {
        int[] layouts = {R.layout.now_bar_small, R.layout.now_bar_medium, R.layout.now_bar_large};
        RemoteViews v = new RemoteViews(c.getPackageName(), layouts[Prefs.get(c, N.NOW_HEIGHT)]);
        v.setInt(R.id.now_bg, "setImageAlpha", Math.round(Prefs.get(c, N.NOW_OPACITY) * 2.55f));
        if (Weather.hasData(c)) {
            int[] look = Weather.look(Prefs.of(c).getInt(Weather.CODE, 0),
                    Prefs.of(c).getInt(Weather.DAY, 1) == 1);
            v.setImageViewResource(R.id.now_bg, look[0]);
            v.setImageViewResource(R.id.now_icon, look[1]);
            v.setTextViewText(R.id.now_title, Weather.title(c));
            v.setTextViewText(R.id.now_subtitle, Weather.subtitle(c));
        } else if (Weather.hasCity(c)) {
            v.setTextViewText(R.id.now_title, "Loading…");
            v.setTextViewText(R.id.now_subtitle, Prefs.of(c).getString(Weather.CITY, ""));
        } else {
            v.setTextViewText(R.id.now_title, "Set your city");
            v.setTextViewText(R.id.now_subtitle, "Tap to open App Wheel");
        }
        // a tap refreshes the weather; with no city yet it opens the settings instead
        PendingIntent tap = Weather.hasCity(c)
                ? PendingIntent.getBroadcast(c, 8,
                        new Intent(c, NowBarWidget.class).setAction(REFRESH)
                                .setData(Uri.parse("appwheel://now/refresh")),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)
                : PendingIntent.getActivity(c, 7,
                        new Intent(c, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.now_root, tap);
        return v;
    }

    private static void drawAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, NowBarWidget.class))) {
            m.updateAppWidget(id, build(c));
        }
    }

    /** Shows what is saved, then fetches fresh weather and shows that. */
    static void refreshAll(Context c, BroadcastReceiver.PendingResult pending) {
        drawAll(c);
        new Thread(() -> {
            try {
                if (Weather.refresh(c)) drawAll(c);
            } finally {
                if (pending != null) pending.finish();
            }
        }).start();
    }

    static void refreshAll(Context c) { refreshAll(c, null); }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        refreshAll(c, goAsync());
    }

    @Override public void onReceive(Context c, Intent i) {
        if (REFRESH.equals(i.getAction())) refreshAll(c, goAsync());
        else super.onReceive(c, i);
    }
}
