package com.example.appwheel;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Weather from Open-Meteo (free, no key). The last answer is kept so the widget never blanks. */
final class Weather {
    static final String CITY = "wx_city", LAT = "wx_lat", LON = "wx_lon", TEMP = "wx_temp",
            HIGH = "wx_high", LOW = "wx_low", CODE = "wx_code", DAY = "wx_day", TIME = "wx_time";

    private static String get(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
            StringBuilder sb = new StringBuilder();
            for (String line; (line = in.readLine()) != null; ) sb.append(line);
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    /** Finds a city by name and remembers it. Returns its display name, or null. */
    static String setCity(Context c, String name) {
        try {
            JSONObject root = new JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=en&name="
                    + URLEncoder.encode(name.trim(), "UTF-8")));
            JSONArray results = root.optJSONArray("results");
            if (results == null || results.length() == 0) return null;
            JSONObject r = results.getJSONObject(0);
            String shown = r.getString("name");
            Prefs.of(c).edit().putString(CITY, shown)
                    .putString(LAT, String.valueOf(r.getDouble("latitude")))
                    .putString(LON, String.valueOf(r.getDouble("longitude")))
                    .remove(TIME).apply();
            return shown;
        } catch (Exception e) {
            return null;
        }
    }

    static boolean hasCity(Context c) { return Prefs.of(c).getString(LAT, null) != null; }

    /** Downloads the current weather. Call off the main thread. */
    static boolean refresh(Context c) {
        SharedPreferences p = Prefs.of(c);
        String lat = p.getString(LAT, null), lon = p.getString(LON, null);
        if (lat == null || lon == null) return false;
        try {
            JSONObject root = new JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude="
                    + lat + "&longitude=" + lon + "&timezone=auto&forecast_days=1"
                    + "&current=temperature_2m,weather_code,is_day"
                    + "&daily=temperature_2m_max,temperature_2m_min"));
            JSONObject now = root.getJSONObject("current");
            JSONObject day = root.getJSONObject("daily");
            p.edit().putFloat(TEMP, (float) now.getDouble("temperature_2m"))
                    .putInt(CODE, now.getInt("weather_code"))
                    .putInt(DAY, now.getInt("is_day"))
                    .putFloat(HIGH, (float) day.getJSONArray("temperature_2m_max").getDouble(0))
                    .putFloat(LOW, (float) day.getJSONArray("temperature_2m_min").getDouble(0))
                    .putLong(TIME, System.currentTimeMillis()).apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static boolean hasData(Context c) { return Prefs.of(c).contains(TIME); }

    private static String degrees(Context c, float celsius) {
        boolean f = Prefs.get(c, Prefs.N.NOW_UNIT) == 1;
        return Math.round(f ? celsius * 9 / 5 + 32 : celsius) + "°";
    }

    static String title(Context c) {
        SharedPreferences p = Prefs.of(c);
        return degrees(c, p.getFloat(TEMP, 0)) + "  " + condition(p.getInt(CODE, 0));
    }

    static String subtitle(Context c) {
        SharedPreferences p = Prefs.of(c);
        return String.format(Locale.US, "%s · H %s  L %s", p.getString(CITY, ""),
                degrees(c, p.getFloat(HIGH, 0)), degrees(c, p.getFloat(LOW, 0)));
    }

    static String condition(int code) {
        if (code == 0) return "Clear";
        if (code == 1) return "Mostly clear";
        if (code == 2) return "Partly cloudy";
        if (code == 3) return "Cloudy";
        if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 57) return "Drizzle";
        if (code >= 61 && code <= 67) return "Rain";
        if (code >= 71 && code <= 77) return "Snow";
        if (code >= 80 && code <= 82) return "Showers";
        if (code == 85 || code == 86) return "Snow showers";
        if (code >= 95) return "Thunderstorm";
        return "Weather";
    }

    /** Which gradient and icon to use: {background drawable, icon drawable}. */
    static int[] look(int code, boolean day) {
        if (code == 0 || code == 1) {
            return new int[] {day ? R.drawable.wx_clear_day : R.drawable.wx_clear_night,
                    day ? R.drawable.wx_ic_sun : R.drawable.wx_ic_moon};
        }
        if (code == 2) {
            return new int[] {day ? R.drawable.wx_partly_day : R.drawable.wx_partly_night,
                    R.drawable.wx_ic_partly};
        }
        if (code == 3) return new int[] {R.drawable.wx_cloudy, R.drawable.wx_ic_cloud};
        if (code == 45 || code == 48) return new int[] {R.drawable.wx_fog, R.drawable.wx_ic_fog};
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            return new int[] {R.drawable.wx_snow, R.drawable.wx_ic_snow};
        }
        if (code >= 95) return new int[] {R.drawable.wx_storm, R.drawable.wx_ic_storm};
        return new int[] {R.drawable.wx_rain, R.drawable.wx_ic_rain};
    }
}
