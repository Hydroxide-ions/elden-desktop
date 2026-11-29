package com.elden.desktop;

import android.telecom.Call;

final class CallBus {

    private static Call call;
    private static long since;

    static void set(Call c) {
        call = c;
        since = System.currentTimeMillis();
    }

    static Call get() {
        return call;
    }

    static long since() {
        return since;
    }

    static void clear() {
        call = null;
        since = 0;
    }
}
