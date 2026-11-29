package com.elden.desktop;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Prefs {

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("elden", Context.MODE_PRIVATE);
    }

    /** While this timestamp is in the future the watchdog lets other apps stay on screen. */
    static void allowLeave(Context c, int minutes) {
        sp(c).edit().putLong("leaveUntil", System.currentTimeMillis() + minutes * 60000L).apply();
    }

    static void clearLeave(Context c) {
        sp(c).edit().remove("leaveUntil").apply();
    }

    static long leaveUntil(Context c) {
        return sp(c).getLong("leaveUntil", 0L);
    }

    static List<Contact> contacts(Context c) {
        List<Contact> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("contacts", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Contact(o.optString("n"), o.optString("p")));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    static boolean hasContacts(Context c) {
        return sp(c).contains("contacts");
    }

    static void setContacts(Context c, List<Contact> list) {
        JSONArray a = new JSONArray();
        for (Contact k : list) {
            JSONObject o = new JSONObject();
            try {
                o.put("n", k.name);
                o.put("p", k.number);
            } catch (Exception ignored) {
            }
            a.put(o);
        }
        sp(c).edit().putString("contacts", a.toString()).apply();
    }


    // ------------------------------------------------------------ appearance

    static int themeMode(Context c) {
        return sp(c).getInt("thememode", 0);
    }

    static void setThemeMode(Context c, int v) {
        sp(c).edit().putInt("thememode", v).apply();
    }

    static boolean autoSun(Context c) {
        return sp(c).getBoolean("autosun", false);
    }

    static void setAutoSun(Context c, boolean on) {
        sp(c).edit().putBoolean("autosun", on).apply();
    }

    static String wallCustom(Context c) {
        return sp(c).getString("walluri", "");
    }

    static void setWallCustom(Context c, String uri) {
        sp(c).edit().putString("walluri", uri == null ? "" : uri).apply();
    }

    /** 0 = off, 1 = stock, 2 = refined. */
    static int anim(Context c) {
        return sp(c).getInt("anim", 2);
    }

    static void setAnim(Context c, int v) {
        sp(c).edit().putInt("anim", v).apply();
    }

    static String dock(Context c, String[] defaults) {
        String raw = sp(c).getString("dock", "");
        String[] cur = raw.split("\\|", -1);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < defaults.length; i++) {
            if (i > 0) b.append('|');
            String v = (i < cur.length && !cur[i].isEmpty()) ? cur[i] : defaults[i];
            b.append(v);
        }
        return b.toString();
    }

    static void setDockSlot(Context c, String[] defaults, int slot, String pkg) {
        String[] cur = dock(c, defaults).split("\\|", -1);
        if (slot >= 0 && slot < cur.length) cur[slot] = pkg;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < cur.length; i++) {
            if (i > 0) b.append('|');
            b.append(cur[i]);
        }
        sp(c).edit().putString("dock", b.toString()).apply();
    }

    static boolean floatButton(Context c) {
        return sp(c).getBoolean("float", true);
    }

    static void setFloatButton(Context c, boolean on) {
        sp(c).edit().putBoolean("float", on).apply();
    }

    static boolean lockTask(Context c) {
        return sp(c).getBoolean("locktask", false);
    }

    static void setLockTask(Context c, boolean on) {
        sp(c).edit().putBoolean("locktask", on).apply();
    }

    static boolean darkWall(Context c) {
        return sp(c).getBoolean("darkwall", true);
    }

    static void setDarkWall(Context c, boolean on) {
        sp(c).edit().putBoolean("darkwall", on).apply();
    }

    /** Off for now: the "本次通话 -0.12 元" note is built but hidden. */
    static boolean billDelta(Context c) {
        return sp(c).getBoolean("billdelta", false);
    }

    static void setBillDelta(Context c, boolean on) {
        sp(c).edit().putBoolean("billdelta", on).apply();
    }

    /** Built-in theme wallpaper index, -1 means the stock one. */
    static int wallIndex(Context c) {
        return sp(c).getInt("wallidx", -1);
    }

    static void setWallIndex(Context c, int v) {
        sp(c).edit().putInt("wallidx", v).apply();
    }

    static boolean wallDaily(Context c) {
        return sp(c).getBoolean("walldaily", false);
    }

    static void setWallDaily(Context c, boolean on) {
        sp(c).edit().putBoolean("walldaily", on).apply();
    }

    static int wallDailyDay(Context c) {
        return sp(c).getInt("wallday", 0);
    }

    static void setWallDailyDay(Context c, int day) {
        sp(c).edit().putInt("wallday", day).apply();
    }

    /** Spoken feedback: quiet window defaults to 22:30 - 06:00. */
    static boolean quietEnabled(Context c) {
        return sp(c).getBoolean("quiet", true);
    }

    static void setQuietEnabled(Context c, boolean on) {
        sp(c).edit().putBoolean("quiet", on).apply();
    }

    static int quietStart(Context c) {
        return sp(c).getInt("quietFrom", 22 * 60 + 30);
    }

    static int quietEnd(Context c) {
        return sp(c).getInt("quietTo", 6 * 60);
    }

    static boolean muteSmsNotif(Context c) {
        return sp(c).getBoolean("mutemsg", true);
    }

    static void setMuteSmsNotif(Context c, boolean on) {
        sp(c).edit().putBoolean("mutemsg", on).apply();
    }

    static boolean autoBill(Context c) {
        return sp(c).getBoolean("autobill", true);
    }

    static void setAutoBill(Context c, boolean on) {
        sp(c).edit().putBoolean("autobill", on).apply();
    }

    static String billLine(Context c) {
        return sp(c).getString("billline", "");
    }

    static void setBillLine(Context c, String v) {
        sp(c).edit().putString("billline", v).apply();
    }

    static String billRaw(Context c) {
        return sp(c).getString("billraw", "");
    }

    static void setBillRaw(Context c, String v) {
        sp(c).edit().putString("billraw", v).apply();
    }

    /** Balance shown before the last query, used to work out what this call cost. */
    static double billPrev(Context c) {
        return Double.longBitsToDouble(sp(c).getLong("billprev", Double.doubleToLongBits(0d)));
    }

    static void setBillPrev(Context c, double v) {
        sp(c).edit().putLong("billprev", Double.doubleToLongBits(v)).apply();
    }

    /** "本次通话 -0.12 元" style note shown for ten seconds. */
    static String billNote(Context c) {
        return sp(c).getString("billnote", "");
    }

    static long billNoteTs(Context c) {
        return sp(c).getLong("billnotets", 0);
    }

    static boolean billNoteSeen(Context c) {
        return sp(c).getBoolean("billnoteseen", true);
    }

    static void setBillNoteSeen(Context c, boolean on) {
        sp(c).edit().putBoolean("billnoteseen", on).apply();
    }

    static void setBillNote(Context c, String note) {
        sp(c).edit().putString("billnote", note)
                .putLong("billnotets", System.currentTimeMillis())
                .putBoolean("billnoteseen", false).apply();
    }

    static void setBillNoteTs(Context c, long v) {
        sp(c).edit().putLong("billnotets", v).apply();
    }

    static boolean billPending(Context c) {
        return sp(c).getBoolean("billpending", false);
    }

    static void setBillPending(Context c, boolean on) {
        sp(c).edit().putBoolean("billpending", on).apply();
    }

    static long billTs(Context c) {
        return sp(c).getLong("billts", 0);
    }

    static void setBillTs(Context c, long v) {
        sp(c).edit().putLong("billts", v).apply();
    }

    static long lastBillSent(Context c) {
        return sp(c).getLong("billsent", 0);
    }

    static void setLastBillSent(Context c, long v) {
        sp(c).edit().putLong("billsent", v).apply();
    }

    static boolean screenHangup(Context c) {
        return sp(c).getBoolean("screenhangup", true);
    }

    static void setScreenHangup(Context c, boolean on) {
        sp(c).edit().putBoolean("screenhangup", on).apply();
    }

    static boolean silenceHangup(Context c) {
        return sp(c).getBoolean("silence", true);
    }

    static void setSilenceHangup(Context c, boolean on) {
        sp(c).edit().putBoolean("silence", on).apply();
    }

    static int maxCallMinutes(Context c) {
        return sp(c).getInt("maxcall", 0);
    }

    static void setMaxCallMinutes(Context c, int v) {
        sp(c).edit().putInt("maxcall", v).apply();
    }

    static int silenceSeconds(Context c) {
        return sp(c).getInt("silencesec", 30);
    }

    static void setSilenceSeconds(Context c, int v) {
        sp(c).edit().putInt("silencesec", v).apply();
    }

    static String weatherCache(Context c) {
        return sp(c).getString("weather", "");
    }

    static void setWeatherCache(Context c, String v) {
        sp(c).edit().putString("weather", v).apply();
    }
}
