package com.elden.desktop;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Caregiver settings: long press the clock on the home page. */
public class HiddenSettingsActivity extends Activity {

    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        Say.sayLater(this, "点击左上角返回", 700);
        super.onCreate(b);
        Theme.resolve(this);
        getWindow().setDecorFitsSystemWindows(false);
        final FrameLayout root = new FrameLayout(this);
        Glass.background(root, Theme.dark);
        setContentView(root);

        final LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 6));
        col.addView(header, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout back = new FrameLayout(this);
        Glass.apply(back, 18, Theme.glassTintStrong());
        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_arrow_back);
        arrow.setColorFilter(Theme.pageInk());
        back.addView(arrow, new FrameLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28), Gravity.CENTER));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                finish();
            }
        });
        header.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 60), Ui.dp(this, 60)));

        TextView title = Ui.tv(this, "设置", 40, Theme.pageInk(), true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.leftMargin = Ui.dp(this, 16);
        header.addView(title, tlp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        col.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(Ui.dp(this, 22), Ui.dp(this, 8), Ui.dp(this, 22), Ui.dp(this, 30));
        scroll.addView(list, new LinearLayout.LayoutParams(-1, -2));

        buildRows();

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                col.setPadding(0, bars.top, 0, bars.bottom);
                return insets;
            }
        });
        root.requestApplyInsets();
    }

    private boolean notifAccessGranted() {
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                return nm.isNotificationListenerAccessGranted(
                        new android.content.ComponentName(this, BillNotifService.class));
            }
        } catch (Throwable ignored) {
        }
        try {
            android.content.ComponentName me = new android.content.ComponentName(this,
                    BillNotifService.class);
            String flat = android.provider.Settings.Secure.getString(getContentResolver(),
                    "enabled_notification_listeners");
            return flat != null && flat.contains(me.flattenToString());
        } catch (Throwable t) {
            return false;
        }
    }

    private String maxCallSubtitle() {
        int m = Prefs.maxCallMinutes(this);
        return m == 0 ? "不限制" : "超过 " + m + " 分钟自动挂断";
    }

    private void buildRows() {
        list.removeAllViews();
        final int count = Prefs.contacts(this).size();

        row("选择显示的联系人", count == 0 ? "显示全部联系人" : "已选 " + count + " 人", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HiddenSettingsActivity.this, ContactPickerActivity.class));
            }
        });

        boolean overlay = Settings.canDrawOverlays(this);
        row("悬浮「返回页面」按钮", overlay ? "已允许" : "未允许 · 点此开启", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Settings.canDrawOverlays(HiddenSettingsActivity.this)) {
                    Toast.makeText(HiddenSettingsActivity.this, "已允许", Toast.LENGTH_SHORT).show();
                    buildRows();
                    return;
                }
                try {
                    Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Throwable t) {
                    Toast.makeText(HiddenSettingsActivity.this, "请在系统设置中允许悬浮窗", Toast.LENGTH_LONG).show();
                }
            }
        });

        int mode = Prefs.themeMode(this);
        String modeText = mode == Theme.LIGHT ? "浅色" : (mode == Theme.DARK ? "深色" : "跟随系统");
        row("显示模式", Prefs.autoSun(this) ? "随日出日落 · 现在" + (Theme.dark ? "深色" : "浅色") : modeText,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        final String[] items = {"跟随系统", "浅色", "深色"};
                        new AlertDialog.Builder(HiddenSettingsActivity.this)
                                .setTitle("显示模式")
                                .setSingleChoiceItems(items, Prefs.themeMode(HiddenSettingsActivity.this),
                                        new android.content.DialogInterface.OnClickListener() {
                                            @Override public void onClick(android.content.DialogInterface d, int which) {
                                                Prefs.setThemeMode(HiddenSettingsActivity.this, which);
                                                Prefs.setAutoSun(HiddenSettingsActivity.this, false);
                                                d.dismiss();
                                                restartHome();
                                            }
                                        })
                                .setNegativeButton("取消", null)
                                .show();
                    }
                });

        row("随日出日落切换", Prefs.autoSun(this) ? "已开启 · 天亮浅色，天黑深色" : "已关闭 · 点此开启",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Prefs.setAutoSun(HiddenSettingsActivity.this, !Prefs.autoSun(HiddenSettingsActivity.this));
                        restartHome();
                    }
                });

        final String wallCustom = Prefs.wallCustom(this);
        int themeIdx = Prefs.wallIndex(this);
        String wallLabel;
        if (!wallCustom.isEmpty()) wallLabel = "相册照片";
        else if (themeIdx >= 0 && themeIdx < Walls.count()) wallLabel = "主题 · " + Walls.NAMES[themeIdx];
        else wallLabel = "原生壁纸";

        row("壁纸", wallLabel, new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String[] items = new String[Walls.count() + 2];
                items[0] = "原生壁纸";
                for (int i = 0; i < Walls.count(); i++) items[i + 1] = "主题 · " + Walls.NAMES[i];
                items[items.length - 1] = "从相册选择";
                int cur = Prefs.wallIndex(HiddenSettingsActivity.this);
                int checked = cur >= 0 && cur < Walls.count() ? cur + 1 : 0;
                new AlertDialog.Builder(HiddenSettingsActivity.this)
                        .setTitle("壁纸")
                        .setSingleChoiceItems(items, checked, new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int which) {
                                if (which == items.length - 1) {
                                    d.dismiss();
                                    pickWallpaper();
                                } else if (which == 0) {
                                    Prefs.setWallCustom(HiddenSettingsActivity.this, "");
                                    Prefs.setWallIndex(HiddenSettingsActivity.this, -1);
                                    Glass.prepare(HiddenSettingsActivity.this);
                                    d.dismiss();
                                    restartHome();
                                } else {
                                    Prefs.setWallCustom(HiddenSettingsActivity.this, "");
                                    Prefs.setWallIndex(HiddenSettingsActivity.this, which - 1);
                                    Glass.prepare(HiddenSettingsActivity.this);
                                    d.dismiss();
                                    restartHome();
                                }
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });

        row("每日随机壁纸", Prefs.wallDaily(this)
                        ? "已开启 · 每天凌晨 4 点换一张"
                        : "已关闭 · 点此开启，每天凌晨 4 点自动换",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !Prefs.wallDaily(HiddenSettingsActivity.this);
                        Prefs.setWallDaily(HiddenSettingsActivity.this, on);
                        Prefs.setWallDailyDay(HiddenSettingsActivity.this, 0);
                        if (on) {
                            Prefs.setWallCustom(HiddenSettingsActivity.this, "");
                            Walls.rotateIfNeeded(HiddenSettingsActivity.this);
                        }
                        Glass.prepare(HiddenSettingsActivity.this);
                        Toast.makeText(HiddenSettingsActivity.this,
                                on ? "已开启 · 每天凌晨 4 点自动换壁纸" : "已关闭", Toast.LENGTH_SHORT).show();
                        restartHome();
                    }
                });

        int anim = Prefs.anim(this);
        row("动画", anim == Anim.OFF ? "关闭 · 直接切换" : (anim == Anim.STOCK ? "原生" : "精致"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        final String[] items = {"精致", "原生", "关闭"};
                        final int[] vals = {Anim.FINE, Anim.STOCK, Anim.OFF};
                        int cur = 0;
                        for (int i = 0; i < vals.length; i++) if (vals[i] == Prefs.anim(HiddenSettingsActivity.this)) cur = i;
                        new AlertDialog.Builder(HiddenSettingsActivity.this)
                                .setTitle("动画")
                                .setSingleChoiceItems(items, cur, new android.content.DialogInterface.OnClickListener() {
                                    @Override public void onClick(android.content.DialogInterface d, int which) {
                                        Prefs.setAnim(HiddenSettingsActivity.this, vals[which]);
                                        d.dismiss();
                                        buildRows();
                                    }
                                })
                                .setNegativeButton("取消", null)
                                .show();
                    }
                });

        boolean autoBill = Prefs.autoBill(this);
        String billLine = Prefs.billLine(this);
        String billSub;
        if (!autoBill) {
            billSub = "已关闭 · 点此开启";
        } else if (billLine.isEmpty()) {
            billSub = "每次挂断后给 10086 发 ye 查询";
        } else {
            billSub = "每次挂断后查询 · " + billLine;
        }
        row(autoBill ? "自动查询话费" : "自动查询话费（已关闭）", billSub,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String toggle = Prefs.autoBill(HiddenSettingsActivity.this) ? "关闭自动查询" : "开启自动查询";
                        new AlertDialog.Builder(HiddenSettingsActivity.this)
                                .setTitle("话费查询")
                                .setItems(new String[]{"立即发 ye 查询一次", toggle}, new android.content.DialogInterface.OnClickListener() {
                                    @Override public void onClick(android.content.DialogInterface d, int which) {
                                        if (which == 0) {
                                            BalanceQuery.manual(HiddenSettingsActivity.this);
                                            Toast.makeText(HiddenSettingsActivity.this, "已发送，稍等回复", Toast.LENGTH_SHORT).show();
                                        } else {
                                            Prefs.setAutoBill(HiddenSettingsActivity.this, !Prefs.autoBill(HiddenSettingsActivity.this));
                                        }
                                        buildRows();
                                    }
                                })
                                .show();
                    }
                });

        boolean silence = Prefs.silenceHangup(this);
        int sec = Prefs.silenceSeconds(this);
        row("静音自动挂断", silence ? "通话静音 " + sec + " 秒后直接挂断（电源键熄屏也会挂断）" : "已关闭 · 点此开启",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        final String[] items = {"静音 30 秒", "静音 60 秒", "静音 90 秒",
                                Prefs.silenceHangup(HiddenSettingsActivity.this) ? "关闭此功能" : "开启此功能"};
                        new AlertDialog.Builder(HiddenSettingsActivity.this)
                                .setTitle("静音自动挂断")
                                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                                    @Override public void onClick(android.content.DialogInterface d, int which) {
                                        if (which == 3) {
                                            Prefs.setSilenceHangup(HiddenSettingsActivity.this,
                                                    !Prefs.silenceHangup(HiddenSettingsActivity.this));
                                        } else {
                                            int[] secs = {5, 30, 60, 90};
                                            Prefs.setSilenceSeconds(HiddenSettingsActivity.this, secs[which]);
                                            Prefs.setSilenceHangup(HiddenSettingsActivity.this, true);
                                        }
                                        buildRows();
                                    }
                                })
                                .show();
                    }
                });

        boolean screen = Prefs.screenHangup(this);
        row("电源键挂断", screen ? "通话中按电源键熄屏 = 直接挂断" : "已关闭 · 点此开启",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Prefs.setScreenHangup(HiddenSettingsActivity.this,
                                !Prefs.screenHangup(HiddenSettingsActivity.this));
                        buildRows();
                    }
                });

        boolean phone = isDefaultDialer();
        row("最长通话", maxCallSubtitle(), new View.OnClickListener() {
            @Override public void onClick(View v) {
                final int[] mins = {0, 30, 60, 120};
                String[] names = {"不限制", "30 分钟", "60 分钟", "120 分钟"};
                new AlertDialog.Builder(HiddenSettingsActivity.this)
                        .setTitle("超过这个时长自动挂断")
                        .setItems(names, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setMaxCallMinutes(HiddenSettingsActivity.this, mins[which]);
                                buildRows();
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });

        row("夜间不播报", Prefs.quietEnabled(this)
                        ? "22:30 - 06:00 之间不播报（点此关闭）"
                        : "已关闭 · 全天都会播报",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Prefs.setQuietEnabled(HiddenSettingsActivity.this,
                                !Prefs.quietEnabled(HiddenSettingsActivity.this));
                        buildRows();
                    }
                });

        row("屏蔽话费短信通知",
                notifAccessGranted()
                        ? (Prefs.muteSmsNotif(this) ? "已开启 · 查完话费自动清掉通知" : "已关闭")
                        : "需要开启“通知使用权”，点这里去设置",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (!notifAccessGranted()) {
                            Prefs.allowLeave(HiddenSettingsActivity.this, 10);
                            try {
                                startActivity(new Intent(
                                        "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
                            } catch (Throwable t) {
                                android.widget.Toast.makeText(HiddenSettingsActivity.this, "请在系统设置里给本应用开启通知使用权", android.widget.Toast.LENGTH_LONG).show();
                            }
                            return;
                        }
                        Prefs.setMuteSmsNotif(HiddenSettingsActivity.this,
                                !Prefs.muteSmsNotif(HiddenSettingsActivity.this));
                        buildRows();
                    }
                });

        row("默认电话应用", phone ? "已设置" : "未设置 · 点此设置", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (isDefaultDialer()) {
                    Toast.makeText(HiddenSettingsActivity.this, "已是默认电话应用", Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    android.app.role.RoleManager rm = getSystemService(android.app.role.RoleManager.class);
                    if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_DIALER)) {
                        startActivityForResult(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_DIALER), 91);
                    } else {
                        Toast.makeText(HiddenSettingsActivity.this, "系统不支持，请在系统设置-应用-默认应用中设置", Toast.LENGTH_LONG).show();
                    }
                } catch (Throwable t) {
                    Toast.makeText(HiddenSettingsActivity.this, "请在系统设置-应用-默认应用中设置电话应用", Toast.LENGTH_LONG).show();
                }
            }
        });

        boolean owner = Kiosk.isOwner(this);
        boolean locked = Kiosk.isLocked(this);
        row("完全锁定本桌面", locked ? "已锁定 · 系统三键已隐藏" : (owner ? "未开启 · 老人按 Home 也能回来" : "未启用设备管理员"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        try {
                            Prefs.setLockTask(HiddenSettingsActivity.this, true);
                            Kiosk.apply(HiddenSettingsActivity.this);
                            Toast.makeText(HiddenSettingsActivity.this, Kiosk.lastError.isEmpty() ? "已锁定" : "锁定失败 " + Kiosk.lastError, Toast.LENGTH_LONG).show();
                        } catch (Throwable t) {
                            Toast.makeText(HiddenSettingsActivity.this,
                                    "锁定失败：" + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
                        }
                        buildRows();
                    }
                });

        row("解除锁定", "退出锁定模式", new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(HiddenSettingsActivity.this)
                        .setMessage("解除后老人可以切换到其他应用。确定吗？")
                        .setPositiveButton("解除", new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                try {
                                    Kiosk.release(HiddenSettingsActivity.this);
                                } catch (Throwable ignored) {
                                }
                                Toast.makeText(HiddenSettingsActivity.this, "已解除", Toast.LENGTH_SHORT).show();
                                buildRows();
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });

        row("默认桌面设置", isDefaultHome() ? "当前是本应用" : "当前不是本应用",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        // Prefer the system role dialog: on many ROMs it lists sideloaded launchers
                        // even when Settings > Home app only shows the stock one.
                        try {
                            android.app.role.RoleManager rm =
                                    (android.app.role.RoleManager) getSystemService(ROLE_SERVICE);
                            if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)
                                    && !rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) {
                                Prefs.allowLeave(HiddenSettingsActivity.this, 20);
                                startActivityForResult(
                                        rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME),
                                        REQ_ROLE_HOME);
                                return;
                            }
                        } catch (Throwable ignored) {
                        }
                        try {
                            Prefs.allowLeave(HiddenSettingsActivity.this, 20);
                            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
                        } catch (Throwable t) {
                            Toast.makeText(HiddenSettingsActivity.this, "请在系统设置中切换默认桌面",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });

        String vn;
        try {
            vn = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            vn = "1.2";
        }
        row("关于", "Elden Desktop " + vn + " · 包名 " + getPackageName(), null);

        row("打开系统设置", "给家里人调试手机用", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Prefs.allowLeave(HiddenSettingsActivity.this, 20);
                    Intent i = new Intent(Settings.ACTION_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Throwable t) {
                    Toast.makeText(HiddenSettingsActivity.this, "打不开系统设置", Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private boolean isDefaultHome() {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo r = getPackageManager().resolveActivity(i,
                    android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return r != null && r.activityInfo != null && getPackageName().equals(r.activityInfo.packageName);
        } catch (Throwable t) {
            return false;
        }
    }

    private void row(String title, String sub, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 20));
        Glass.apply(card, 24, 0x40000000);

        TextView t = Ui.tv(this, title, 30, Theme.pageInk(), true);
        card.addView(t, new LinearLayout.LayoutParams(-1, -2));

        TextView s = Ui.tv(this, sub, 21, Theme.pageInkSoft(), false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = Ui.dp(this, 6);
        card.addView(s, slp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(this, 12);
        list.addView(card, lp);

        if (click != null) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(click);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        buildRows();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) Ui.hideNav(this);
    }

    private boolean isDefaultDialer() {
        try {
            android.app.role.RoleManager rm = getSystemService(android.app.role.RoleManager.class);
            if (rm != null) return rm.isRoleHeld(android.app.role.RoleManager.ROLE_DIALER);
        } catch (Throwable ignored) {
        }
        try {
            return getPackageName().equals(
                    android.telecom.TelecomManager.class.cast(getSystemService(TELECOM_SERVICE)).getDefaultDialerPackage());
        } catch (Throwable t) {
            return false;
        }
    }

    private static final int REQ_PICK = 92;
    private static final int REQ_ROLE_HOME = 93;

    private void pickWallpaper() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            Prefs.allowLeave(this, 10);
            startActivityForResult(i, REQ_PICK);
        } catch (Throwable t) {
            try {
                startActivityForResult(new Intent(Intent.ACTION_PICK,
                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI), REQ_PICK);
            } catch (Throwable t2) {
                Toast.makeText(this, "这台手机没有相册", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void restartHome() {
        Intent i = new Intent(this, HomeActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        buildRows();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 91) buildRows();
        if (requestCode == REQ_PICK && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable ignored) {
            }
            Prefs.setWallCustom(this, uri.toString());
            Glass.prepare(this);
            restartHome();
        }
    }
}
