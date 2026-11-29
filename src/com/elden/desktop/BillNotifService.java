package com.elden.desktop;

import android.app.Notification;
import android.content.pm.PackageManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Cancels the "new message from 10086" notification that pops up right after every automatic bill
 * query, so the elder never sees a stray notification. Requires notification access, which the
 * owner enables once from our settings page.
 */
public class BillNotifService extends NotificationListenerService {

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            if (sbn == null) return;
            if (!Prefs.muteSmsNotif(this)) return;
            String pkg = sbn.getPackageName();
            if (pkg == null || pkg.equals(getPackageName())) return;
            if (!looksLikeBill(sbn.getNotification())) return;
            android.util.Log.i("EldenNotif", "cancelling bill notification from " + pkg);
            cancelNotification(sbn.getKey());
        } catch (Throwable ignored) {
        }
    }

    private boolean isSmsApp(String pkg) {
        try {
            String def = android.provider.Telephony.Sms.getDefaultSmsPackage(this);
            if (pkg.equals(def)) return true;
        } catch (Throwable ignored) {
        }
        return pkg.contains("messaging") || pkg.contains("sms") || pkg.contains("mms");
    }

    private boolean looksLikeBill(Notification n) {
        if (n == null) return false;
        try {
            if (n.extras == null) return false;
            CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
            CharSequence big = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
            String all = "" + title + text + big;
            return all.contains("10086") || all.contains("余额") || all.contains("结余")
                    || all.contains("话费");
        } catch (Throwable t) {
            return false;
        }
    }
}
