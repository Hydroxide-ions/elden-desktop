package com.elden.desktop;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Tick the contacts that should appear on the home page. */
public class ContactPickerActivity extends Activity {

    private final List<Contact> all = new ArrayList<Contact>();
    private final List<Boolean> picked = new ArrayList<Boolean>();
    private Adapter adapter;
    private TextView saveButton;
    private TextView empty;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme.resolve(this);
        getWindow().setDecorFitsSystemWindows(false);
        FrameLayout root = new FrameLayout(this);
        Glass.background(root, Theme.dark);
        setContentView(root);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 10));
        col.addView(header, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout back = new FrameLayout(this);
        back.setBackground(Ui.shape(this, Theme.cardFallback(), 18));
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

        TextView title = Ui.tv(this, "选择联系人", 32, Theme.pageInk(), true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.leftMargin = Ui.dp(this, 16);
        header.addView(title, tlp);

        ListView listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(Ui.dp(this, 12));
        listView.setPadding(Ui.dp(this, 18), Ui.dp(this, 6), Ui.dp(this, 18), Ui.dp(this, 6));
        listView.setClipToPadding(false);
        col.addView(listView, new LinearLayout.LayoutParams(-1, 0, 1f));

        adapter = new Adapter();
        listView.setAdapter(adapter);

        empty = Ui.tv(this, "正在读取联系人…", 22, Theme.pageInkSoft(), false);
        empty.setGravity(Gravity.CENTER);
        root.addView(empty, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));

        saveButton = Ui.tv(this, "保存", 32, android.graphics.Color.WHITE, true);
        saveButton.setGravity(Gravity.CENTER);
        saveButton.setBackground(Ui.shape(this, getColor(R.color.mint_deep), 28));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 96));
        slp.leftMargin = Ui.dp(this, 22);
        slp.rightMargin = Ui.dp(this, 22);
        slp.bottomMargin = Ui.dp(this, 18);
        col.addView(saveButton, slp);
        saveButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                save();
            }
        });

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                col.setPadding(0, bars.top, 0, bars.bottom);
                return insets;
            }
        });
        root.requestApplyInsets();

        load();
    }

    private void load() {
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.READ_CONTACTS}, 77);
        }
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Contact> found = Contacts.loadAll(ContactPickerActivity.this);
                final List<Contact> chosen = Prefs.contacts(ContactPickerActivity.this);
                ui.post(new Runnable() {
                    @Override public void run() {
                        all.addAll(found);
                        for (Contact c : all) {
                            picked.add(isChosen(c, chosen) || (chosen.isEmpty() && all.size() <= 6));
                        }
                        if (found.isEmpty()) {
                            empty.setText("没有读到联系人\n请先允许「读取联系人」权限");
                        } else {
                            empty.setVisibility(View.GONE);
                        }
                        adapter.notifyDataSetChanged();
                        updateLabel();
                    }
                });
            }
        }).start();
    }

    private boolean isChosen(Contact c, List<Contact> chosen) {
        for (Contact x : chosen) {
            if (x.digits().equals(c.digits())) return true;
        }
        return false;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 77) load();
    }

    private void updateLabel() {
        int n = 0;
        for (Boolean b : picked) if (b) n++;
        saveButton.setText("保存（已选 " + n + " 人）");
    }

    private void save() {
        List<Contact> out = new ArrayList<Contact>();
        for (int i = 0; i < all.size(); i++) {
            if (picked.get(i)) out.add(all.get(i));
        }
        Prefs.setContacts(this, out);
        Toast.makeText(this, "已保存 " + out.size() + " 人", Toast.LENGTH_SHORT).show();
        finish();
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() {
            return all.size();
        }

        @Override public Object getItem(int i) {
            return all.get(i);
        }

        @Override public long getItemId(int i) {
            return i;
        }

        @Override public View getView(final int i, View reuse, ViewGroup parent) {
            LinearLayout row;
            TextView name;
            TextView number;
            FrameLayout check;
            TextView mark;
            if (reuse == null) {
                row = new LinearLayout(ContactPickerActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(Ui.dp(ContactPickerActivity.this, 22), Ui.dp(ContactPickerActivity.this, 16),
                        Ui.dp(ContactPickerActivity.this, 22), Ui.dp(ContactPickerActivity.this, 16));
                row.setBackground(Ui.shape(ContactPickerActivity.this, Theme.cardFallback(), 22));

                LinearLayout texts = new LinearLayout(ContactPickerActivity.this);
                texts.setOrientation(LinearLayout.VERTICAL);
                row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));

                name = Ui.tv(ContactPickerActivity.this, "", 28, Theme.cardInk(), true);
                name.setShadowLayer(Ui.dp(ContactPickerActivity.this, 8), 0, Ui.dp(ContactPickerActivity.this, 1), 0x99000000);
                texts.addView(name, new LinearLayout.LayoutParams(-1, -2));

                number = Ui.tv(ContactPickerActivity.this, "", 20, Theme.cardInkSoft(), false);
                number.setShadowLayer(Ui.dp(ContactPickerActivity.this, 7), 0, Ui.dp(ContactPickerActivity.this, 1), 0x99000000);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
                nlp.topMargin = Ui.dp(ContactPickerActivity.this, 4);
                texts.addView(number, nlp);

                check = new FrameLayout(ContactPickerActivity.this);
                row.addView(check, new LinearLayout.LayoutParams(Ui.dp(ContactPickerActivity.this, 56),
                        Ui.dp(ContactPickerActivity.this, 56)));

                mark = Ui.tv(ContactPickerActivity.this, "✓", 28, android.graphics.Color.WHITE, true);
                mark.setGravity(Gravity.CENTER);
                check.addView(mark, new FrameLayout.LayoutParams(-1, -1));

                row.setTag(new Object[]{name, number, check, mark});
            } else {
                row = (LinearLayout) reuse;
                Object[] t = (Object[]) row.getTag();
                name = (TextView) t[0];
                number = (TextView) t[1];
                check = (FrameLayout) t[2];
                mark = (TextView) t[3];
            }

            Contact c = all.get(i);
            name.setText(c.label());
            number.setText(c.name.isEmpty() ? "" : c.number);
            boolean on = picked.get(i);
            check.setBackground(Ui.circle(ContactPickerActivity.this,
                    on ? getColor(R.color.mint_deep) : 0xFFE3E9E6));
            mark.setVisibility(on ? View.VISIBLE : View.INVISIBLE);

            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    picked.set(i, !picked.get(i));
                    notifyDataSetChanged();
                    updateLabel();
                }
            });
            return row;
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) Ui.hideNav(this);
    }
}
