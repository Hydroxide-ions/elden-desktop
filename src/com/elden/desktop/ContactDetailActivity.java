package com.elden.desktop;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** One contact, one very big call button, drawn as a frosted panel. */
public class ContactDetailActivity extends Activity {

    public static final String ACTION_FINISH = "com.elden.desktop.FINISH_DETAIL";
    private final android.content.BroadcastReceiver finisher =
            new android.content.BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    finish();
                }
            };

    private String name;
    private String number;
    private TextView avatar;
    private TextView nameView;
    private TextView numView;
    private TextView call;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme.resolve(this);
        name = getIntent().getStringExtra("name");
        number = getIntent().getStringExtra("number");
        if (name == null || name.isEmpty()) name = number == null ? "" : number;

        getWindow().setDecorFitsSystemWindows(false);

        final FrameLayout root = new FrameLayout(this);
        Glass.background(root, Theme.dark);
        setContentView(root);

        ImageView wall = new ImageView(this);
        wall.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(wall, new FrameLayout.LayoutParams(-1, -1));
        Glass.Wall.applyTo(wall, Theme.dark, Prefs.wallCustom(this));
        View scrim = new View(this);
        scrim.setBackgroundColor(Theme.dark ? 0x66000000 : 0x1FFFFFFF);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        Glass.prepare(this);
        Glass.whenReady(new Glass.Listener() {
            @Override public void onGlassReady() {
                root.invalidate();
            }
        });

        // The frosted sheet that grows out of the tapped card.
        final FrameLayout sheet = new FrameLayout(this);
        Glass.apply(sheet, 34, Theme.glassTint());
        sheet.setElevation(Ui.dp(this, 8));
        root.addView(sheet, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 20));
        sheet.addView(col, new FrameLayout.LayoutParams(-1, -1));

        final LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        col.addView(header, new LinearLayout.LayoutParams(-1, Ui.dp(this, 64)));

        FrameLayout back = new FrameLayout(this);
        Glass.apply(back, 20, Theme.glassTintStrong());
        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_arrow_back);
        arrow.setColorFilter(Theme.pageInk());
        back.addView(arrow, new FrameLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30), Gravity.CENTER));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                finish();
            }
        });
        header.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));

        View flex = new View(this);
        col.addView(flex, new LinearLayout.LayoutParams(1, 0, 1f));

        avatar = Ui.tv(this, name, Ui.nameSize(name, 84), Theme.pageInk(), true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(Ui.circle(this, Theme.avatarBg()));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Ui.dp(this, 210), Ui.dp(this, 210));
        alp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(avatar, alp);

        nameView = Ui.tv(this, name, 48, Theme.pageInk(), true);
        nameView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = Ui.dp(this, 30);
        nlp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(nameView, nlp);

        numView = Ui.tv(this, number, 34, Theme.pageInkSoft(), false);
        numView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = Ui.dp(this, 12);
        plp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(numView, plp);

        View flex2 = new View(this);
        col.addView(flex2, new LinearLayout.LayoutParams(1, 0, 1f));

        call = Ui.tv(this, "打电话", 40, Color.WHITE, true);
        call.setGravity(Gravity.CENTER);
        call.setBackground(Ui.shape(this, getColor(R.color.mint_deep), 30));
        call.setElevation(Ui.dp(this, 5));
        col.addView(call, new LinearLayout.LayoutParams(-1, Ui.dp(this, 108)));
        call.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                animateToCall();
            }
        });

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                col.setPadding(Ui.dp(ContactDetailActivity.this, 22), bars.top + Ui.dp(ContactDetailActivity.this, 12),
                        Ui.dp(ContactDetailActivity.this, 22), bars.bottom + Ui.dp(ContactDetailActivity.this, 16));
                return insets;
            }
        });
        root.requestApplyInsets();

        root.post(new Runnable() {
            @Override public void run() {
                enter(sheet);
            }
        });
    }

    /** Grows the sheet out of the tapped card so it feels like the card itself opened. */
    private void enter(View sheet) {
        int[] src = getIntent().getIntArrayExtra("src");
        if (!Anim.fine(this) || src == null || src.length < 4) return;
        final float tx = src[0];
        final float ty = src[1];
        final float sx = Math.max(0.05f, src[2] / (float) Math.max(1, getResources().getDisplayMetrics().widthPixels));
        final float sy = Math.max(0.05f, src[3] / (float) Math.max(1, getResources().getDisplayMetrics().heightPixels));
        sheet.setPivotX(0);
        sheet.setPivotY(0);
        sheet.setScaleX(sx);
        sheet.setScaleY(sy);
        sheet.setTranslationX(tx);
        sheet.setTranslationY(ty);
        sheet.setAlpha(0.4f);
        sheet.animate().scaleX(1f).scaleY(1f).translationX(0).translationY(0).alpha(1f)
                .setDuration(340).setInterpolator(new DecelerateInterpolator(1.6f)).start();
        avatar.setAlpha(0f);
        nameView.setAlpha(0f);
        numView.setAlpha(0f);
        call.setAlpha(0f);
        call.setTranslationY(Ui.dp(this, 40));
        avatar.animate().alpha(1f).setStartDelay(70).setDuration(220).start();
        nameView.animate().alpha(1f).setStartDelay(100).setDuration(220).start();
        numView.animate().alpha(1f).setStartDelay(130).setDuration(220).start();
        call.animate().alpha(1f).translationY(0).setStartDelay(120).setDuration(260).start();
    }

    /** Elements drift upward while the call screen fades in. */
    private void animateToCall() {
        if (!Anim.fine(this)) {
            call();
            return;
        }
        long d = 230;
        avatar.animate().translationY(-Ui.dp(this, 90)).scaleX(0.72f).scaleY(0.72f)
                .setDuration(d).setInterpolator(Anim.ACCEL).start();
        nameView.animate().translationY(-Ui.dp(this, 90)).setDuration(d).setInterpolator(Anim.ACCEL).start();
        numView.animate().translationY(-Ui.dp(this, 90)).alpha(0f).setDuration(d).start();
        call.animate().translationY(Ui.dp(this, 60)).alpha(0f).setDuration(d - 40).start();
        avatar.postDelayed(new Runnable() {
            @Override public void run() {
                call();
            }
        }, d - 20);
    }

    private void call() {

        // Leave the page before the call screen shows, so hanging up never lands back here.
        finish();
        if (checkSelfPermission(android.Manifest.permission.CALL_PHONE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "需要电话权限才能拨号", Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = Uri.parse("tel:" + Uri.encode(number));
        Intent i = new Intent(Intent.ACTION_CALL, uri);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "无法拨号", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) Ui.hideNav(this);
    }
}
