package com.elden.desktop;

import android.content.Context;
import android.provider.Settings;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;

/** Animation policy: off, stock, or the refined (Apple-ish) set. */
final class Anim {

    static final int OFF = 0;
    static final int STOCK = 1;
    static final int FINE = 2;

    static final Interpolator DECEL = new DecelerateInterpolator(1.6f);
    static final Interpolator ACCEL = new android.view.animation.AccelerateInterpolator(1.4f);

    private Anim() {
    }

    static int style(Context c) {
        if (systemScale(c) == 0f) return OFF;
        int v = Prefs.anim(c);
        return (v < 0 || v > 2) ? FINE : v;
    }

    static boolean fine(Context c) {
        return style(c) == FINE;
    }

    static boolean off(Context c) {
        return style(c) == OFF;
    }

    static long dur(Context c, long base) {
        return off(c) ? 0 : base;
    }

    /** Honours the system "remove animations" accessibility switch. */
    static float systemScale(Context c) {
        try {
            return Settings.Global.getFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        } catch (Throwable t) {
            return 1f;
        }
    }
}
