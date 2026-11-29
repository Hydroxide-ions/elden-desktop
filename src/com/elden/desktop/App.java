package com.elden.desktop;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/** Application shell: tracks whether any of our activities is visible. */
public class App extends Application {

    private static App instance;
    private int visible = 0;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private static Runnable billListener;

    static void setBillListener(Runnable r) {
        billListener = r;
    }

    static void notifyBill() {
        final Runnable r = billListener;
        if (r == null) return;
        new Handler(Looper.getMainLooper()).post(r);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Say.init(this);
        Ui.initScale(this);
        instance = this;
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) { }
            @Override public void onActivityStarted(Activity a) {
                visible++;
            }
            @Override public void onActivityResumed(Activity a) { }
            @Override public void onActivityPaused(final Activity a) {
                // if we are really leaving (no sibling activity takes over) give up the
                // lock so the system navigation buttons come back for other apps
                ui.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (visible <= 1 && !a.isFinishing() && Kiosk.isLocked(a)) Kiosk.park(a);
                    }
                }, 600);
            }
            @Override public void onActivityStopped(Activity a) {
                visible = Math.max(0, visible - 1);
            }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }

    public static boolean isUiVisible() {
        return instance != null && instance.visible > 0;
    }
}
