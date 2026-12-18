package com.elden.desktop;

import android.content.Context;
import android.content.res.Configuration;
import android.widget.TextView;

import java.util.Calendar;

/** Resolved appearance for the whole app: light or dark, plus the colours that go with it. */
final class Theme {

    static final int FOLLOW_SYSTEM = 0;
    static final int LIGHT = 1;
    static final int DARK = 2;

    static boolean dark;

    private Theme() {
    }

    static void resolve(Context c) {
        int mode = Prefs.themeMode(c);
        if (Prefs.autoSun(c)) {
            dark = !Sun.isDaytime();
            return;
        }
        if (mode == LIGHT) {
            dark = false;
        } else if (mode == DARK) {
            dark = true;
        } else {
            int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            dark = night == Configuration.UI_MODE_NIGHT_YES;
        }
    }

    /** Text that sits straight on the wallpaper: always white. */
    static int ink() {
        return 0xFFFFFFFF;
    }

    /** Secondary text on the wallpaper. */
    static int inkSoft() {
        return 0xD9FFFFFF;
    }

    /** Text on the solid content pages (settings / app list / picker / detail). */
    static int pageInk() {
        return 0xFFFFFFFF;
    }

    static int pageInkSoft() {
        return 0xCCFFFFFF;
    }

    /** Text that sits on a translucent white panel: always dark. */
    static int panelInk() {
        return 0xFFFFFFFF;
    }

    /** Secondary text on a panel. */
    static int panelInkSoft() {
        return 0xCCFFFFFF;
    }

    /** Contact cards flip to white text in dark mode. */
    static int cardInk() {
        return 0xFFFFFFFF;
    }

    static int cardInkSoft() {
        return 0xCCFFFFFF;
    }

    /** Cards / dock: translucent white. */
    static int glassTint() {
        return dark ? 0x40FFFFFF : 0x40000000;
    }

    /** Bigger surfaces (dialer sheet, detail sheet, buttons): a bit more opaque. */
    static int glassTintStrong() {
        return dark ? 0x73FFFFFF : 0x59000000;
    }

    static int glassBorder() {
        return dark ? 0x33FFFFFF : 0x33FFFFFF;
    }

    /** Solid fallback if the blurred bitmap cannot be built. */
    static int cardFallback() {
        return dark ? 0x2E000000 : 0x40000000;
    }

    /** Avatar circle tint: the light theme needs a bit more body behind white initials. */
    static int avatarTint() {
        return dark ? 0x26FFFFFF : 0x33000000;
    }

    /** Text shadow colour: heavier in light mode only; dark mode is left exactly as designed. */
    static int shadow(int base) {
        if (dark) return base;
        int a = (base >>> 24) & 0xFF;
        int na = a + Math.round((255 - a) * 0.45f);
        return (na << 24) | (base & 0x00FFFFFF);
    }

    /** Shadow radius in pixels. Light mode gets a tighter, crisper halo so white text stays readable. */
    static float shadowRadius(Context c, float dp) {
        float den = c.getResources().getDisplayMetrics().density;
        return den * (dark ? dp : Math.max(1.2f, dp * 0.42f));
    }

    /** Applies a shadow and pads the view by the blur radius so the shadow is not clipped. */
    static void setShadow(TextView tv, float radiusDp, float dyDp, int base) {
        float r = shadowRadius(tv.getContext(), radiusDp);
        float d = shadowDy(tv.getContext(), dyDp);
        tv.setShadowLayer(r, 0, d, shadow(base));
        if (dark) return;
        int pad = (int) Math.ceil(r);
        tv.setPadding(tv.getPaddingLeft() + pad, tv.getPaddingTop() + pad,
                tv.getPaddingRight() + pad, tv.getPaddingBottom() + pad);
    }

    /** Shadow vertical offset in pixels. */
    static float shadowDy(Context c, float dp) {
        float den = c.getResources().getDisplayMetrics().density;
        return den * (dark ? dp : Math.max(0.8f, dp * 1.25f));
    }

    /** Surface behind the round back button: light mode darkens it so the white arrow is legible. */
    static int backTint() {
        return dark ? 0x73FFFFFF : 0x33000000;
    }

    /** Light mode only: a soft shadow for text that has no dark panel behind it. */
    static void lightShadow(TextView tv, float radiusDp, float dyDp, int base) {
        if (dark) return;
        setShadow(tv, radiusDp, dyDp, base);
    }

    /** Light mode only: a soft shadow under page titles that sit on the translucent panel. */
    static void titleShadow(TextView tv) {
        if (dark) return;
        setShadow(tv, 9, 1, 0x66000000);
    }

    /** Scrim drawn over the wallpaper so text always has contrast. */
    static int wallScrim() {
        return dark ? 0x66000000 : 0x14FFFFFF;
    }

    static int pageBg() {
        return dark ? 0xFF0E1A17 : 0xFFF1F5F3;
    }

    static int avatarBg() {
        return dark ? 0x2EFFFFFF : 0x33000000;
    }

    static int avatarInk() {
        return dark ? 0xF2FFFFFF : 0xFF3D4B45;
    }

    static int statusBarIcons() {
        // appearance mask handling is done by the callers; this only says light or dark icons
        return dark ? 0 : 1;
    }

    // ---------------------------------------------------------------- sunrise

    /** Sunrise/sunset for Hanzhong, computed locally so it never needs the network. */
    static final class Sun {
        private static final double LAT = 33.07;
        private static final double LON = 107.02;

        static boolean isDaytime() {
            Calendar c = Calendar.getInstance();
            double[] sr = times(c);
            int minutes = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
            return minutes >= sr[0] && minutes < sr[1];
        }

        /** {sunriseMinute, sunsetMinute} local time. */
        static double[] times(Calendar c) {
            int day = c.get(Calendar.DAY_OF_YEAR);
            double decl = -23.44 * Math.cos(Math.toRadians(360.0 / 365.0 * (day + 10)));
            double latRad = Math.toRadians(LAT);
            double cosH = -Math.tan(latRad) * Math.tan(Math.toRadians(decl));
            if (cosH > 1) return new double[]{480, 1080};
            if (cosH < -1) return new double[]{0, 1440};
            double hourAngle = Math.toDegrees(Math.acos(cosH));
            double solarNoon = 12.0 - LON / 15.0 + 8.0; // device is UTC+8
            double rise = solarNoon - hourAngle / 15.0;
            double set = solarNoon + hourAngle / 15.0;
            return new double[]{rise * 60, set * 60};
        }
    }
}
