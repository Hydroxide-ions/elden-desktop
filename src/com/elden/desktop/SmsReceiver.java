package com.elden.desktop;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.util.Log;

/** Watches the balance reply from 10086 and stores it for the home screen. */
public class SmsReceiver extends BroadcastReceiver {

    private static final String TAG = "EldenSms";

    @Override
    public void onReceive(Context c, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;
        try {
            SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
            if (parts == null || parts.length == 0) return;
            StringBuilder body = new StringBuilder();
            String addr = "";
            for (SmsMessage m : parts) {
                if (m == null) continue;
                if (addr.isEmpty() && m.getOriginatingAddress() != null) addr = m.getOriginatingAddress();
                String b = m.getMessageBody();
                if (b != null) body.append(b);
            }
            String digits = addr == null ? "" : addr.replaceAll("[^0-9]", "");
            if (!digits.endsWith("10086")) return;

            String text = body.toString();
            String line = Bill.parse(text);
            if (line == null) {
                Log.i(TAG, "10086 sms without numbers, ignored");
                return;
            }
            double now = Bill.balance(text);
            android.util.Log.i(TAG, "balance=" + now + " pending=" + Prefs.billPending(c)
                    + " prev=" + Prefs.billPrev(c));
            if (Prefs.billPending(c) && now > 0) {
                double prev = Prefs.billPrev(c);
                if (prev > 0.001 && now < prev) {
                    double diff = prev - now;
                    Prefs.setBillNote(c, String.format(java.util.Locale.CHINA,
                            "本次通话 -%.2f 元", diff));
                } else {
                    Prefs.setBillNote(c, "本次通话无扣费");
                }
                Prefs.setBillPending(c, false);
                android.util.Log.i(TAG, "note=" + Prefs.billNote(c));
            }
            if (now > 0) Prefs.setBillPrev(c, now);
            announceThreshold(c, now);
            Prefs.setBillLine(c, line);
            Prefs.setBillRaw(c, text);
            Prefs.setBillTs(c, System.currentTimeMillis());
            App.notifyBill();
            Log.i(TAG, "bill updated: " + line);
        } catch (Throwable t) {
            Log.w(TAG, "bad sms", t);
        }
    }

    /** Speak once whenever the balance drops past a round ten (90, 80, ... 10). */
    private static void announceThreshold(Context c, double now) {
        try {
            if (now <= 0) return;
            double prev = Prefs.billPrev(c);
            int bandNow = (int) Math.floor(now / 10.0);
            int bandPrev = prev > 0 ? (int) Math.floor(prev / 10.0) : bandNow + 1;
            if (bandNow >= 1 && bandNow < bandPrev) {
                Say.say(c, "本月话费还剩" + (bandNow * 10) + "元");
            }
        } catch (Throwable ignored) {
        }
    }
}
