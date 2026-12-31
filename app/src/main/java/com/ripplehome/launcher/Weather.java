package com.ripplehome.launcher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Current conditions from Open-Meteo, which needs no account or key. */
final class Weather {
    static final int CLEAR = 0, PARTLY = 1, CLOUDY = 2, FOG = 3, RAIN = 4, SNOW = 5, STORM = 6;
    /** Older readings are hidden rather than shown as if they were current. */
    static final long STALE_MS = 3 * 3600000L, FRESH_MS = 30 * 60000L;

    final double celsius;
    final int code;
    final boolean day;
    final long at;

    Weather(double celsius, int code, boolean day, long at) {
        this.celsius = celsius;
        this.code = code;
        this.day = day;
        this.at = at;
    }

    String save() { return celsius + "|" + code + "|" + day + "|" + at; }

    /** Null when there is no saved reading. */
    static Weather load(String saved) {
        String[] p = saved.split("\\|");
        if (p.length != 4) return null;
        try {
            return new Weather(Double.parseDouble(p[0]), Integer.parseInt(p[1]), p[2].equals("true"), Long.parseLong(p[3]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    boolean youngerThan(long ms, long now) { return at <= now && now - at < ms; }

    String degrees(boolean fahrenheit) {
        return Math.round(fahrenheit ? celsius * 9 / 5 + 32 : celsius) + "\u00B0";
    }

    /** Groups the WMO weather codes into the icons drawn here. */
    int kind() {
        if (code <= 1) return CLEAR;
        if (code == 2) return PARTLY;
        if (code == 3) return CLOUDY;
        if (code == 45 || code == 48) return FOG;
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return SNOW;
        if (code >= 95) return STORM;
        return RAIN;
    }

    // ---- Network: slow, call off the main thread ----

    /** Coordinates are rounded to about 10 km, which is plenty for weather. */
    static String forecastUrl(double lat, double lon) {
        return String.format(Locale.ROOT, "https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f"
                + "&current=temperature_2m,weather_code,is_day", lat, lon);
    }

    static Weather fetch(double lat, double lon) throws IOException, JSONException {
        return parse(get(forecastUrl(lat, lon)), System.currentTimeMillis());
    }

    static Weather parse(String json, long now) throws JSONException {
        JSONObject c = new JSONObject(json).getJSONObject("current");
        return new Weather(c.getDouble("temperature_2m"), c.getInt("weather_code"), c.getInt("is_day") == 1, now);
    }

    /** Accepts "Paris" or "Paris, Texas". Returns latitude, longitude and full name, or null. */
    static String[] findCity(String typed) throws IOException, JSONException {
        String name = typed.split(",")[0].trim();
        if (name.length() == 0) return null;
        return pickCity(get("https://geocoding-api.open-meteo.com/v1/search?count=20&language=en&name="
                + URLEncoder.encode(name, "UTF-8")), typed);
    }

    static String[] pickCity(String json, String typed) throws JSONException {
        JSONArray found = new JSONObject(json).optJSONArray("results");
        if (found == null) return null;
        int comma = typed.indexOf(',');
        String region = comma < 0 ? "" : typed.substring(comma + 1).trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < found.length(); i++) {
            JSONObject o = found.getJSONObject(i);
            String state = o.optString("admin1"), country = o.optString("country");
            boolean match = state.toLowerCase(Locale.ROOT).startsWith(region)
                    || country.toLowerCase(Locale.ROOT).startsWith(region)
                    || o.optString("country_code").toLowerCase(Locale.ROOT).equals(region);
            if (!match) continue;
            String full = o.optString("name") + (state.length() > 0 ? ", " + state : country.length() > 0 ? ", " + country : "");
            return new String[] {"" + o.getDouble("latitude"), "" + o.getDouble("longitude"), full};
        }
        return null;
    }

    private static String get(String address) throws IOException {
        HttpURLConnection http = (HttpURLConnection) new URL(address).openConnection();
        http.setConnectTimeout(10000);
        http.setReadTimeout(10000);
        try {
            if (http.getResponseCode() != 200) throw new IOException("HTTP " + http.getResponseCode());
            InputStream in = http.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return out.toString("UTF-8");
        } finally {
            http.disconnect();
        }
    }

    // ---- Icon ----

    /** Draws the conditions centred on x, y, about one size wide. */
    void draw(Canvas c, Paint p, float x, float y, float size, int ink, boolean lightTheme, int alpha) {
        float u = size / 20;
        int kind = kind();
        int sun = lightTheme ? 0xFFCF7F00 : 0xFFFFCB52, moon = lightTheme ? 0xFF55698C : 0xFFE9E4C9;
        int drops = lightTheme ? 0xFF1F6FB0 : 0xFF8CCBFF;
        p.setStyle(Paint.Style.FILL);
        if (kind == CLEAR || kind == PARTLY) {
            float cx = kind == CLEAR ? x : x + 3.5f * u, cy = kind == CLEAR ? y : y - 3.5f * u, r = (kind == CLEAR ? 5 : 4) * u;
            color(p, day ? sun : moon, alpha);
            if (day) {
                c.drawCircle(cx, cy, r, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.7f * u);
                for (int i = 0; i < 8; i++) {
                    float dx = (float) Math.cos(i * Math.PI / 4), dy = (float) Math.sin(i * Math.PI / 4);
                    c.drawLine(cx + dx * r * 1.45f, cy + dy * r * 1.45f, cx + dx * r * 1.9f, cy + dy * r * 1.9f, p);
                }
                p.setStyle(Paint.Style.FILL);
            } else {
                c.drawPath(crescent(cx, cy, r * 1.45f), p);
            }
            if (kind == CLEAR) return;
        }
        float cy = kind == PARTLY ? y + 2.5f * u : kind == CLOUDY ? y : y - 2.5f * u;
        color(p, ink, alpha);
        RectF r = new RectF();
        r.set(x - 9 * u, cy - 0.5f * u, x + 9 * u, cy + 5.5f * u);
        c.drawRoundRect(r, 3 * u, 3 * u, p);
        c.drawCircle(x - 3 * u, cy - 0.5f * u, 4 * u, p);
        c.drawCircle(x + 2.8f * u, cy - 1.5f * u, 5 * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f * u);
        float top = cy + 7.5f * u;
        if (kind == RAIN || kind == STORM) {
            color(p, drops, alpha);
            for (int i = -1; i <= 1; i++) {
                if (kind == STORM && i == 0) continue;
                c.drawLine(x + (5 * i + 1) * u, top, x + (5 * i - 0.8f) * u, top + 4 * u, p);
            }
            if (kind == STORM) {
                color(p, sun, alpha);
                c.drawLine(x + 1.6f * u, top - 1 * u, x - 1.2f * u, top + 2 * u, p);
                c.drawLine(x - 1.2f * u, top + 2 * u, x + 1.4f * u, top + 2 * u, p);
                c.drawLine(x + 1.4f * u, top + 2 * u, x - 1 * u, top + 5 * u, p);
            }
        } else if (kind == FOG) {
            c.drawLine(x - 7 * u, top, x + 7 * u, top, p);
            c.drawLine(x - 4.5f * u, top + 3.4f * u, x + 4.5f * u, top + 3.4f * u, p);
        }
        p.setStyle(Paint.Style.FILL);
        if (kind == SNOW) {
            for (int i = -1; i <= 1; i++) c.drawCircle(x + 5 * i * u, top + (i == 0 ? 3 : 1) * u, 1.4f * u, p);
        }
    }

    /** A disc with a second, offset disc cut out of its upper right. */
    private static Path crescent(float x, float y, float r) {
        double q = r * 0.86, ox = r * 0.5, oy = -r * 0.34, gap = Math.hypot(ox, oy), toward = Math.atan2(oy, ox);
        double outer = Math.acos((gap * gap + r * r - q * q) / (2 * gap * r));
        double inner = Math.acos((gap * gap + q * q - r * r) / (2 * gap * q));
        Path m = new Path();
        for (int i = 0; i <= 30; i++) {
            double a = toward + outer + (2 * Math.PI - 2 * outer) * i / 30;
            float px = x + (float) (Math.cos(a) * r), py = y + (float) (Math.sin(a) * r);
            if (i == 0) m.moveTo(px, py); else m.lineTo(px, py);
        }
        for (int i = 0; i <= 30; i++) {
            double a = toward + Math.PI + inner - 2 * inner * i / 30;
            m.lineTo(x + (float) (ox + Math.cos(a) * q), y + (float) (oy + Math.sin(a) * q));
        }
        m.close();
        return m;
    }

    private static void color(Paint p, int color, int alpha) {
        p.setColor(color);
        p.setAlpha(alpha);
    }
}
