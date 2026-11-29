package com.elden.desktop;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.telephony.SmsManager;
import android.util.Log;

/** Sends the silent "ye" balance query to 10086 after a call ends. */
final class BalanceQuery {

    private static final String TAG = "EldenBill";
    static final String TARGET = "10086";
    static final String CMD = "ye";

    /** Do not hammer the operator: at most one query every 10 minutes. */
    private static final long MIN_GAP_MS = 90 * 1000L;

    private BalanceQuery() { }

    /** Called right after a call ends; waits a few seconds so the radio is free again. */
    static void afterCall(final Context c) {
        if (!Prefs.autoBill(c)) return;
        Prefs.setBillPending(c, true);
        final Context app = c.getApplicationContext();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                send(app, false);
            }
        }, 6000);
    }

    /** Caregiver pressed "立即查询" in the settings page. */
    static void markAfterCall(Context c) {
        Prefs.setBillPending(c, true);
    }

    static void manual(Context c) {
        send(c.getApplicationContext(), true);
    }

    private static void send(Context c, boolean force) {
        if (!force && !Prefs.autoBill(c)) return;
        long now = System.currentTimeMillis();
        if (!force && now - Prefs.lastBillSent(c) < MIN_GAP_MS) {
            Log.i(TAG, "skip: queried recently");
            return;
        }
        if (c.checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "no SEND_SMS permission");
            return;
        }
        try {
            SmsManager sm = SmsManager.getDefault();
            sm.sendTextMessage(TARGET, null, CMD, null, null);
            Prefs.setLastBillSent(c, now);
            Log.i(TAG, "query sent");
        } catch (Throwable t) {
            Log.w(TAG, "send failed", t);
        }
    }
}
