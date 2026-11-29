package com.elden.desktop;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;

final class Kiosk {

    static ComponentName admin(Context c) {
        return new ComponentName(c, AdminReceiver.class);
    }

    static boolean isOwner(Context c) {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
            return dpm != null && dpm.isDeviceOwnerApp(c.getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    static String settingsPackage(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_SETTINGS);
            ResolveInfo ri = c.getPackageManager().resolveActivity(i, 0);
            if (ri != null && ri.activityInfo != null) return ri.activityInfo.packageName;
        } catch (Throwable ignored) {
        }
        return "com.android.settings";
    }

    /** Makes our desktop the persistent HOME for this device (needs device owner). */
    static void enforceHome(Context c) {
        if (!isOwner(c)) return;
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
            android.content.IntentFilter filter = new android.content.IntentFilter(Intent.ACTION_MAIN);
            filter.addCategory(Intent.CATEGORY_HOME);
            filter.addCategory(Intent.CATEGORY_DEFAULT);
            ComponentName me = new ComponentName(c, HomeActivity.class);
            dpm.addPersistentPreferredActivity(admin(c), filter, me);
            android.util.Log.i("EldenKiosk", "home enforced -> " + me);
        } catch (Throwable t) {
            android.util.Log.w("EldenKiosk", "enforceHome failed", t);
        }
    }

    private static java.lang.ref.WeakReference<Activity> lockOwner =
            new java.lang.ref.WeakReference<>(null);

    static String lastError = "";

    static void apply(Activity a) {
        lastError = "";
        if (!isOwner(a) || !Prefs.lockTask(a)) return;
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) a.getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName admin = admin(a);
            String self = a.getPackageName();
            String settingsPkg = settingsPackage(a);
            java.util.List<String> list = new java.util.ArrayList<>();
            list.add(self);
            list.add(settingsPkg);
            list.add("com.ss.android.article.news");
            list.add("com.greenpoint.android.mc10086.activity");
            // every app the elder can reach from the app list
            try {
                Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                for (ResolveInfo ri : a.getPackageManager().queryIntentActivities(main, 0)) {
                    if (ri.activityInfo == null) continue;
                    String p = ri.activityInfo.packageName;
                    if (!list.contains(p)) list.add(p);
                }
            } catch (Throwable ignored) {
            }
            String[] pkgs = list.toArray(new String[0]);
            android.util.Log.i("EldenKiosk", "apply owner=" + isOwner(a) + " pref=" + Prefs.lockTask(a));
            dpm.setLockTaskPackages(admin, pkgs);
            android.util.Log.i("EldenKiosk", "packages set");
            int features = DevicePolicyManager.LOCK_TASK_FEATURE_HOME
                    | DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO
                    | DevicePolicyManager.LOCK_TASK_FEATURE_KEYGUARD;
            dpm.setLockTaskFeatures(admin, features);
            android.util.Log.i("EldenKiosk", "features set " + features);
            a.startLockTask();
            lockOwner = new java.lang.ref.WeakReference<>(a);
            android.util.Log.i("EldenKiosk", "startLockTask called, state=" + a.getSystemService(android.app.ActivityManager.class).getLockTaskModeState());
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            android.util.Log.e("EldenKiosk", "apply failed", t);
        }
    }

    /** Leaves lock task while one of our activities is in the foreground and the
     *  user wanders into another app, so the system navigation buttons come back. */
    static void park(Activity fallback) {
        if (!isLocked(fallback)) return;
        stop(fallback);
    }

    /** Stops lock task from the activity that started it (Android requires that one). */
    private static void stop(Activity fallback) {
        Activity owner = lockOwner.get();
        Activity target = owner != null ? owner : fallback;
        try {
            target.stopLockTask();
            android.util.Log.i("EldenKiosk", "stopLockTask on " + target.getClass().getSimpleName()
                    + " -> " + target.getSystemService(android.app.ActivityManager.class).getLockTaskModeState());
        } catch (Throwable t) {
            android.util.Log.w("EldenKiosk", "stopLockTask failed on " + target.getClass().getSimpleName(), t);
        }
    }

    static void release(Activity a) {
        Prefs.setLockTask(a, false);
        if (isLocked(a)) stop(a);
    }

    static boolean isLocked(Context c) {
        try {
            return c.getSystemService(android.app.ActivityManager.class).getLockTaskModeState()
                    != android.app.ActivityManager.LOCK_TASK_MODE_NONE;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean isLocked(Activity a) {
        try {
            return a.getSystemService(android.app.ActivityManager.class).getLockTaskModeState()
                    != android.app.ActivityManager.LOCK_TASK_MODE_NONE;
        } catch (Throwable t) {
            return false;
        }
    }
}
