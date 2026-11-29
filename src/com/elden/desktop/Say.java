package com.elden.desktop;

import android.content.Context;
import android.speech.tts.TextToSpeech;

import java.util.Calendar;
import java.util.Locale;

/**
 * All spoken feedback goes through here so quiet hours and engine failures are handled in one place.
 */
final class Say {

    private static TextToSpeech tts;
    private static boolean ready;
    private static boolean started;
    private static String pending;

    private Say() {
    }

    private static final String[] ENGINES = {
            null,
            "com.yuemeng.speechsuite",
            "com.google.android.tts",
            "com.android.tts"
    };

    static void init(Context c) {
        if (started) return;
        started = true;
        final Context app = c.getApplicationContext();
        start(app, 0);
        // If the engine never answers (ColorOS sometimes leaves it stopped), retry explicitly.
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                if (!ready) {
                    android.util.Log.i("EldenSay", "no engine after 2.5s, retrying");
                    start(app, 1);
                }
            }
        }, 2500);
    }

    private static void start(final Context app, final int index) {
        if (index >= ENGINES.length) {
            android.util.Log.w("EldenSay", "no usable tts engine");
            return;
        }
        try {
            if (tts != null) tts.shutdown();
        } catch (Throwable ignored) {
        }
        tts = null;
        try {
            final TextToSpeech.OnInitListener l = new TextToSpeech.OnInitListener() {
                @Override public void onInit(int status) {
                    android.util.Log.i("EldenSay", "init status=" + status + " engine=" + ENGINES[index]);
                    if (status == TextToSpeech.SUCCESS) onEngineReady();
                    else start(app, index + 1);
                }
            };
            String engine = ENGINES[index];
            tts = engine == null ? new TextToSpeech(app, l) : new TextToSpeech(app, l, engine);
        } catch (Throwable t) {
            android.util.Log.w("EldenSay", "ctor failed for " + ENGINES[index], t);
            start(app, index + 1);
        }
    }

    private static void onEngineReady() {
        try {
            int r = tts.setLanguage(Locale.SIMPLIFIED_CHINESE);
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                r = tts.setLanguage(Locale.CHINA);
            }
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.getDefault());
            }
            tts.setSpeechRate(0.92f);
            tts.setPitch(1.0f);
            android.util.Log.i("EldenSay", "engine ready, lang=" + r);
        } catch (Throwable ignored) {
        }
        ready = true;
        if (pending != null) {
            String p = pending;
            pending = null;
            utter(p);
        }
    }

    static boolean isQuiet(Context c) {
        if (!Prefs.quietEnabled(c)) return false;
        int m = nowMinutes();
        int start = Prefs.quietStart(c);
        int end = Prefs.quietEnd(c);
        if (start == end) return false;
        if (start < end) return m >= start && m < end;
        return m >= start || m < end;
    }

    private static int nowMinutes() {
        Calendar cal = Calendar.getInstance();
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
    }

    /** Speak now, replacing whatever is playing. */
    static void say(Context c, String text) {
        if (text == null || text.length() == 0) return;
        if (isQuiet(c)) return;
        init(c);
        android.util.Log.i("EldenSay", "say: " + text + " ready=" + ready);
        if (ready) {
            utter(text);
        } else {
            pending = text;
        }
    }

    /** Digits go to the back of the queue so fast typing does not clip each other. */
    static void sayQueued(Context c, String text) {
        if (text == null || text.length() == 0) return;
        if (isQuiet(c)) return;
        init(c);
        if (ready) {
            try {
                tts.speak(text, TextToSpeech.QUEUE_ADD, null, "elden-q");
            } catch (Throwable ignored) {
            }
        }
    }

    /** Speak after a short delay so it does not talk over a page transition. */
    static void sayLater(final Context c, final String text, long delayMs) {
        if (text == null || text.length() == 0) return;
        if (isQuiet(c)) return;
        final Context app = c.getApplicationContext();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                if (isQuiet(app)) return;
                say(app, text);
            }
        }, delayMs);
    }

    private static void utter(String text) {
        try {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "elden");
        } catch (Throwable ignored) {
        }
    }

    static void stop() {
        try {
            if (tts != null) tts.stop();
        } catch (Throwable ignored) {
        }
    }
}
