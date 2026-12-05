package com.example.appwheel;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import com.example.appwheel.Prefs.N;

/** The weather bar's own window: a lock-screen preview on top, settings below, Add at the bottom. */
public class NowBarActivity extends Activity {
    private static final int PAGE = 0xFF0F1115, CARD = 0xFF1A1D24, CHIP = 0xFF272B35;
    private static final int ACCENT = 0xFF4A8FD0, MUTED = 0xFF9AA0AE, WHITE = 0xFFFFFFFF;
    // the box the preview gives the bar, in dp; real boxes depend on the home or lock screen
    private static final int PHONE_W = 360, PHONE_H = 760, SLOT_W = 212, SLOT_H = 110;

    private FrameLayout slot;
    private float dp;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(PAGE);
        getWindow().setNavigationBarColor(PAGE);

        LinearLayout page = column();
        page.setBackgroundColor(PAGE);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        page.setFitsSystemWindows(true);

        TextView title = label("Weather Bar", 22, WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(px(20), px(10), px(20), px(8));
        page.addView(title);

        FrameLayout holder = new FrameLayout(this);
        holder.addView(lockPreview(), new FrameLayout.LayoutParams(px(150), px(317), Gravity.CENTER));
        page.addView(holder, margins(-1, px(325), 0, 0, 0, 8));

        LinearLayout form = column();
        form.setPadding(px(16), 0, px(16), px(12));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        cityCard(form);
        lookCard(form);
        positionCard(form);

        TextView add = button("Add", ACCENT, 28);
        add.setTextSize(18);
        add.setOnClickListener(v -> addWidget());
        page.addView(add, margins(-1, px(54), 16, 8, 16, 12));

        setContentView(page);
        paint();
        if (Weather.hasCity(this) && !Weather.hasData(this)) {
            new Thread(() -> {
                Weather.refresh(this);
                runOnUiThread(this::paint);
            }).start();
        }
    }

    @Override protected void onPause() {
        super.onPause();
        NowBarWidget.refreshAll(this);
    }

    private void addWidget() {
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        boolean asked = m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(
                new ComponentName(this, NowBarWidget.class), null, null);
        if (!asked) Toast.makeText(this, R.string.add_by_hand, Toast.LENGTH_LONG).show();
    }

    // ---- preview ----

    /** A small mock lock screen at a real phone's dp size, shrunk to fit. */
    private View lockPreview() {
        FrameLayout frame = new FrameLayout(this);
        GradientDrawable edge = round(0xFF000000, 22);
        edge.setStroke(px(2), 0xFF3A3F4C);
        frame.setBackground(edge);
        frame.setClipToOutline(true);

        FrameLayout phone = new FrameLayout(this);
        GradientDrawable wall = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0xFFA98466, 0xFF8A7568, 0xFF4B4A5C});
        phone.setBackground(wall);
        phone.setPivotX(0);
        phone.setPivotY(0);
        float scale = 150f / PHONE_W;
        phone.setScaleX(scale);
        phone.setScaleY(scale);
        frame.addView(phone, new FrameLayout.LayoutParams(px(PHONE_W), px(PHONE_H)));

        TextView date = label("Sat, Dec 5", 22, WHITE);
        date.setGravity(Gravity.CENTER);
        phone.addView(date, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        ((FrameLayout.LayoutParams) date.getLayoutParams()).topMargin = px(120);
        TextClock clock = new TextClock(this);
        clock.setFormat24Hour("HH:mm");
        clock.setFormat12Hour("hh:mm");
        clock.setTextColor(WHITE);
        clock.setTextSize(96);
        clock.setTypeface(Typeface.DEFAULT_BOLD);
        clock.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        cp.topMargin = px(150);
        phone.addView(clock, cp);

        for (int side = 0; side < 2; side++) {
            View button = new View(this);
            button.setBackground(round(0x55FFFFFF, 25));
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(px(50), px(50),
                    Gravity.BOTTOM | (side == 0 ? Gravity.START : Gravity.END));
            bp.setMargins(px(24), 0, px(24), px(26));
            phone.addView(button, bp);
        }
        slot = new FrameLayout(this);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(px(SLOT_W), px(SLOT_H),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        sp.bottomMargin = px(8);
        phone.addView(slot, sp);
        return frame;
    }

    private void paint() {
        slot.removeAllViews();
        slot.addView(NowBarWidget.build(this, SLOT_W, SLOT_H).apply(getApplicationContext(), slot),
                new FrameLayout.LayoutParams(-1, -1));
    }

    // ---- options ----

    private void cityCard(LinearLayout form) {
        LinearLayout where = card(form, "City");
        EditText city = new EditText(this);
        city.setHint("Type a city, e.g. Damascus");
        city.setText(Prefs.of(this).getString(Weather.CITY, ""));
        city.setSingleLine(true);
        city.setTextColor(WHITE);
        city.setHintTextColor(MUTED);
        where.addView(city);
        TextView status = label(Weather.hasData(this) ? "Updated" : "No weather yet", 13, MUTED);
        TextView save = button("Save city and update", ACCENT, 14);
        save.setOnClickListener(v -> {
            String name = city.getText().toString().trim();
            if (name.isEmpty()) return;
            status.setText("Searching…");
            new Thread(() -> {
                String found = Weather.setCity(this, name);
                boolean ok = found != null && Weather.refresh(this);
                runOnUiThread(() -> {
                    status.setText(found == null ? "City not found or no internet"
                            : ok ? "Showing " + found
                            : "Saved " + found + ", but the weather could not load");
                    if (found != null) city.setText(found);
                    paint();
                    NowBarWidget.redraw(this);
                });
            }).start();
        });
        where.addView(save, margins(-1, px(46), 0, 8, 0, 4));
        where.addView(status);
        where.addView(label("Weather comes from Open-Meteo and needs internet. It refreshes about "
                + "every 30 minutes, and when you tap the bar.", 13, MUTED), margins(-1, -2, 0, 6, 0, 0));
    }

    private void lookCard(LinearLayout form) {
        LinearLayout look = card(form, "Look");
        look.addView(label("Temperature", 15, WHITE));
        look.addView(units(), margins(-1, px(44), 0, 6, 0, 0));
        slider(look, "Opacity", N.NOW_OPACITY, 0, 100, "%");
        look.addView(label("The color and icon follow the weather and the time of day.", 13, MUTED),
                margins(-1, -2, 0, 6, 0, 0));
    }

    private void positionCard(LinearLayout form) {
        LinearLayout pos = card(form, "Position and size");
        slider(pos, "Up", N.NOW_UP, 0, 150, " dp");
        slider(pos, "Down", N.NOW_DOWN, 0, 150, " dp");
        slider(pos, "Left", N.NOW_LEFT, 0, 150, " dp");
        slider(pos, "Right", N.NOW_RIGHT, 0, 150, " dp");
        slider(pos, "Thickness (top and bottom)", N.NOW_THICK, 28, 120, " dp");
        slider(pos, "Length (left and right)", N.NOW_LEN, 30, 100, "%");
        pos.addView(label("The bar moves inside its widget box and can't leave it. To move it "
                + "further, make the widget bigger. The preview above assumes a box of "
                + SLOT_W + " × " + SLOT_H + " dp, so your phone may differ.", 13, MUTED),
                margins(-1, -2, 0, 8, 0, 0));
    }

    private View units() {
        LinearLayout bar = new LinearLayout(this);
        bar.setBackground(round(CHIP, 14));
        bar.setPadding(px(4), px(4), px(4), px(4));
        String[] names = {"°C", "°F"};
        TextView[] items = new TextView[2];
        for (int i = 0; i < 2; i++) {
            final int value = i;
            TextView t = label(names[i], 15, WHITE);
            t.setGravity(Gravity.CENTER);
            t.setBackground(Prefs.get(this, N.NOW_UNIT) == i ? round(ACCENT, 11) : null);
            t.setOnClickListener(v -> {
                Prefs.set(this, N.NOW_UNIT, value);
                for (int k = 0; k < 2; k++) items[k].setBackground(k == value ? round(ACCENT, 11) : null);
                paint();
                NowBarWidget.redraw(this);
            });
            items[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        }
        return bar;
    }

    private void slider(LinearLayout card, String name, N key, int min, int max, String unit) {
        TextView value = label(name + "  " + Prefs.get(this, key) + unit, 15, WHITE);
        value.setPadding(0, px(10), 0, px(4));
        card.addView(value);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(Prefs.get(this, key) - min);
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(ACCENT));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                if (!user) return;
                Prefs.set(NowBarActivity.this, key, v + min);
                value.setText(name + "  " + (v + min) + unit);
                paint();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) { NowBarWidget.redraw(NowBarActivity.this); }
        });
        card.addView(bar);
    }

    // ---- building blocks ----

    private int px(float v) { return Math.round(v * dp); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams margins(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(px(l), px(t), px(r), px(b));
        return p;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(radius));
        return d;
    }

    private TextView label(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private TextView button(String s, int color, int radius) {
        TextView t = label(s, 14, WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(color, radius));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private LinearLayout card(LinearLayout parent, String heading) {
        LinearLayout card = column();
        card.setBackground(round(CARD, 20));
        card.setPadding(px(16), px(12), px(16), px(14));
        TextView h = label(heading, 13, MUTED);
        h.setPadding(0, 0, 0, px(8));
        card.addView(h);
        parent.addView(card, margins(-1, -2, 0, 10, 0, 0));
        return card;
    }
}
