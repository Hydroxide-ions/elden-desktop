package com.elden.desktop;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.PhoneLookup;
import android.text.TextUtils;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class Contacts {

    static List<Contact> loadAll(Context c) {
        Map<String, Contact> map = new LinkedHashMap<>();
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(Phone.CONTENT_URI,
                    new String[]{Phone.DISPLAY_NAME, Phone.NUMBER},
                    null, null, null);
            if (cur != null) {
                while (cur.moveToNext() && map.size() < 500) {
                    String name = cur.getString(0);
                    String num = cur.getString(1);
                    if (TextUtils.isEmpty(num)) continue;
                    String digits = digitsOf(num);
                    if (digits.length() < 3) continue;
                    if (TextUtils.isEmpty(name)) name = num;
                    Contact old = map.get(digits);
                    if (old == null) {
                        map.put(digits, new Contact(name, num));
                    } else if (old.name.equals(old.number) && !name.equals(num)) {
                        map.put(digits, new Contact(name, old.number));
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cur != null) cur.close();
        }
        List<Contact> list = new ArrayList<>(map.values());
        final Collator collator = Collator.getInstance(Locale.CHINA);
        Collections.sort(list, new Comparator<Contact>() {
            @Override public int compare(Contact a, Contact b) {
                int r = collator.compare(a.name, b.name);
                return r != 0 ? r : a.number.compareTo(b.number);
            }
        });
        return list;
    }

    static String nameForNumber(Context c, String number) {
        if (TextUtils.isEmpty(number)) return null;
        Uri uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(uri, new String[]{PhoneLookup.DISPLAY_NAME}, null, null, null);
            if (cur != null && cur.moveToFirst()) return cur.getString(0);
        } catch (Exception ignored) {
        } finally {
            if (cur != null) cur.close();
        }
        return null;
    }

    static String digitsOf(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (Character.isDigit(ch)) b.append(ch);
        }
        return b.toString();
    }
}
