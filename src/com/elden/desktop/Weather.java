package com.elden.desktop;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/** Weather for Hanzhong Hantai, plain text only. */
final class Weather {

    private static final String CITY_URL = "http://t.weather.itboy.net/api/weather/city/101110801";
    private static final long TTL = 30 * 60 * 1000L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    interface Cb {
        void onWeather(String line1, String line2);
    }

    static final class Info {
        final String line1;
        final String line2;
        final long time;

        Info(String a, String b, long t) {
            line1 = a;
            line2 = b;
            time = t;
        }
    }

    static Info cached(android.content.Context c) {
        String raw = Prefs.weatherCache(c);
        if (raw == null || raw.isEmpty()) return null;
        String[] p = raw.split("\u0001", -1);
        if (p.length < 3) return null;
        try {
            return new Info(p[0], p[1], Long.parseLong(p[2]));
        } catch (Exception e) {
            return null;
        }
    }

    static void refresh(android.content.Context c, final Cb cb) {
        final android.content.Context app = c.getApplicationContext();
        final Info cache = cached(app);
        if (cache != null && cb != null) cb.onWeather(cache.line1, cache.line2);
        if (cache != null && System.currentTimeMillis() - cache.time < TTL) return;

        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection conn = null;
                try {
                    URL url = new URL(CITY_URL);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(5000);
                    conn.setReadTimeout(5000);
                    conn.setRequestMethod("GET");
                    InputStream in = conn.getInputStream();
                    BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                    r.close();
                    final Info info = parse(sb.toString());
                    if (info == null) return;
                    Prefs.setWeatherCache(app, info.line1 + "\u0001" + info.line2 + "\u0001" + info.time);
                    if (cb != null) MAIN.post(new Runnable() {
                        @Override public void run() {
                            cb.onWeather(info.line1, info.line2);
                        }
                    });
                } catch (Throwable ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }, "weather").start();
    }

    private static Info parse(String body) {
        try {
            JSONObject root = new JSONObject(body);
            JSONObject data = root.optJSONObject("data");
            if (data == null) return null;
            String wendu = data.optString("wendu", "");
            String quality = data.optString("quality", "");
            JSONArray fc = data.optJSONArray("forecast");
            String type = "";
            String high = "";
            String low = "";
            if (fc != null && fc.length() > 0) {
                JSONObject today = fc.optJSONObject(0);
                if (today != null) {
                    type = today.optString("type", "");
                    high = degree(today.optString("high", ""));
                    low = degree(today.optString("low", ""));
                }
            }
            int t = 0;
            try {
                t = Math.round(Float.parseFloat(wendu));
            } catch (Exception ignored) {
            }
            String line1 = "汉中 · 汉台   " + t + "°   " + type;
            String line2 = low.isEmpty() && high.isEmpty()
                    ? "空气" + quality
                    : "今日 " + low + "~" + high + "  空气" + quality;
            return new Info(line1, line2, System.currentTimeMillis());
        } catch (Throwable t) {
            return null;
        }
    }

    private static String degree(String raw) {
        String d = raw.replaceAll("[^0-9]", "");
        return d.isEmpty() ? "--" : d + "°";
    }
}
