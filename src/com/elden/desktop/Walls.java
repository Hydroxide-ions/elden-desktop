package com.elden.desktop;

import android.content.Context;

import java.util.Calendar;

/** Built-in theme wallpapers. Pairs have a dark and a light render; singles are used for both. */
final class Walls {

    static final int[] DARK = {
            R.drawable.wp_ios15_d, R.drawable.wp_ios16, R.drawable.wp_ios18_d,
            R.drawable.wp_ios26_d, R.drawable.wp_ios27_d, R.drawable.wp_rb1, R.drawable.wp_rb2, R.drawable.wp_duo_d
    };
    static final int[] LIGHT = {
            R.drawable.wp_ios15_l, R.drawable.wp_ios16, R.drawable.wp_ios18_l,
            R.drawable.wp_ios26_l, R.drawable.wp_ios27_l, R.drawable.wp_rb1, R.drawable.wp_rb2, R.drawable.wp_duo_l
    };
    static final String[] NAMES = {"iOS 15", "iOS 16", "iOS 18", "iOS 26", "iOS 27", "彩虹 1", "彩虹 2", "iPhone Duo"};

    private Walls() {
    }

    static int count() {
        return NAMES.length;
    }

    static int res(int index, boolean dark) {
        if (index < 0 || index >= NAMES.length) return dark ? R.drawable.wallpaper_dark : R.drawable.wallpaper;
        return dark ? DARK[index] : LIGHT[index];
    }

    /** Day key with a 04:00 cut-off, so the change happens at four in the morning. */
    private static int dayKey() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.HOUR_OF_DAY, -4);
        return cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100
                + cal.get(Calendar.DAY_OF_MONTH);
    }

    static void rotateIfNeeded(Context c) {
        if (!Prefs.wallDaily(c)) return;
        int day = dayKey();
        if (day == Prefs.wallDailyDay(c)) return;
        int n = count();
        int cur = Prefs.wallIndex(c);
        int next = cur;
        if (n > 1) {
            next = (int) (Math.random() * n);
            if (next == cur) next = (cur + 1) % n;
        }
        Prefs.setWallIndex(c, next);
        Prefs.setWallDailyDay(c, day);
    }
}
