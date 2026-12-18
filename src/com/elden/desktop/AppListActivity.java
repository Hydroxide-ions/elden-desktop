package com.elden.desktop;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Every app on the phone, three to a row, big enough for old eyes. */
public class AppListActivity extends Activity {

    private LinearLayout grid;
    private int cellGap;

    @Override
    protected void onCreate(Bundle b) {
        Say.sayLater(this, "点击左上角返回", 700);
        super.onCreate(b);
        Theme.resolve(this);
        getWindow().setDecorFitsSystemWindows(false);

        FrameLayout root = new FrameLayout(this);
        Glass.background(root, Theme.dark);
        setContentView(root);

        final LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(this, 20), Ui.dp(this, 20), Ui.dp(this, 20), Ui.dp(this, 10));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, Ui.dp(this, 10));
        col.addView(header, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout back = new FrameLayout(this);
        back.setBackground(Ui.shape(this, Theme.backTint(), 20));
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

        TextView title = Ui.tv(this, "应用", 40, Theme.pageInk(), true);
        Theme.titleShadow(title);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.leftMargin = Ui.dp(this, 18);
        header.addView(title, tlp);

        ScrollView sv = new ScrollView(this);
        sv.setClipToPadding(false);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 20));
        sv.addView(grid, new LinearLayout.LayoutParams(-1, -2));

        cellGap = Ui.dp(this, 12);
        fill();

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                col.setPadding(Ui.dp(AppListActivity.this, 20), bars.top + Ui.dp(AppListActivity.this, 8),
                        Ui.dp(AppListActivity.this, 20), bars.bottom + Ui.dp(AppListActivity.this, 10));
                return insets;
            }
        });
        root.requestApplyInsets();
    }

    private void fill() {
        final PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(main, 0);
        List<ResolveInfo> apps = new ArrayList<>();
        for (ResolveInfo ri : found) {
            if (ri.activityInfo == null) continue;
            if (getPackageName().equals(ri.activityInfo.packageName)) continue;
            apps.add(ri);
        }
        final Collator zh = Collator.getInstance(Locale.CHINA);
        Collections.sort(apps, new Comparator<ResolveInfo>() {
            @Override public int compare(ResolveInfo a, ResolveInfo b) {
                return zh.compare(a.loadLabel(pm).toString(), b.loadLabel(pm).toString());
            }
        });

        if (apps.isEmpty()) {
            TextView empty = Ui.tv(this, "没有找到应用", 34, Theme.pageInkSoft(), false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 60), 0, 0);
            grid.addView(empty, new LinearLayout.LayoutParams(-1, -2));
            return;
        }

        for (int i = 0; i < apps.size(); i += 3) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.bottomMargin = cellGap;
            grid.addView(row, rlp);

            for (int j = 0; j < 3; j++) {
                int idx = i + j;
                if (idx < apps.size()) {
                    row.addView(cell(apps.get(idx)), new LinearLayout.LayoutParams(0, -2, 1f));
                } else {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                }
                if (j < 2) {
                    View gap = new View(this);
                    row.addView(gap, new LinearLayout.LayoutParams(cellGap, 1));
                }
            }
        }
    }

    private View cell(final ResolveInfo ri) {
        final PackageManager pm = getPackageManager();
        final String label = ri.loadLabel(pm).toString();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14));
        box.setBackground(Ui.shape(this, Theme.cardFallback(), 24));
        box.setElevation(Ui.dp(this, 3));

        ImageView iv = new ImageView(this);
        try {
            Drawable d = ri.loadIcon(pm);
            iv.setImageDrawable(d);
        } catch (Throwable ignored) {
        }
        box.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));

        TextView tv = Ui.tv(this, label, 18, Theme.pageInk(), true);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxLines(1);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = Ui.dp(this, 10);
        box.addView(tv, tlp);

        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setClassName(ri.activityInfo.packageName, ri.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                try {
                    Prefs.allowLeave(AppListActivity.this, 10);
                startActivity(i);
                } catch (Throwable t) {
                    Toast.makeText(AppListActivity.this, "打不开「" + label + "」", Toast.LENGTH_SHORT).show();
                }
            }
        });
        return box;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) Ui.hideNav(this);
    }
}
