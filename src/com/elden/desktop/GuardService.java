package com.elden.desktop;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

/** Keeps the app alive and shows the red "返回页面" bubble when we are covered. */
public class GuardService extends Service {

    private static final String CHANNEL = "guard";
    private static final int NOTIF_ID = 1001;

    private WindowManager wm;
    private TextView bubble;
    private WindowManager.LayoutParams lp;
    private boolean added = false;
    private int screenW = 720;
    private int screenH = 1604;
    private float downX, downY;
    private int startX, startY;
    private boolean moved;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable watch = new Runnable() {
        @Override public void run() {
            syncBubble();
            watchdog();
            h.postDelayed(this, 700);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        startAsForeground();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;
        h.post(watch);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startAsForeground();
        h.removeCallbacks(watch);
        h.post(watch);
        return START_STICKY;
    }

    private void startAsForeground() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CHANNEL, "桌面守护",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            nm.createNotificationChannel(ch);

            Intent i = new Intent(this, HomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(this, 3, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification n = new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_menu_call)
                    .setContentTitle("Elden Desktop")
                    .setContentText("老年桌面守护中")
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .build();
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIF_ID, n);
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean canOverlay() {
        return Settings.canDrawOverlays(this);
    }

    private long awaySince;

    /** Any way of leaving the desktop (Home, recents, other apps) bounces straight back. */
    private int tick;

    private void watchdog() {
        if ((tick++ % 8) == 0) {
            android.util.Log.i("EldenGuard", "wd visible=" + App.isUiVisible()
                    + " leave=" + (Prefs.leaveUntil(this) - System.currentTimeMillis())
                    + " call=" + (CallBus.get() != null) + " lock=" + Prefs.lockTask(this));
        }
        if (Kiosk.isLocked(this)) return;                 // kiosk already handles it
        if (System.currentTimeMillis() < Prefs.leaveUntil(this)) return;
        if (CallBus.get() != null) return;                // never fight the call screen
        if (App.isUiVisible()) {
            awaySince = 0;
            return;
        }
        if (awaySince == 0) awaySince = System.currentTimeMillis();
        if (System.currentTimeMillis() - awaySince < 900) return;
        awaySince = 0;
        android.util.Log.i("EldenGuard", "bounce back to home");
        openHome();
    }

    private void syncBubble() {
        boolean want = !App.isUiVisible() && canOverlay();
        if (want && !added) addBubble();
        else if (!want && added) removeBubble();
    }

    private void addBubble() {
        if (bubble == null) bubble = buildBubble();
        try {
            lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    Ui.dp(this, 46),
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.x = 0;
            lp.y = Ui.dp(this, 2);
            wm.addView(bubble, lp);
            added = true;
        } catch (Throwable t) {
            added = false;
        }
    }

    private void removeBubble() {
        try {
            if (bubble != null && bubble.getParent() != null) wm.removeView(bubble);
        } catch (Throwable ignored) {
        }
        added = false;
    }

    /** The red "返回页面" pill that sits at the top of the screen like a dynamic island. */
    private TextView buildBubble() {
        final TextView v = new TextView(this);
        v.setText("返回页面");
        v.setGravity(Gravity.CENTER);
        v.setTextColor(0xFFFFFFFF);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 18);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setIncludeFontPadding(false);
        v.setSingleLine(true);
        v.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), 0);
        v.setMinWidth(Ui.dp(this, 128));
        v.setBackground(Ui.shape(this, getColor(R.color.call_red), 23));
        v.setElevation(Ui.dp(this, 10));
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startX = lp.x;
                        startY = lp.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (e.getRawX() - downX);
                        int dy = (int) (e.getRawY() - downY);
                        if (Math.abs(dx) > Ui.dp(GuardService.this, 6)
                                || Math.abs(dy) > Ui.dp(GuardService.this, 6)) moved = true;
                        if (moved) {
                            lp.x = startX + dx;
                            lp.y = Math.max(startY + dy, 0);
                            try {
                                wm.updateViewLayout(v, lp);
                            } catch (Throwable ignored) {
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            openHome();
                        }
                        return true;
                }
                return false;
            }
        });
        return v;
    }

    private void openHome() {
        try {
            Intent i = new Intent(this, HomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        removeBubble();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
