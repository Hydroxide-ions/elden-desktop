package com.elden.desktop;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** The elder home screen: clock page, contacts page and dial pad. */
public class HomeActivity extends Activity {

    private static final int REQ_PERM = 41;

    private FrameLayout root;
    private FrameLayout homePage;
    private FrameLayout contactsPage;
    private FrameLayout dialerPage;

    private LinearLayout homeCol;
    private LinearLayout homeInfo;
    private TextView dateView;
    private TextView weatherCity;
    private TextView weatherBig;
    private TextView weatherSub;
    private TextView batteryView;
    private TextView batterySub;
    private TextView billLabel;
    private TextView billView;
    private TextView billSub;
    private Handler billNoteHandler;
    private TextView banner;
    private TextView dialNumber;
    private TextView dialCallButton;
    private LinearLayout grid;
    private ScrollView contactScroll;
    private ImageView wall;
    private View wallScrim;
    private LinearLayout contactsCol;
    private LinearLayout dialerCol;

    private int insetTop;
    private int insetBottom;
    private int page = 0;
    private boolean dialerOpen = false;
    private boolean contactsLoaded = false;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable dateTick = new Runnable() {
        @Override public void run() {
            updateDate();
            ui.postDelayed(this, 60_000L);
        }
    };
    private BroadcastReceiver batteryRx;
    private float downX;
    private float downY;
    private long downTime;

    private List<Contact> allContacts = new ArrayList<>();
    private List<Contact> shown = new ArrayList<>();
    private View dragGhost;
    private View dragSource;
    private Contact dragContact;
    private float dragX;
    private float dragY;
    private String[] dock;
    private int colorInk;
    private int colorSoft;
    private int colorPanelInk;
    private int colorPanelSoft;
    private int colorCardInk;
    private int colorCardSoft;
    private int colorMintDeep;
    private int colorCard;
    private int colorAvatar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Theme.resolve(this);
        refreshColors();

        getWindow().setDecorFitsSystemWindows(false);
        root = new FrameLayout(this);
        root.setBackgroundColor(Theme.pageBg());

        wall = new ImageView(this);
        wall.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(wall, new FrameLayout.LayoutParams(-1, -1));

        wallScrim = new View(this);
        root.addView(wallScrim, new FrameLayout.LayoutParams(-1, -1));

        buildHomePage();
        Walls.rotateIfNeeded(this);
        applyWallpaper();
        buildContactsPage();
        buildDialerPage();
        setContentView(root);

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                insetTop = bars.top;
                insetBottom = bars.bottom;
                applyInsets();
                return insets;
            }
        });
        root.requestApplyInsets();

        handleIntent(getIntent());
        ensurePermissions();
        startGuard();

        ui.postDelayed(new Runnable() {
            @Override public void run() {
                loadContactsAsync();
            }
        }, 60);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        showPage(0, false);
        closeDialer(false);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_DIAL.equals(action) && intent.getData() != null) {
            String num = intent.getData().getSchemeSpecificPart();
            openDialer(num);
        }
    }

    // ------------------------------------------------------------------ insets

    private void applyInsets() {
        if (homeCol != null) {
            homeCol.setPadding(0, insetTop + Ui.dp(this, 18), 0, insetBottom + Ui.dp(this, 16));
        }
        if (contactsPage != null) {
            contactsPage.setPadding(0, 0, 0, 0);
        }
        if (contactsCol != null) {
            contactsCol.setPadding(0, insetTop, 0, 0);
        }
        if (dialerPage != null) {
            dialerPage.setPadding(0, 0, 0, 0);
        }
        if (dialerCol != null) {
            dialerCol.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20),
                    insetBottom + Ui.dp(this, 18));
        }
        if (homeBar != null) {
            FrameLayout.LayoutParams hlp = (FrameLayout.LayoutParams) homeBar.getLayoutParams();
            hlp.bottomMargin = insetBottom + Ui.dp(this, 10);
            homeBar.setLayoutParams(hlp);
        }
    }

    /** Dark status bar icons on light pages, white ones over the wallpaper. */
    private void applyStatusBar() {
        WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        boolean lightIcons = !Theme.dark;
        if (lightIcons) {
            c.setSystemBarsAppearance(WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        } else {
            c.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        }
    }

    private void hideSystemBars() {
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null) {
            c.hide(WindowInsets.Type.navigationBars());
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
            applyStatusBar();
        }
    }

    // -------------------------------------------------------------- home page

    private void buildHomePage() {
        homePage = new FrameLayout(this);
        root.addView(homePage, new FrameLayout.LayoutParams(-1, -1));

        View scrim = new View(this);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x14000000, 0x08000000, 0x00000000});
        scrim.setBackground(g);
        homePage.addView(scrim, new FrameLayout.LayoutParams(-1, Ui.dp(this, 420)));

        homeCol = new LinearLayout(this);
        homeCol.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-1, -1);
        clp.leftMargin = Ui.dp(this, 18);
        clp.rightMargin = Ui.dp(this, 18);
        homePage.addView(homeCol, clp);

        homeInfo = new LinearLayout(this);
        homeInfo.setOrientation(LinearLayout.VERTICAL);
        homeInfo.setGravity(Gravity.CENTER_HORIZONTAL);
        homeCol.addView(homeInfo, new LinearLayout.LayoutParams(-1, -2));

        banner = Ui.tv(this, "", 21, Color.WHITE, true);
        banner.setGravity(Gravity.CENTER);
        banner.setBackground(Ui.shape(this, 0xFFE53935, 16));
        banner.setVisibility(View.GONE);
        banner.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.bottomMargin = Ui.dp(this, 14);
        homeInfo.addView(banner, blp);
        banner.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openHomeSettings();
            }
        });

        // iOS lock-screen style: the date (with lunar) sits above a centred clock.
        dateView = Ui.tv(this, "", 28, colorInk, true);
        dateView.setGravity(Gravity.CENTER);
        dateView.setSingleLine(true);
        dateView.setAutoSizeTextTypeUniformWithConfiguration(Ui.dp(this, 20), Ui.dp(this, 28), 1,
                TypedValue.COMPLEX_UNIT_PX);
        Theme.setShadow(dateView, 9, 1, 0x66000000);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = Ui.dp(this, 26);
        homeInfo.addView(dateView, dlp);
        attachHiddenTap(dateView);

        TextClock clock = new TextClock(this);
        clock.setFormat24Hour("HH:mm");
        clock.setFormat12Hour("HH:mm");
        clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.dp(this, 116));
        clock.setTextColor(colorInk);
        clock.setGravity(Gravity.CENTER);
        clock.setIncludeFontPadding(false);
        clock.setTypeface(Typeface.DEFAULT_BOLD);
        Theme.setShadow(clock, 13, 2, 0x66000000);
        LinearLayout.LayoutParams clkLp = new LinearLayout.LayoutParams(-1, -2);
        clkLp.topMargin = Ui.dp(this, 2);
        homeInfo.addView(clock, clkLp);
        attachHiddenTap(clock);

        // Four equal columns: weather (2), battery (1), balance (1).
        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
        mlp.topMargin = Ui.dp(this, 20);
        homeInfo.addView(metrics, mlp);

        metrics.addView(weatherCard(), new LinearLayout.LayoutParams(0, -2, 2f));

        View gap1 = new View(this);
        metrics.addView(gap1, new LinearLayout.LayoutParams(Ui.dp(this, 6), 1));

        metrics.addView(batteryCard(), new LinearLayout.LayoutParams(0, -2, 1f));

        View gap2 = new View(this);
        metrics.addView(gap2, new LinearLayout.LayoutParams(Ui.dp(this, 6), 1));

        metrics.addView(billCard(), new LinearLayout.LayoutParams(0, -2, 1f));
        // The 2-col weather block leaves more blank on the left than the 1-col bill block
        // does on the right, so the whole row reads as right-shifted. Nudge it back to centre.
        metrics.setTranslationX(-Ui.dp(this, 15));

        refreshBill();

        View space = new View(this);
        homeCol.addView(space, new LinearLayout.LayoutParams(1, 0, 1f));

        buildDock();
        buildHomeBar();

        dockCard.setAlpha(0f);
        dockCard.setTranslationY(Ui.dp(this, 400));
        dockCard.post(new Runnable() {
            @Override public void run() {
                if (!dockShown) setDockShown(false, false);
            }
        });
    }

    private LinearLayout metricCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        return c;
    }

    private View weatherCard() {
        LinearLayout c = metricCard();

        weatherCity = Ui.tv(this, "汉中 · 汉台", 19, colorSoft, true);
        weatherCity.setGravity(Gravity.CENTER_HORIZONTAL);
        weatherCity.setSingleLine(true);
        weatherCity.setEllipsize(android.text.TextUtils.TruncateAt.END);
        Theme.lightShadow(weatherCity, 7, 1, 0x66000000);
        c.addView(weatherCity, new LinearLayout.LayoutParams(-1, -2));

        weatherBig = Ui.tv(this, "--°", 28, colorInk, true);
        weatherBig.setGravity(Gravity.CENTER_HORIZONTAL);
        weatherBig.setSingleLine(true);
        weatherBig.setEllipsize(android.text.TextUtils.TruncateAt.END);
        Theme.setShadow(weatherBig, 8, 1, 0x66000000);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, -2);
        wlp.topMargin = Ui.dp(this, 2);
        c.addView(weatherBig, wlp);

        weatherSub = Ui.tv(this, "", 17, colorSoft, false);
        weatherSub.setGravity(Gravity.CENTER_HORIZONTAL);
        weatherSub.setSingleLine(true);
        weatherSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        Theme.setShadow(weatherSub, 6, 1, 0x55000000);
        c.addView(weatherSub, new LinearLayout.LayoutParams(-1, -2));
        return c;
    }

    private View batteryCard() {
        LinearLayout c = metricCard();

        TextView label = Ui.tv(this, "电量", 19, colorSoft, true);
        label.setGravity(Gravity.CENTER_HORIZONTAL);
        Theme.lightShadow(label, 7, 1, 0x66000000);
        c.addView(label, new LinearLayout.LayoutParams(-1, -2));

        batteryView = Ui.tv(this, "--%", 28, colorInk, true);
        batteryView.setGravity(Gravity.CENTER_HORIZONTAL);
        batteryView.setSingleLine(true);
        Theme.setShadow(batteryView, 7, 1, 0x66000000);
        c.addView(batteryView, new LinearLayout.LayoutParams(-1, -2));

        batterySub = Ui.tv(this, "", 17, colorSoft, false);
        batterySub.setGravity(Gravity.CENTER_HORIZONTAL);
        batterySub.setSingleLine(true);
        Theme.lightShadow(batterySub, 6, 1, 0x55000000);
        c.addView(batterySub, new LinearLayout.LayoutParams(-1, -2));
        return c;
    }

    private View billCard() {
        LinearLayout c = metricCard();

        billLabel = Ui.tv(this, "话费余额", 19, colorSoft, true);
        billLabel.setGravity(Gravity.CENTER_HORIZONTAL);
        billLabel.setSingleLine(true);
        billLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        Theme.lightShadow(billLabel, 7, 1, 0x66000000);
        c.addView(billLabel, new LinearLayout.LayoutParams(-1, -2));

        billView = Ui.tv(this, "—", 28, colorInk, true);
        billView.setGravity(Gravity.CENTER_HORIZONTAL);
        billView.setSingleLine(true);
        billView.setAutoSizeTextTypeUniformWithConfiguration(Ui.dp(this, 20), Ui.dp(this, 28), 1,
                TypedValue.COMPLEX_UNIT_PX);
        Theme.setShadow(billView, 7, 1, 0x66000000);
        c.addView(billView, new LinearLayout.LayoutParams(-1, -2));

        billSub = Ui.tv(this, "", 17, colorSoft, false);
        billSub.setGravity(Gravity.CENTER_HORIZONTAL);
        billSub.setSingleLine(true);
        billSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        billSub.setVisibility(View.GONE);
        c.addView(billSub, new LinearLayout.LayoutParams(-1, -2));
        return c;
    }

    private View homeBar;

    private void buildHomeBar() {
        if (homeBar != null) return;
        View bar = new View(this);
        bar.setBackground(Ui.shape(this, 0xD9FFFFFF, 2.5f));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(this, 112), Ui.dp(this, 5),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = Ui.dp(this, 10) + insetBottom;
        homePage.addView(bar, lp);
        homeBar = bar;
    }

    private void setDockShown(boolean show, boolean animate) {
        if (dockCard == null) return;
        dockShown = show;
        float hidden = Math.max(dockCard.getHeight(), Ui.dp(this, 100)) + Ui.dp(this, 26);
        dockCard.animate().cancel();
        if (homeBar != null) homeBar.animate().cancel();
        if (!animate || Anim.off(this)) {
            dockCard.setTranslationY(show ? 0 : hidden);
            dockCard.setAlpha(show ? 1f : 0f);
            if (homeBar != null) homeBar.setAlpha(show ? 0f : 1f);
        } else if (show) {
            dockCard.setTranslationY(hidden);
            dockCard.setAlpha(0f);
            dockCard.animate().translationY(0).alpha(1f)
                    .setDuration(Anim.dur(this, 300)).setInterpolator(Anim.DECEL).start();
            if (homeBar != null) homeBar.animate().alpha(0f).setDuration(140).start();
        } else {
            dockCard.animate().translationY(hidden).alpha(0f)
                    .setDuration(Anim.dur(this, 220)).setInterpolator(Anim.ACCEL).start();
            if (homeBar != null) homeBar.animate().alpha(1f).setDuration(160).start();
        }
    }

    private boolean inDock(MotionEvent ev) {
        if (dockCard == null || !dockShown) return false;
        int[] loc = new int[2];
        dockCard.getLocationOnScreen(loc);
        float rx = ev.getRawX();
        float ry = ev.getRawY();
        return rx >= loc[0] && rx < loc[0] + dockCard.getWidth()
                && ry >= loc[1] && ry < loc[1] + dockCard.getHeight();
    }

    private View dockCard;
    private boolean dockShown = false;
    private boolean downBar = false;

    private void buildDock() {
        String[] labels = {"设置", "应用列表", "中国移动", "联系人"};

        LinearLayout card = new LinearLayout(this);
        dockCard = card;
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        Glass.apply(card, 30, Theme.glassTintStrong());
        card.setElevation(Ui.dp(this, 8));
        card.setPadding(Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = Ui.dp(this, 18);
        homeCol.addView(card, clp);

        for (int i = 0; i < 4; i++) {
            final int slot = i;
            final String label = labels[i];

            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
            card.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));

            FrameLayout iconBox = new FrameLayout(this);
            item.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 54)));

            Drawable icon;
            if (slot == 0) icon = getDrawable(R.drawable.ic_settings);
            else if (slot == 1) icon = getDrawable(R.drawable.ic_apps);
            else if (slot == 3) icon = getDrawable(R.drawable.ic_contacts);
            else icon = iconOf(MOBILE_PKG);

            if (icon != null) {
                ImageView iv = new ImageView(this);
                iv.setImageDrawable(icon);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iconBox.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            } else {
                TextView ph = Ui.tv(this, label.substring(0, 1), 24, Theme.avatarInk(), true);
                ph.setGravity(Gravity.CENTER);
                ph.setBackground(Ui.circle(this, 0xFFDCE4E0));
                iconBox.addView(ph, new FrameLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46),
                        Gravity.CENTER));
            }

            TextView tv = Ui.tv(this, label, 18, Theme.panelInk(), false);
            tv.setGravity(Gravity.CENTER);
            tv.setMaxLines(1);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
            tlp.topMargin = Ui.dp(this, 7);
            item.addView(tv, tlp);

            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (slot == 0) {
                        Say.say(HomeActivity.this, "设置");
                        openOwnSettings();
                    } else if (slot == 1) {
                        Say.say(HomeActivity.this, "应用列表");
                        openApps();
                    } else if (slot == 3) {
                        Say.say(HomeActivity.this, "联系人");
                        Say.sayLater(HomeActivity.this, "点击红色按钮返回", 900);
                        openSystemContacts();
                    } else {
                        Say.say(HomeActivity.this, "中国移动");
                        Say.sayLater(HomeActivity.this, "点击红色按钮返回", 900);
                        launchPackage(MOBILE_PKG, "中国移动");
                    }
                }
            });
        }
    }

    private static final String MOBILE_PKG = "com.greenpoint.android.mc10086.activity";

    private void openOwnSettings() {
        startActivity(new Intent(this, HiddenSettingsActivity.class));
    }

    private void openApps() {
        startActivity(new Intent(this, AppListActivity.class));
    }

    private Drawable iconOf(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            Intent i = pm.getLaunchIntentForPackage(pkg);
            if (i != null) return pm.getActivityIcon(i);
            return pm.getApplicationIcon(pkg);
        } catch (Throwable t) {
            return null;
        }
    }

    private String appLabel(String pkg, String fallback) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Throwable t) {
            return fallback;
        }
    }

    private void openSystemContacts() {
        Prefs.allowLeave(this, 10);
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_APP_CONTACTS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        android.provider.ContactsContract.Contacts.CONTENT_URI));
            } catch (Throwable t2) {
                toast("这台手机没有联系人应用");
            }
        }
    }

    private void launchPackage(String pkg, String label) {
        Prefs.allowLeave(this, 10);
        if (pkg == null || pkg.isEmpty()) {
            toast("这台手机没有「" + label + "」");
            return;
        }
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) {
            toast("这台手机没有安装「" + label + "」");
            return;
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Throwable t) {
            toast("打不开「" + label + "」");
        }
    }

    private void attachHiddenTap(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            private final Runnable open = new Runnable() {
                @Override public void run() {
                    confirmSettings();
                }
            };
            private float sx;
            private float sy;

            @Override public boolean onTouch(View view, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    sx = e.getX();
                    sy = e.getY();
                    view.postDelayed(open, 1500);
                } else if (e.getAction() == MotionEvent.ACTION_UP
                        || e.getAction() == MotionEvent.ACTION_CANCEL) {
                    view.removeCallbacks(open);
                } else if (Math.abs(e.getX() - sx) > Ui.dp(HomeActivity.this, 16)
                        || Math.abs(e.getY() - sy) > Ui.dp(HomeActivity.this, 16)) {
                    view.removeCallbacks(open);
                }
                return true;
            }
        });
    }

    private void confirmSettings() {
        new AlertDialog.Builder(this)
                .setTitle("进入设置")
                .setMessage("这里只有家人需要进入。")
                .setPositiveButton("进入", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        startActivity(new Intent(HomeActivity.this, HiddenSettingsActivity.class));
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------------------------------------------------------- contacts page

    private void buildContactsPage() {
        contactsPage = new FrameLayout(this);
        contactsPage.setBackgroundColor(Color.TRANSPARENT);
        contactsPage.setVisibility(View.GONE);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, -1);
        root.addView(contactsPage, plp);

        LinearLayout col = new LinearLayout(this);
        contactsCol = col;
        col.setOrientation(LinearLayout.VERTICAL);
        contactsPage.addView(col, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(this, 20), Ui.dp(this, 22), Ui.dp(this, 20), Ui.dp(this, 8));
        col.addView(header, new LinearLayout.LayoutParams(-1, -2));

        header.addView(backButton(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showPage(0, true);
            }
        }), new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));

        TextView title = Ui.tv(this, "联系人", 40, colorInk, true);
        Theme.titleShadow(title);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.leftMargin = Ui.dp(this, 18);
        header.addView(title, tlp);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        sv.setPadding(0, Ui.dp(this, 6), 0, 0);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 16));
        sv.addView(grid, new FrameLayout.LayoutParams(-1, -2));
        contactScroll = sv;

        TextView dial = Ui.tv(this, "拨号", 38, Color.WHITE, true);
        dial.setGravity(Gravity.CENTER);
        dial.setBackground(Ui.shape(this, colorMintDeep, 26));
        dial.setElevation(Ui.dp(this, 4));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 92));
        dlp.leftMargin = Ui.dp(this, 20);
        dlp.rightMargin = Ui.dp(this, 20);
        dlp.topMargin = Ui.dp(this, 6);
        dlp.bottomMargin = Ui.dp(this, 18);
        col.addView(dial, dlp);
        dial.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openDialer(null);
            }
        });
    }

    private View backButton(View.OnClickListener l) {
        FrameLayout box = new FrameLayout(this);
        Glass.apply(box, 20, Theme.backTint());
        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_arrow_back);
        arrow.setColorFilter(colorPanelInk);
        box.addView(arrow, new FrameLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30), Gravity.CENTER));
        box.setOnClickListener(l);
        return box;
    }

    private void loadContactsAsync() {
        if (contactsLoaded) return;
        contactsLoaded = true;
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Contact> list = Contacts.loadAll(HomeActivity.this);
                ui.post(new Runnable() {
                    @Override public void run() {
                        allContacts = list;
                        fillGrid();
                    }
                });
            }
        }, "contacts").start();
    }

    private void fillGrid() {
        if (grid == null) return;
        grid.removeAllViews();
        List<Contact> show = Prefs.hasContacts(this) ? Prefs.contacts(this) : new ArrayList<Contact>();
        shown = show;

        if (show.isEmpty()) {
            boolean denied = checkSelfPermission(Manifest.permission.READ_CONTACTS)
                    != PackageManager.PERMISSION_GRANTED;
            TextView empty = Ui.tv(this, denied ? "需要读取联系人权限" : "还没有联系人",
                    40, colorInk, true);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 50), 0, Ui.dp(this, 8));
            grid.addView(empty, new LinearLayout.LayoutParams(-1, -2));

            TextView tip = Ui.tv(this, denied
                            ? "允许之后就能看到手机里的联系人" : "点下面的按钮，从手机通讯录里挑",
                    22, colorSoft, false);
            tip.setGravity(Gravity.CENTER);
            tip.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 34));
            grid.addView(tip, new LinearLayout.LayoutParams(-1, -2));

            TextView add = Ui.tv(this, denied ? "去授权" : "添加联系人", 34, Color.WHITE, true);
            add.setGravity(Gravity.CENTER);
            add.setBackground(Ui.shape(this, colorMintDeep, 26));
            add.setElevation(Ui.dp(this, 4));
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 96));
            alp.leftMargin = Ui.dp(this, 6);
            alp.rightMargin = Ui.dp(this, 6);
            grid.addView(add, alp);
            add.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (checkSelfPermission(Manifest.permission.READ_CONTACTS)
                            != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_PERM);
                        return;
                    }
                    startActivity(new Intent(HomeActivity.this, ContactPickerActivity.class));
                }
            });
            return;
        }

        List<View> cells = new ArrayList<>();
        for (Contact c : show) cells.add(contactCard(c));
        cells.add(addContactCard());

        for (int i = 0; i < cells.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.bottomMargin = Ui.dp(this, 14);
            grid.addView(row, rlp);

            row.addView(cells.get(i), new LinearLayout.LayoutParams(0, -2, 1f));
            View gap = new View(this);
            row.addView(gap, new LinearLayout.LayoutParams(Ui.dp(this, 14), 1));
            if (i + 1 < cells.size()) {
                row.addView(cells.get(i + 1), new LinearLayout.LayoutParams(0, -2, 1f));
            } else {
                View blank = new View(this);
                row.addView(blank, new LinearLayout.LayoutParams(0, 1, 1f));
            }
        }
    }

    /** Last grid cell: "+ 添加联系人" — opens the picker that pulls from the system contacts. */
    private View addContactCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 22), Ui.dp(this, 8), Ui.dp(this, 14));
        card.setBackground(Ui.shape(this, Theme.cardFallback(), 22));
        card.setElevation(Ui.dp(this, 3));

        TextView plus = Ui.tv(this, "+", 56, Theme.cardInk(), true);
        plus.setGravity(Gravity.CENTER);
        plus.setBackground(Ui.circle(this, Theme.avatarTint()));
        card.addView(plus, new LinearLayout.LayoutParams(Ui.dp(this, 86), Ui.dp(this, 86)));

        TextView name = Ui.tv(this, "添加联系人", 26, Theme.cardInk(), true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Ui.dp(this, 12), 0, 0);
        card.addView(name, new LinearLayout.LayoutParams(-1, -2));

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (checkSelfPermission(Manifest.permission.READ_CONTACTS)
                        != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_PERM);
                    return;
                }
                startActivity(new Intent(HomeActivity.this, ContactPickerActivity.class));
            }
        });
        return card;
    }

    private void beginDrag(View card, Contact c) {
        // Walk up through the ScrollView: calling it on the scroll view itself does not stop the
        // scroll view's own onInterceptTouchEvent, which is what was cancelling the gesture.
        android.view.ViewParent vp = card.getParent();
        if (vp != null) vp.requestDisallowInterceptTouchEvent(true);
        android.util.Log.i("EldenDrag", "beginDrag " + c.name);
        if (Anim.off(this)) return;
        endDrag();
        dragSource = card;
        dragContact = c;
        card.setAlpha(0.25f);

        View ghost = contactCard(c);
        ghost.setAlpha(0.96f);
        ghost.setScaleX(1.05f);
        ghost.setScaleY(1.05f);
        ghost.setElevation(Ui.dp(this, 14));
        ghost.setClickable(false);
        ghost.setEnabled(false);

        int[] loc = new int[2];
        int[] rloc = new int[2];
        card.getLocationInWindow(loc);
        root.getLocationInWindow(rloc);
        dragX = loc[0] - rloc[0] + card.getWidth() / 2f;
        dragY = loc[1] - rloc[1] + card.getHeight() / 2f;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(card.getWidth(), card.getHeight());
        lp.leftMargin = Math.round(dragX - card.getWidth() / 2f);
        lp.topMargin = Math.round(dragY - card.getHeight() / 2f);
        root.addView(ghost, lp);
        dragGhost = ghost;
        ghost.setAlpha(0f);
        ghost.animate().alpha(0.96f).scaleX(1.05f).scaleY(1.05f).setDuration(120).start();
        card.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
    }

    private void moveDrag(float rawX, float rawY) {
        if (dragGhost == null || dragSource == null) return;
        int[] rloc = new int[2];
        root.getLocationInWindow(rloc);
        dragX = rawX - rloc[0];
        dragY = rawY - rloc[1];
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dragGhost.getLayoutParams();
        lp.leftMargin = Math.round(dragX - dragGhost.getWidth() / 2f);
        lp.topMargin = Math.round(dragY - dragGhost.getHeight() / 2f);
        dragGhost.setLayoutParams(lp);
    }

    private void endDrag() {
        android.util.Log.i("EldenDrag", "endDrag src=" + (dragSource != null));
        View src = dragSource;
        View ghost = dragGhost;
        Contact moving = dragContact;
        dragSource = null;
        dragGhost = null;
        dragContact = null;
        if (dragSource != null) {
            android.view.ViewParent vp2 = dragSource.getParent();
            if (vp2 != null) vp2.requestDisallowInterceptTouchEvent(false);
        }
        if (src != null) src.animate().alpha(1f).setDuration(120).start();
        if (ghost != null) {
            ghost.animate().alpha(0f).setDuration(120).withEndAction(new Runnable() {
                @Override public void run() {
                    try {
                        root.removeView(ghost);
                    } catch (Throwable ignored) {
                    }
                }
            }).start();
        }
        if (moving == null || shown == null || shown.isEmpty()) return;

        int from = -1;
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i) == moving) {
                from = i;
                break;
            }
        }
        if (from < 0) return;

        int[] rloc = new int[2];
        root.getLocationInWindow(rloc);
        float cx = dragX;
        float cy = dragY;
        int best = from;
        float bestD = Float.MAX_VALUE;
        int[] loc = new int[2];
        for (int r = 0; r < grid.getChildCount(); r++) {
            View row = grid.getChildAt(r);
            if (!(row instanceof LinearLayout)) continue;
            int col = 0;
            for (int k = 0; k < ((LinearLayout) row).getChildCount(); k++) {
                View cell = ((LinearLayout) row).getChildAt(k);
                if (cell instanceof View && cell.getLayoutParams() instanceof LinearLayout.LayoutParams
                        && ((LinearLayout.LayoutParams) cell.getLayoutParams()).weight > 0
                        && cell.getWidth() > 0) {
                    cell.getLocationInWindow(loc);
                    float dx = loc[0] - rloc[0] + cell.getWidth() / 2f - cx;
                    float dy = loc[1] - rloc[1] + cell.getHeight() / 2f - cy;
                    float d = dx * dx + dy * dy;
                    int idx = r * 2 + col;
                    if (idx < shown.size() && d < bestD) {
                        bestD = d;
                        best = idx;
                    }
                    col++;
                }
            }
        }
        if (best == from) return;
        java.util.List<Contact> order = new ArrayList<>(shown);
        Contact c = order.remove(from);
        order.add(Math.max(0, Math.min(order.size(), best)), c);
        Prefs.setContacts(this, order);
        fillGrid();
    }

    private View contactCard(final Contact c) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);

        Glass.apply(card, 24, Theme.glassTint());
        card.setMinimumHeight(Ui.dp(this, 186));
        card.setElevation(Ui.dp(this, 2));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 14));
        card.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                beginDrag(v, c);
                return true;
            }
        });
        card.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (dragSource != v) return false;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_MOVE:
                        moveDrag(e.getRawX(), e.getRawY());
                        return true;
                    case MotionEvent.ACTION_UP:
                        android.util.Log.i("EldenDrag", "ACTION_UP");
                        endDrag();
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        android.util.Log.i("EldenDrag", "ACTION_CANCEL");
                        endDrag();
                        return true;
                }
                return false;
            }
        });
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (dragSource != null) return;
                Say.say(HomeActivity.this, c.name);
                Intent i = new Intent(HomeActivity.this, ContactDetailActivity.class);
                i.putExtra("name", c.name);
                i.putExtra("number", c.number);
                if (Anim.fine(HomeActivity.this)) {
                    int[] loc = new int[2];
                    v.getLocationOnScreen(loc);
                    i.putExtra("src", new int[]{loc[0], loc[1], v.getWidth(), v.getHeight()});
                    startActivity(i);
                    overridePendingTransition(0, 0);
                } else {
                    startActivity(i);
                }
            }
        });

        String label = c.label();
        TextView av = Ui.tv(this, label, Ui.nameSize(label, 42), Theme.cardInk(), true);
        av.setGravity(Gravity.CENTER);
        av.setBackground(Ui.circle(this, Theme.avatarTint()));
        Theme.setShadow(av, 7, 1, 0x99000000);
        card.addView(av, new LinearLayout.LayoutParams(Ui.dp(this, 86), Ui.dp(this, 86)));

        TextView name = Ui.tv(this, label, 28, colorCardInk, true);
        name.setGravity(Gravity.CENTER);
        Theme.setShadow(name, 8, 1, 0x99000000);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = Ui.dp(this, 12);
        card.addView(name, nlp);

        TextView num = Ui.tv(this, c.number, 21, colorCardSoft, false);
        num.setGravity(Gravity.CENTER);
        Theme.setShadow(num, 7, 1, 0x99000000);
        num.setMaxLines(1);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = Ui.dp(this, 5);
        card.addView(num, plp);
        return card;
    }

    // ------------------------------------------------------------ dialer page

    private void buildDialerPage() {
        dialerPage = new FrameLayout(this);
        dialerPage.setVisibility(View.GONE);
        root.addView(dialerPage, new FrameLayout.LayoutParams(-1, -1));

        View dialerGlass = new View(this);
        Glass.applyTop(dialerGlass, 34, Theme.glassTintStrong());
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(-1, -1);
        glp.topMargin = Ui.dp(this, 132);
        glp.leftMargin = 0;
        glp.rightMargin = 0;
        glp.bottomMargin = 0;
        dialerPage.addView(dialerGlass, glp);

        LinearLayout col = new LinearLayout(this);
        dialerCol = col;
        col.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams colp = new FrameLayout.LayoutParams(-1, -1);
        colp.topMargin = Ui.dp(this, 160);
        dialerPage.addView(col, colp);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(header, new LinearLayout.LayoutParams(-1, -2));

        header.addView(backButton(new View.OnClickListener() {
            @Override public void onClick(View v) {
                closeDialer(true);
            }
        }), new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));

        TextView title = Ui.tv(this, "拨号", 34, colorInk, true);
        Theme.titleShadow(title);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.leftMargin = Ui.dp(this, 18);
        header.addView(title, tlp);

        dialNumber = Ui.tv(this, "", 40, 0xFF17231F, true);
        Theme.setShadow(dialNumber, 8, 1, 0x99000000);
        dialNumber.setGravity(Gravity.CENTER);
        dialNumber.setSingleLine(true);
        dialNumber.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 74));
        nlp.topMargin = Ui.dp(this, 10);
        col.addView(dialNumber, nlp);

        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        col.addView(pad, new LinearLayout.LayoutParams(-1, 0, 1f));

        String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"", "0", ""}};
        for (String[] rowKeys : keys) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            pad.addView(row, new LinearLayout.LayoutParams(-1, 0, 1f));
            for (String k : rowKeys) {
                row.addView(keyView(k), new LinearLayout.LayoutParams(0, -1, 1f));
            }
        }

        FrameLayout actions = new FrameLayout(this);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 96));
        alp.topMargin = Ui.dp(this, 12);
        col.addView(actions, alp);

        dialCallButton = Ui.tv(this, "拨打", 38, Color.WHITE, true);
        dialCallButton.setGravity(Gravity.CENTER);
        dialCallButton.setBackground(Ui.shape(this, 0xFF0D9274, 26));
        FrameLayout.LayoutParams clp2 = new FrameLayout.LayoutParams(Ui.dp(this, 148), Ui.dp(this, 88),
                Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        actions.addView(dialCallButton, clp2);
        dialCallButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                placeCall(dialNumber.getText().toString());
            }
        });

        TextView del = Ui.tv(this, "删除", 18, 0xFFFFFFFF, true);
        del.setGravity(Gravity.CENTER);
        Glass.apply(del, 20, 0xFFC64D3B);
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 40),
                Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL);
        actions.addView(del, dlp);
        del.setTranslationX(Ui.dp(this, 138));
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String s = dialNumber.getText().toString();
                if (!s.isEmpty()) {
                    dialNumber.setText(s.substring(0, s.length() - 1));
                    updateDialButton();
                }
            }
        });

        updateDialButton();
    }

    private View keyView(final String key) {
        FrameLayout cell = new FrameLayout(this);
        if (key.isEmpty()) return cell;
        final TextView tv = Ui.tv(this, key, 42, 0xFF17231F, true);
        tv.setGravity(Gravity.CENTER);
        Glass.apply(tv, 39, 0xE6FFFFFF);
        tv.setElevation(Ui.dp(this, 2));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(this, 82), Ui.dp(this, 82),
                Gravity.CENTER);
        cell.addView(tv, lp);
        cell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String s = dialNumber.getText().toString();
                if (s.length() < 20) {
                    dialNumber.setText(s + key);
                    updateDialButton();
                    Say.sayQueued(HomeActivity.this, key);
                }
            }
        });
        return cell;
    }

    private void updateDialButton() {
        if (dialCallButton == null) return;
        int len = dialNumber.getText().length();
        float size = 40f;
        if (len > 11) {
            size = Math.max(22f, 40f * 11f / len);
        }
        dialNumber.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
        dialCallButton.setAlpha(1f);
        dialCallButton.setTextColor(0xFFFFFFFF);
    }

    private void openDialer(String prefill) {
        if (dialerOpen) {
            if (prefill != null) {
                dialNumber.setText(prefill);
                updateDialButton();
            }
            return;
        }
        dialerOpen = true;
        if (prefill != null) {
            dialNumber.setText(prefill);
        }
        updateDialButton();
        if (contactsPage.getVisibility() == View.VISIBLE) contactsPage.setVisibility(View.INVISIBLE);
        homePage.setVisibility(View.INVISIBLE);
        dialerPage.setVisibility(View.VISIBLE);
        dialerPage.setTranslationY(dialerPage.getHeight() > 0 ? dialerPage.getHeight()
                : getResources().getDisplayMetrics().heightPixels);
        boolean fine = Anim.fine(this);
        dialerPage.setAlpha(1f);
        dialerPage.animate().translationY(0).setDuration(fine ? Anim.dur(this, 300) : 240)
                .setInterpolator(Anim.DECEL).withEndAction(new Runnable() {
                    @Override public void run() {
                        dialerPage.setTranslationY(0);
                    }
                }).start();
        dialerPage.postDelayed(new Runnable() {
            @Override public void run() {
                if (dialerOpen) dialerPage.setTranslationY(0);
                android.util.Log.i("EldenDbg", "dialer top=" + dialerPage.getTop() + " ty=" + dialerPage.getTranslationY()
                        + " h=" + dialerPage.getHeight() + " dark=" + Theme.dark + " rootH=" + root.getHeight() + " b=" + Glass.hasBlur());
            }
        }, 420);
        hideSystemBars();
        applyStatusBar();
    }

    private void closeDialer(boolean animate) {
        if (!dialerOpen) return;
        dialerOpen = false;
        applyStatusBar();
        if (animate) {
            dialerPage.animate().translationY(dialerPage.getHeight())
                    .setInterpolator(Anim.ACCEL)
                    .setDuration(Anim.fine(this) ? Anim.dur(this, 260) : 200)
                    .withEndAction(new Runnable() {
                        @Override public void run() {
                            dialerPage.setVisibility(View.GONE);
                            if (page == 0) homePage.setVisibility(View.VISIBLE);
                            else contactsPage.setVisibility(View.VISIBLE);
                        }
                    }).start();
        } else {
            dialerPage.setVisibility(View.GONE);
            if (page == 0) homePage.setVisibility(View.VISIBLE);
            else contactsPage.setVisibility(View.VISIBLE);
        }
    }

    private void placeCall(String number) {
        if (number == null || number.trim().isEmpty()) return;
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, REQ_PERM);
            toast("需要电话权限才能拨号");
            return;
        }
        Uri uri = Uri.parse("tel:" + Uri.encode(number.trim()));
        Intent i = new Intent(Intent.ACTION_CALL, uri);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
            closeDialer(false);
            showPage(0, false);
        } catch (Throwable t) {
            toast("无法拨号");
        }
    }

    // ---------------------------------------------------------- page switching

    /** Home leaves: the info column flies up; the dock is never left hanging around. */
    private void homeExit(boolean animate) {
        if (dockShown) setDockShown(false, false);
        if (!animate) return;
        float h = root.getHeight() > 0 ? root.getHeight() : Ui.dp(this, 900);
        if (Anim.fine(this)) {
            if (homeInfo != null) {
                homeInfo.animate().translationY(-h * 0.55f).alpha(0f)
                        .setDuration(Anim.dur(this, 280)).setInterpolator(Anim.ACCEL).start();
            }
        } else if (!Anim.off(this)) {
            if (homeInfo != null) homeInfo.animate().alpha(0f).setDuration(180).start();
        }
    }

    private void homeEnter(boolean animate) {
        float h = root.getHeight() > 0 ? root.getHeight() : Ui.dp(this, 900);
        if (dockShown) setDockShown(false, false);
        if (!animate || Anim.off(this)) {
            if (homeInfo != null) { homeInfo.setTranslationY(0); homeInfo.setAlpha(1f); }
            return;
        }
        if (homeInfo != null) {
            homeInfo.setTranslationY(-h * 0.55f);
            homeInfo.setAlpha(0f);
        }
        int d = Anim.fine(this) ? 340 : 200;
        if (homeInfo != null) {
            homeInfo.animate().translationY(0).alpha(1f).setDuration(d)
                    .setInterpolator(Anim.DECEL).start();
        }
    }

    private void showPage(int target, boolean animate) {
        if (target == page) return;
        int w = root.getWidth() > 0 ? root.getWidth() : getResources().getDisplayMetrics().widthPixels;
        if (target == 1) {
            homeExit(animate);
            contactsPage.setVisibility(View.VISIBLE);
            contactsPage.setTranslationX(animate ? w : 0);
            if (animate && Anim.fine(this)) {
                contactsPage.setAlpha(0.55f);
                contactsPage.animate().translationX(0).alpha(1f).setDuration(Anim.dur(this, 340))
                        .setInterpolator(Anim.DECEL)
                        .withEndAction(new Runnable() {
                            @Override public void run() {
                                homePage.setVisibility(View.INVISIBLE);
                            }
                        }).start();
            } else if (animate) {
                contactsPage.animate().translationX(0).setDuration(240)
                        .setInterpolator(Anim.DECEL)
                        .withEndAction(new Runnable() {
                            @Override public void run() {
                                homePage.setVisibility(View.INVISIBLE);
                            }
                        }).start();
            } else {
                homePage.setVisibility(View.INVISIBLE);
            }
        } else {
            homePage.setVisibility(View.VISIBLE);
            homeEnter(animate);
            if (animate) {
                boolean fine = Anim.fine(this);
                contactsPage.animate().translationX(w).alpha(fine ? 0.6f : 1f)
                        .setDuration(fine ? Anim.dur(this, 300) : 200)
                        .setInterpolator(Anim.DECEL)
                        .withEndAction(new Runnable() {
                            @Override public void run() {
                                contactsPage.setVisibility(View.GONE);
                                contactsPage.setAlpha(1f);
                            }
                        }).start();
            } else {
                contactsPage.setTranslationX(w);
                contactsPage.setVisibility(View.GONE);
            }
        }
        page = target;
        hideSystemBars();
        applyStatusBar();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        // While a card is being dragged the activity owns the gesture, so a scroll view or a
        // system drag shadow cannot cancel it halfway through.
        if (dragGhost != null) {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_MOVE) {
                moveDrag(ev.getRawX(), ev.getRawY());
                return true;
            }
            if (a == MotionEvent.ACTION_UP) {
                android.util.Log.i("EldenDrag", "UP at activity level");
                endDrag();
                return true;
            }
            if (a == MotionEvent.ACTION_CANCEL) {
                return true;
            }
        }
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            downY = ev.getY();
            downTime = System.currentTimeMillis();
            downBar = page == 0 && !dialerOpen
                    && ev.getY() > root.getHeight() - Ui.dp(this, 96);
            if (dockShown && page == 0 && !dialerOpen && !inDock(ev)) {
                setDockShown(false, true);
            }
        } else if (ev.getActionMasked() == MotionEvent.ACTION_UP && !dialerOpen) {
            float dx = ev.getX() - downX;
            float dy = ev.getY() - downY;
            long dt = System.currentTimeMillis() - downTime;
            int threshold = Ui.dp(this, 80);
            if (dt < 700 && Math.abs(dx) > threshold && Math.abs(dx) > Math.abs(dy) * 1.6f) {
                if (dx < 0 && page == 0) {
                    Say.sayLater(this, "联系人", 260);
                    showPage(1, true);
                } else if (dx > 0 && page == 1) {
                    showPage(0, true);
                }
            } else if (page == 0 && downBar && dy < -Ui.dp(this, 30) && !dockShown) {
                setDockShown(true, true);
                hideSystemBars();
                ui.postDelayed(new Runnable() { @Override public void run() { hideSystemBars(); } }, 500);
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void onBackPressed() {
        if (dialerOpen) {
            closeDialer(true);
            return;
        }
        if (page == 1) {
            showPage(0, true);
            return;
        }
        // On the home page: stay here, never leave the elder's desk.
    }

    // --------------------------------------------------------------- lifecycle

    private void refreshColors() {
        colorInk = Theme.ink();
        colorSoft = Theme.inkSoft();
        colorPanelInk = Theme.panelInk();
        colorPanelSoft = Theme.panelInkSoft();
        colorCardInk = Theme.cardInk();
        colorCardSoft = Theme.cardInkSoft();
        colorMintDeep = getColor(R.color.mint_deep);
        colorCard = Theme.cardFallback();
        colorAvatar = Theme.avatarBg();
    }

    private void applyWallpaper() {
        if (wall != null) {
            Glass.Wall.applyTo(wall, Theme.dark, Prefs.wallCustom(this));
        }
        if (wallScrim != null) {
            boolean custom = !Prefs.wallCustom(this).isEmpty();
            // Native wallpaper is never dimmed; only an imported photo gets a veil in dark mode.
            wallScrim.setBackgroundColor(custom ? Theme.wallScrim() : 0x00000000);
        }
        Glass.prepare(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean wasDark = Theme.dark;
        Theme.resolve(this);
        if (wasDark != Theme.dark) {
            recreate();
            return;
        }
        refreshColors();
        applyWallpaper();
        if (dockShown) setDockShown(false, false);
        Glass.whenReady(new Glass.Listener() {
            @Override public void onGlassReady() {
                if (root != null) root.invalidate();
            }
        });
        hideSystemBars();
        if (page != 0 || dialerOpen) {
            // coming back from another app: keep the last page
        }
        checkLauncher();
        Prefs.clearLeave(this);
        if (page == 1) fillGrid();
        Kiosk.enforceHome(this);
        if (Prefs.lockTask(this)) {
            Kiosk.apply(this);
        } else if (Kiosk.isLocked(this)) {
            Kiosk.park(this);
        }
        Weather.refresh(this, new Weather.Cb() {
            @Override public void onWeather(String line1, String line2) {
                applyWeather(line1, line2);
            }
        });
        updateDate();
        ui.removeCallbacks(dateTick);
        ui.postDelayed(dateTick, 60_000L);
        registerBattery();
        refreshBill();
        App.setBillListener(new Runnable() {
            @Override public void run() {
                refreshBill();
            }
        });
        if (!contactsLoaded) loadContactsAsync();
    }

    private void refreshBill() {
        if (billView == null) return;
        String line = Prefs.billLine(this);
        if (line == null) line = "";
        String label = "话费余额";
        String num = "";
        if (!line.isEmpty()) {
            if (line.contains("本月已用")) label = "本月已用";
            else if (!line.contains("余额")) label = "话费";
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("[0-9]+(?:\\.[0-9]+)?").matcher(line);
            if (m.find()) num = m.group();
        }
        String note = Prefs.billDelta(this) ? Prefs.billNote(this) : "";
        long now = System.currentTimeMillis();
        if (note != null && !note.isEmpty()) {
            if (!Prefs.billNoteSeen(this)) {
                Prefs.setBillNoteSeen(this, true);
                Prefs.setBillNoteTs(this, now);
            } else if (now - Prefs.billNoteTs(this) >= 10_000L) {
                note = "";
            }
        }
        long age = Math.max(0, now - Prefs.billNoteTs(this));
        boolean showNote = note != null && !note.isEmpty() && age < 10_000L;
        if (billLabel != null) billLabel.setText(label);
        if (num.isEmpty()) {
            billView.setText("—");
        } else {
            android.text.SpannableString span = new android.text.SpannableString(num + "元");
            span.setSpan(new android.text.style.RelativeSizeSpan(0.58f), num.length(), num.length() + 1, 0);
            billView.setText(span);
        }
        if (billSub != null) {
            if (showNote) {
                billSub.setText(note);
                billSub.setVisibility(View.VISIBLE);
            } else {
                billSub.setVisibility(View.GONE);
            }
        }
        if (billNoteHandler == null) billNoteHandler = new Handler(getMainLooper());
        billNoteHandler.removeCallbacksAndMessages(null);
        if (showNote) {
            billNoteHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    refreshBill();
                }
            }, 10_000L - age);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(dateTick);
        App.setBillListener(null);
        if (batteryRx != null) {
            try {
                unregisterReceiver(batteryRx);
            } catch (Throwable ignored) {
            }
            batteryRx = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ui.removeCallbacksAndMessages(null);
    }

    private void registerBattery() {
        if (batteryRx != null) return;
        batteryRx = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (level >= 0 && scale > 0) {
                    int pct = level * 100 / scale;
                    int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                    if (batteryView != null) batteryView.setText(pct + "%");
                    if (batterySub != null) batterySub.setText(plugged != 0 ? "充电中" : "");
                }
            }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(batteryRx, f);
    }

    private void updateDate() {
        if (dateView == null) return;
        Date now = new Date();
        SimpleDateFormat f = new SimpleDateFormat("M月d日 EEE", Locale.CHINA);
        String lunar = Lunar.label(now);
        dateView.setText(f.format(now) + (lunar.isEmpty() ? "" : " · " + lunar));
    }

    /** Splits "汉中 · 汉台   0°   小雪" / "今日 1°~4°  空气良" into the two small cards' lines. */
    private void applyWeather(String line1, String line2) {
        if (weatherBig == null) return;
        String city = "";
        String big = "";
        if (line1 != null) {
            int deg = line1.indexOf('°');
            if (deg > 0) {
                int i = deg;
                while (i > 0 && (Character.isDigit(line1.charAt(i - 1)) || line1.charAt(i - 1) == '-')) i--;
                city = line1.substring(0, i).trim();
                big = line1.substring(i).trim().replaceAll("\\s+", " ");
            } else {
                big = line1.trim();
            }
        }
        weatherCity.setText(city.isEmpty() ? "天气" : city);
        weatherBig.setText(big.isEmpty() ? "--°" : big);
        weatherSub.setText(line2 == null ? "" : line2.trim().replaceAll("\\s+", " "));
    }

    private void checkLauncher() {
        if (banner == null) return;
        boolean home = isDefaultLauncher();
        banner.setVisibility(home ? View.GONE : View.VISIBLE);
        if (!home) banner.setText("桌面被切换了 · 点这里恢复");
    }

    private boolean isDefaultLauncher() {
        try {
            // ColorOS: the home role can be held by us while resolveActivity still reports the
            // stock launcher, so trust the role first.
            android.app.role.RoleManager rm =
                    (android.app.role.RoleManager) getSystemService(Context.ROLE_SERVICE);
            if (rm != null && rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) return true;
        } catch (Throwable ignored) {
        }
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null && ri.activityInfo != null
                    && getPackageName().equals(ri.activityInfo.packageName);
        } catch (Throwable t) {
            return true;
        }
    }

    private void openHomeSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Throwable t2) {
                toast("请到 设置 → 应用 → 默认应用 里把桌面改回来");
            }
        }
    }

    private void ensurePermissions() {
        String[] want = {Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS,
                Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS};
        List<String> need = new ArrayList<>();
        for (String p : want) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) need.add(p);
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!need.isEmpty()) {
            requestPermissions(need.toArray(new String[0]), REQ_PERM);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] result) {
        super.onRequestPermissionsResult(code, perms, result);
        if (code == REQ_PERM) {
            contactsLoaded = false;
            loadContactsAsync();
        }
    }

    private void startGuard() {
        try {
            startForegroundService(new Intent(this, GuardService.class));
        } catch (Throwable ignored) {
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
