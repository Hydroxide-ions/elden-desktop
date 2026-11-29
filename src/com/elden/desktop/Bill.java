package com.elden.desktop;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses China Mobile balance replies into a single line for the home screen. */
final class Bill {

    // 您帐户的实时结余为23.13元 / 余额：23.13元 / 可用余额 23.13 元
    private static final Pattern BALANCE = Pattern.compile(
            "(?:实时结余|结余|可用余额|账户余额|帐户余额|话费余额|剩余话费|余额)"
                    + "[^0-9]{0,8}([0-9]+(?:\\.[0-9]{1,2})?)\\s*元");

    // 已产生消费106.60元 / 本月消费 106.60 元
    private static final Pattern SPENT = Pattern.compile(
            "(?:已产生消费|已消费|消费合计|本月消费|本月已用)"
                    + "[^0-9]{0,8}([0-9]+(?:\\.[0-9]{1,2})?)\\s*元");

    private Bill() { }

    /** @return e.g. "话费 余额 23.13 元" or null when nothing usable was found. */
    /** The balance in yuan, or -1 when the reply has no balance line. */
    static double balance(String body) {
        if (body == null) return -1;
        try {
            java.util.regex.Matcher m = BALANCE.matcher(body);
            if (m.find()) return Double.parseDouble(m.group(1));
        } catch (Throwable ignored) {
        }
        return -1;
    }

    static String parse(String body) {
        if (body == null) return null;
        String s = body.replace('\u00a0', ' ');
        String bal = first(BALANCE, s);
        String spent = first(SPENT, s);
        if (bal == null && spent == null) return null;
        StringBuilder b = new StringBuilder();
        if (bal != null) b.append("话费 余额 ").append(bal).append(" 元");
        if (spent != null) {
            if (b.length() > 0) b.append("　");
            b.append("本月已用 ").append(spent).append(" 元");
        }
        return b.toString();
    }

    private static String first(Pattern p, String s) {
        try {
            Matcher m = p.matcher(s);
            if (m.find()) return m.group(1);
        } catch (Throwable ignored) {
        }
        return null;
    }
}
