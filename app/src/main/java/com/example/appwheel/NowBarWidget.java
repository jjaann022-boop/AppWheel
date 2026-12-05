package com.example.appwheel;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import com.example.appwheel.Prefs.N;

/** A pill-shaped weather bar whose color and icon follow the weather. */
public class NowBarWidget extends AppWidgetProvider {
    private static final String REFRESH = "com.example.appwheel.NOW_REFRESH";

    private static int px(Context c, float dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    private static Bitmap icon(Context c, int res, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0x33FFFFFF);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        Drawable d = c.getDrawable(res).mutate();
        int inset = Math.round(size * 0.2f);
        d.setBounds(inset, inset, size - inset, size - inset);
        d.draw(canvas);
        return b;
    }

    /** Builds the bar for a widget box of w x h dp. */
    static RemoteViews build(Context c, float w, float h) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.now_bar);
        float thick = clamp(Prefs.get(c, N.NOW_THICK), 24, h);
        float length = clamp(w * Prefs.get(c, N.NOW_LEN) / 100f, Math.min(60, w), w);
        // centered in the box, then moved by the four direction settings and kept inside it
        float left = clamp((w - length) / 2 + Prefs.get(c, N.NOW_RIGHT) - Prefs.get(c, N.NOW_LEFT),
                0, w - length);
        float top = clamp((h - thick) / 2 + Prefs.get(c, N.NOW_DOWN) - Prefs.get(c, N.NOW_UP),
                0, h - thick);
        v.setViewPadding(R.id.now_root, px(c, left), px(c, top),
                px(c, w - length - left), px(c, h - thick - top));
        v.setViewPadding(R.id.now_row, px(c, thick * 0.14f), 0, px(c, 14), 0);

        v.setInt(R.id.now_bg, "setImageAlpha", Math.round(Prefs.get(c, N.NOW_OPACITY) * 2.55f));
        v.setTextViewTextSize(R.id.now_title, TypedValue.COMPLEX_UNIT_SP, clamp(thick * 0.3f, 11, 22));
        v.setTextViewTextSize(R.id.now_subtitle, TypedValue.COMPLEX_UNIT_SP, clamp(thick * 0.23f, 9, 15));
        v.setViewVisibility(R.id.now_subtitle, thick < 38 ? View.GONE : View.VISIBLE);

        int iconRes = R.drawable.wx_ic_sun;
        if (Weather.hasData(c)) {
            int[] look = Weather.look(Prefs.of(c).getInt(Weather.CODE, 0),
                    Prefs.of(c).getInt(Weather.DAY, 1) == 1);
            v.setImageViewResource(R.id.now_bg, look[0]);
            iconRes = look[1];
            v.setTextViewText(R.id.now_title, Weather.title(c));
            v.setTextViewText(R.id.now_subtitle, Weather.subtitle(c));
        } else if (Weather.hasCity(c)) {
            v.setTextViewText(R.id.now_title, "Loading…");
            v.setTextViewText(R.id.now_subtitle, Prefs.of(c).getString(Weather.CITY, ""));
        } else {
            v.setTextViewText(R.id.now_title, "Set your city");
            v.setTextViewText(R.id.now_subtitle, "Tap to open Weather Bar");
        }
        v.setImageViewBitmap(R.id.now_icon, icon(c, iconRes, px(c, thick * 0.72f)));

        // a tap refreshes the weather; with no city yet it opens the settings instead
        PendingIntent tap = Weather.hasCity(c)
                ? PendingIntent.getBroadcast(c, 8,
                        new Intent(c, NowBarWidget.class).setAction(REFRESH)
                                .setData(Uri.parse("appwheel://now/refresh")),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)
                : PendingIntent.getActivity(c, 7,
                        new Intent(c, NowBarActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.now_pill, tap);
        return v;
    }

    private static RemoteViews build(Context c, AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        return build(c, w > 0 ? w : 250, h > 0 ? h : 80);
    }

    /** Redraws every bar from what is saved, with no network use. */
    static void redraw(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, NowBarWidget.class))) {
            m.updateAppWidget(id, build(c, m, id));
        }
    }

    /** Shows what is saved, then fetches fresh weather and shows that. */
    static void refreshAll(Context c, BroadcastReceiver.PendingResult pending) {
        redraw(c);
        new Thread(() -> {
            try {
                if (Weather.refresh(c)) redraw(c);
            } finally {
                if (pending != null) pending.finish();
            }
        }).start();
    }

    static void refreshAll(Context c) { refreshAll(c, null); }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        refreshAll(c, goAsync());
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        m.updateAppWidget(id, build(c, m, id));
    }

    @Override public void onReceive(Context c, Intent i) {
        if (REFRESH.equals(i.getAction())) refreshAll(c, goAsync());
        else super.onReceive(c, i);
    }
}
