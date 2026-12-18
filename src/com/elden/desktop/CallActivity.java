package com.elden.desktop;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.TelecomManager;
import android.telecom.PhoneAccountHandle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** In-call screen: answer / hang up / speaker / back. */
public class CallActivity extends Activity {

    private static final String CHANNEL = "call_now";
    private static final int NOTIF_ID = 2001;

    private TextView nameView;
    private TextView numberView;
    private TextView statusView;
    private TextView speakerButton;
    private LinearLayout incomingRow;
    private LinearLayout activeArea;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private String callerName;
    private String callerNumber = "";
    private boolean speaker = false;
    private boolean routedEarpiece = false;
    private long activeSince = 0;
    private boolean selectTried = false;
    private boolean leaving = false;
    private boolean callingAnnounced = false;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refresh();
            ui.postDelayed(this, 400);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setDecorFitsSystemWindows(false);
        // Keep the screen on during a call.  Without this the 30 s screen timeout turns the
        // display off and the power-button hang-up logic mistakes it for a power press.
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Theme.resolve(this);
        final FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(getColor(R.color.call_bg));
        setContentView(root);

        final ImageView wall = new ImageView(this);
        wall.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(wall, new FrameLayout.LayoutParams(-1, -1));
        applyBlurredWall(wall);
        View scrim = new View(this);
        scrim.setBackgroundColor(0x6605100D);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        Glass.prepare(this);
        Glass.whenReady(new Glass.Listener() {
            @Override public void onGlassReady() {
                applyBlurredWall(wall);
            }
        });

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 24), Ui.dp(this, 60), Ui.dp(this, 24), Ui.dp(this, 32));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        TextView avatar = Ui.tv(this, "", 60, 0xE6FFFFFF, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(Ui.circle(this, 0xFF1D2E29));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Ui.dp(this, 168), Ui.dp(this, 168));
        alp.topMargin = Ui.dp(this, 30);
        col.addView(avatar, alp);
        avatarView = avatar;

        nameView = Ui.tv(this, "", 46, Color.WHITE, true);
        nameView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = Ui.dp(this, 26);
        col.addView(nameView, nlp);

        numberView = Ui.tv(this, "", 32, 0xCCFFFFFF, false);
        numberView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = Ui.dp(this, 10);
        col.addView(numberView, plp);

        statusView = Ui.tv(this, "", 28, 0xA6FFFFFF, true);
        statusView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = Ui.dp(this, 16);
        col.addView(statusView, slp);

        View flex = new View(this);
        col.addView(flex, new LinearLayout.LayoutParams(1, 0, 1f));

        // incoming: hang up / answer
        incomingRow = new LinearLayout(this);
        incomingRow.setOrientation(LinearLayout.HORIZONTAL);
        col.addView(incomingRow, new LinearLayout.LayoutParams(-1, Ui.dp(this, 108)));

        incomingRow.addView(button("挂断", getColor(R.color.call_red), Color.WHITE, 34),
                new LinearLayout.LayoutParams(0, -1, 1f));
        View gap = new View(this);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Ui.dp(this, 18), 1);
        incomingRow.addView(gap, glp);
        incomingRow.addView(button("接听", getColor(R.color.call_green), Color.WHITE, 34),
                new LinearLayout.LayoutParams(0, -1, 1f));
        incomingRow.getChildAt(0).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hangUp();
            }
        });
        incomingRow.getChildAt(2).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                answer();
            }
        });

        // active: back / speaker + hang up
        activeArea = new LinearLayout(this);
        activeArea.setOrientation(LinearLayout.VERTICAL);
        col.addView(activeArea, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        activeArea.addView(tools, new LinearLayout.LayoutParams(-1, Ui.dp(this, 92)));

        speakerButton = Ui.tv(this, "免提", 32, Color.WHITE, true);
        speakerButton.setGravity(Gravity.CENTER);
        Glass.apply(speakerButton, 26, speaker ? getColor(R.color.mint) : 0x59FFFFFF);
        tools.addView(speakerButton, new LinearLayout.LayoutParams(-1, -1));
        speakerButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                speaker = !speaker;
                EldenInCallService.setSpeaker(speaker);
                paintSpeaker();
            }
        });

        View hang = button("挂断", getColor(R.color.call_red), Color.WHITE, 36);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 108));
        hlp.topMargin = Ui.dp(this, 18);
        activeArea.addView(hang, hlp);
        hang.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hangUp();
            }
        });

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                col.setPadding(Ui.dp(CallActivity.this, 24), bars.top + Ui.dp(CallActivity.this, 20),
                        Ui.dp(CallActivity.this, 24), bars.bottom + Ui.dp(CallActivity.this, 24));
                return insets;
            }
        });
        root.requestApplyInsets();
    }

    private TextView avatarView;

    private TextView button(String text, int bg, int fg, float size) {
        TextView v = Ui.tv(this, text, size, fg, true);
        v.setGravity(Gravity.CENTER);
        GradientDrawable d = Ui.shape(this, bg, 30);
        v.setBackground(d);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private void paintSpeaker() {
        if (speakerButton == null) return;
        Glass.apply(speakerButton, 26, speaker ? getColor(R.color.mint) : 0x3DFFFFFF);
        speakerButton.setTextColor(speaker ? 0xFF10231D : Color.WHITE);
    }

    private void chrome() {
        Ui.hideNav(this);
        try {
            android.view.WindowInsetsController wic = getWindow().getInsetsController();
            if (wic != null) {
                wic.setSystemBarsAppearance(0,
                        android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) chrome();
    }

    @Override
    protected void onStart() {
        super.onStart();
        chrome();
        cancelNotification();
        ui.post(tick);
    }

    @Override
    protected void onStop() {
        super.onStop();
        ui.removeCallbacks(tick);
        Call c = CallBus.get();
        if (c != null && c.getState() != Call.STATE_DISCONNECTED) {
            showNotification();
        }
    }

    /** Hang up / remote hang up both land here: go straight back to the desktop. */
    private void endAndHome() {
        if (leaving) return;
        leaving = true;
        Say.say(this, "电话已挂断");
        try {
            // Wipe the whole task so the contact detail page (or the dialer) cannot stay on top.
            Intent i = new Intent(this, HomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            i.putExtra("backToHome", true);
            startActivity(i);
            sendBroadcast(new Intent(ContactDetailActivity.ACTION_FINISH));
        } catch (Throwable ignored) {
        }
        finish();
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ui.removeCallbacksAndMessages(null);
    }

    private void refresh() {
        Call call = CallBus.get();
        if (call == null) {
            endAndHome();
            return;
        }
        int state = call.getState();
        if (state == Call.STATE_DISCONNECTED) {
            endAndHome();
            return;
        }

        Call.Details details = call.getDetails();
        String number = "";
        if (details != null) {
            if (details.getHandle() != null) {
                number = details.getHandle().getSchemeSpecificPart();
            }
            String display = details.getCallerDisplayName();
            if (display != null && !display.isEmpty() && callerName == null) {
                callerName = display;
            }
        }
        if (!number.equals(callerNumber)) {
            callerNumber = number;
            callerName = Contacts.nameForNumber(this, number);
            if (callerName == null) callerName = number.isEmpty() ? "未知号码" : number;
            nameView.setText(callerName);
            numberView.setText(callerName.equals(number) ? "" : number);
            avatarView.setText(first(nameView.getText().toString()));
        }

        // Speak here rather than at dial time: the system briefly shows the carrier dialer first,
        // and that used to eat the "正在呼叫" sentence.
        if (!callingAnnounced
                && (state == Call.STATE_DIALING || state == Call.STATE_ACTIVE)) {
            callingAnnounced = true;
            String who = callerName != null && !callerName.isEmpty() ? callerName : callerNumber;
            if (who != null && !who.isEmpty()) Say.sayLater(this, "正在呼叫" + who, 400);
        }

        boolean ringing = state == Call.STATE_RINGING;
        incomingRow.setVisibility(ringing ? View.VISIBLE : View.GONE);
        activeArea.setVisibility(ringing ? View.GONE : View.VISIBLE);

        if (state == Call.STATE_SELECT_PHONE_ACCOUNT) {
            selectAccount(call);
            statusView.setText("正在接通");
        } else if (ringing) {
            statusView.setText("来电");
        } else if (state == Call.STATE_DIALING) {
            statusView.setText("正在呼叫");
        } else if (state == Call.STATE_ACTIVE) {
            if (activeSince == 0) activeSince = System.currentTimeMillis();
            if (!routedEarpiece) {
                routedEarpiece = true;
                EldenInCallService.setSpeaker(false);
                speaker = false;
                paintSpeaker();
            }
            long s = (System.currentTimeMillis() - activeSince) / 1000;
            statusView.setText(String.format("%02d:%02d", s / 60, s % 60));
        } else if (state == Call.STATE_HOLDING) {
            statusView.setText("通话保持中");
        } else {
            statusView.setText("");
        }

        if (speakerButton != null) paintSpeaker();
    }

    private String first(String s) {
        return s == null || s.isEmpty() ? "?" : s.substring(0, 1);
    }

    private void selectAccount(Call call) {
        if (selectTried) return;
        selectTried = true;
        try {
            TelecomManager tm = (TelecomManager) getSystemService(Context.TELECOM_SERVICE);
            List<PhoneAccountHandle> accounts = tm.getCallCapablePhoneAccounts();
            if (accounts != null && !accounts.isEmpty()) {
                call.phoneAccountSelected(accounts.get(0), false);
            } else {
                call.disconnect();
            }
        } catch (Throwable t) {
            try {
                call.disconnect();
            } catch (Throwable ignored) {
            }
        }
    }

    private void answer() {
        Call call = CallBus.get();
        if (call == null) return;
        try {
            call.answer(0);
        } catch (Throwable ignored) {
        }
    }

    private void hangUp() {
        Call call = CallBus.get();
        if (call == null) {
            endAndHome();
            return;
        }
        try {
            if (call.getState() == Call.STATE_RINGING) call.reject(false, null);
            else call.disconnect();
        } catch (Throwable ignored) {
        }
        endAndHome();
    }

    @Override
    public void onBackPressed() {
        Call call = CallBus.get();
        if (call != null && call.getState() == Call.STATE_RINGING) {
            return; // never dismiss a ringing call by accident
        }
        finish();
    }

    // ------------------------------------------------------------- notification

    private void showNotification() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CHANNEL, "通话",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);

            Intent i = new Intent(this, CallActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(this, 1, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification n = new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_menu_call)
                    .setContentTitle("通话中")
                    .setContentText("点这里回到通话")
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .build();
            nm.notify(NOTIF_ID, n);
        } catch (Throwable ignored) {
        }
    }

    private void cancelNotification() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            nm.cancel(NOTIF_ID);
        } catch (Throwable ignored) {
        }
    }

    private void applyBlurredWall(ImageView wall) {
        Bitmap b = Glass.blurredBitmap();
        if (b != null && !b.isRecycled()) {
            wall.setImageBitmap(b);
        } else {
            Glass.Wall.applyTo(wall, true, Prefs.wallCustom(this));
        }
    }
}
