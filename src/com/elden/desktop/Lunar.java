package com.elden.desktop;

import android.icu.util.ChineseCalendar;

import java.util.Date;

/** Chinese lunar date label (e.g. 丙午年冬月初十), computed by the platform ICU calendar. */
final class Lunar {

    private static final String[] STEM = {"甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"};
    private static final String[] BRANCH = {"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
    private static final String[] MONTH = {"正月", "二月", "三月", "四月", "五月", "六月",
            "七月", "八月", "九月", "十月", "冬月", "腊月"};
    private static final String[] DAY = {"初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
            "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
            "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"};

    private Lunar() {
    }

    /** @return e.g. "丙午年冬月初十", or "" when the platform calendar is unavailable. */
    static String label(Date date) {
        try {
            ChineseCalendar c = new ChineseCalendar();
            c.setTime(date);
            int m = c.get(ChineseCalendar.MONTH) + 1;
            int d = c.get(ChineseCalendar.DAY_OF_MONTH);
            boolean leap = c.get(ChineseCalendar.IS_LEAP_MONTH) != 0;
            int year = c.get(ChineseCalendar.EXTENDED_YEAR) - 2637;
            int idx = ((year - 4) % 60 + 60) % 60;
            if (m < 1 || m > 12 || d < 1 || d > 30) return "";
            return STEM[idx % 10] + BRANCH[idx % 12] + "年"
                    + (leap ? "闰" : "") + MONTH[m - 1] + DAY[d - 1];
        } catch (Throwable t) {
            return "";
        }
    }
}
