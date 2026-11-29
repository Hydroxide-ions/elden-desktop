package com.elden.desktop;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.InCallService;

/** Binds to Telecom when Elden Desktop is the default phone app. */
public class EldenInCallService extends InCallService {

    private static EldenInCallService instance;
    private static CallAudioState audioState;

    private static final String CHANNEL = "call_now";
    private static final int NOTIF_ID = 2002;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private BroadcastReceiver screenReceiver;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        screenReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                if (intent == null || !Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) return;
                onScreenOff();
            }
        };
        try {
            IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                registerReceiver(screenReceiver, f, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(screenReceiver, f);
            }
        } catch (Throwable t) {
            try {
                registerReceiver(screenReceiver, new IntentFilter(Intent.ACTION_SCREEN_OFF));
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (instance == this) instance = null;
        try {
            if (screenReceiver != null) unregisterReceiver(screenReceiver);
        } catch (Throwable ignored) {
        }
        screenReceiver = null;
    }

    /** Pressing the power button during a call ends it: the elder's usual way of "hanging up". */
    private void onScreenOff() {
        try {
            if (!Prefs.screenHangup(this)) return;
            final Call call = CallBus.get();
            if (call == null) return;
            int st = call.getState();
            if (st != Call.STATE_ACTIVE && st != Call.STATE_DIALING) return;
            android.util.Log.i("EldenWatch", "screen off, call state=" + st);
            ui.postDelayed(new Runnable() {
                @Override public void run() {
                    try {
                        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                        if (pm != null && pm.isInteractive()) return;   // screen came back on
                        int now = call.getState();
                        if (now == Call.STATE_DISCONNECTED) return;
                        android.util.Log.i("EldenWatch", "screen off during call, hanging up");
                        call.disconnect();
                    } catch (Throwable ignored) {
                    }
                }
            }, 1200);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);
        CallBus.set(call);
        showCallUi();
    }

    @Override
    public void onCallRemoved(Call call) {
        super.onCallRemoved(call);
        if (CallBus.get() == call) {
            CallBus.clear();
        }
        CallWatch.stop();
        try {
            if (getCalls() == null || getCalls().isEmpty()) {
                BalanceQuery.afterCall(this);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onCallAudioStateChanged(CallAudioState state) {
        audioState = state;
    }

    static CallAudioState audioState() {
        return audioState;
    }

    static void setSpeaker(boolean on) {
        if (instance == null) return;
        try {
            instance.setAudioRoute(on ? CallAudioState.ROUTE_SPEAKER : CallAudioState.ROUTE_EARPIECE);
        } catch (Throwable ignored) {
        }
    }

    /** Screen on, show our own in-call screen. */
    private void showCallUi() {
        try {
            Intent i = new Intent(this, CallActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        } catch (Throwable t) {
            // Background activity start blocked: fall back to a full screen notification.
            try {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                NotificationChannel ch = new NotificationChannel(CHANNEL, "通话",
                        NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
                Intent i = new Intent(this, CallActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                PendingIntent pi = PendingIntent.getActivity(this, 2, i,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                Notification n = new Notification.Builder(this, CHANNEL)
                        .setSmallIcon(android.R.drawable.ic_menu_call)
                        .setContentTitle("Elden Desktop 来电")
                        .setContentText("点这里接听")
                        .setFullScreenIntent(pi, true)
                        .setContentIntent(pi)
                        .setOngoing(true)
                        .build();
                nm.notify(NOTIF_ID, n);
            } catch (Throwable ignored) {
            }
        }
    }
}
