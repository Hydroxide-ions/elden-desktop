package com.elden.desktop;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import java.util.Calendar;
import java.util.Locale;

/**
 * All spoken feedback goes through here so the master switch, quiet hours and engine failures
 * are handled in one place.
 *
 * A TextToSpeech object can silently lose its connection to the engine service on ColorOS
 * ("speak failed: not bound to TTS engine") while our own process keeps running.  When speak()
 * returns ERROR (or the engine reports an error) we throw the broken object away, connect again
 * and replay the sentence that was waiting.
 */
final class Say {

    private static final String TAG = "EldenSay";

    private static Context app;
    private static TextToSpeech tts;
    private static boolean ready;
    private static boolean connecting;
    private static long connectAt;
    private static String pending;
    private static boolean pendingQueue;
    private static final Handler H = new Handler(Looper.getMainLooper());

    private static final String[] ENGINES = {
            null,
            "com.yuemeng.speechsuite",
            "com.google.android.tts",
            "com.android.tts"
    };

    private Say() {
    }

    /** Call once early so the engine is warm before the first tap. */
    static void init(Context c) {
        app = c.getApplicationContext();
        if (ready || connecting) return;
        connect(0);
    }

    /** Drop the current engine connection (if any). */
    private static void reset() {
        ready = false;
        connecting = false;
        if (tts != null) {
            try {
                tts.shutdown();
            } catch (Throwable ignored) {
            }
            tts = null;
        }
    }

    private static void connect(final int index) {
        if (app == null) return;
        if (index >= ENGINES.length) {
            connecting = false;
            Log.w(TAG, "no usable tts engine");
            return;
        }
        reset();
        connecting = true;
        connectAt = SystemClock.elapsedRealtime();
        try {
            final TextToSpeech.OnInitListener l = new TextToSpeech.OnInitListener() {
                @Override
                public void onInit(int status) {
                    Log.i(TAG, "init status=" + status + " engine=" + ENGINES[index]);
                    if (status == TextToSpeech.SUCCESS) {
                        connecting = false;
                        onEngineReady();
                    } else {
                        connecting = false;
                        connect(index + 1);
                    }
                }
            };
            tts = ENGINES[index] == null
                    ? new TextToSpeech(app, l)
                    : new TextToSpeech(app, l, ENGINES[index]);
        } catch (Throwable t) {
            Log.w(TAG, "ctor failed for " + ENGINES[index], t);
            connecting = false;
            connect(index + 1);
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
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String utteranceId) {
                }

                @Override
                public void onDone(String utteranceId) {
                }

                @Override
                public void onError(String utteranceId) {
                    Log.w(TAG, "engine error for " + utteranceId + "; will reconnect on next say");
                    ready = false;
                }
            });
            Log.i(TAG, "engine ready, lang=" + r);
        } catch (Throwable ignored) {
        }
        ready = true;
        connecting = false;
        if (pending != null) {
            String p = pending;
            boolean q = pendingQueue;
            pending = null;
            if (speakNow(p, q)) return;
            pending = p;
            pendingQueue = q;
            ready = false;
            reconnectSoon();
        }
    }

    private static void reconnectSoon() {
        if (connecting) return;
        ready = false;
        H.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (app != null && !ready && !connecting) connect(0);
            }
        }, 400);
    }

    private static boolean speakNow(String text, boolean queue) {
        if (tts == null) return false;
        try {
            int r = tts.speak(text, queue ? TextToSpeech.QUEUE_ADD : TextToSpeech.QUEUE_FLUSH,
                    null, queue ? "elden-q" : "elden");
            if (r != TextToSpeech.SUCCESS) {
                Log.w(TAG, "speak returned " + r + "; will reconnect");
                return false;
            }
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "speak threw", t);
            return false;
        }
    }

    private static void speak(Context c, String text, boolean queue) {
        if (text == null || text.length() == 0) return;
        Context ctx = c.getApplicationContext();
        app = ctx;
        if (!Prefs.voiceOn(ctx)) return;
        if (isQuiet(ctx)) return;
        Log.i(TAG, "say: " + text + " ready=" + ready + " connecting=" + connecting);
        if (ready && speakNow(text, queue)) return;
        pending = text;
        pendingQueue = queue;
        if (connecting) {
            // An old connection attempt may be stuck (engine process killed mid-bind): after a
            // few seconds start it over instead of waiting forever.
            if (SystemClock.elapsedRealtime() - connectAt > 6000) connect(0);
            return;
        }
        if (ready) {
            reconnectSoon();
        } else {
            connect(0);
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
        speak(c, text, false);
    }

    /** Digits go to the back of the queue so fast typing does not clip each other. */
    static void sayQueued(Context c, String text) {
        speak(c, text, true);
    }

    /** Speak after a short delay so it does not talk over a page transition. */
    static void sayLater(final Context c, final String text, long delayMs) {
        if (text == null || text.length() == 0) return;
        final Context ctx = c.getApplicationContext();
        H.postDelayed(new Runnable() {
            @Override
            public void run() {
                speak(ctx, text, false);
            }
        }, delayMs);
    }

    static void stop() {
        try {
            if (tts != null) tts.stop();
        } catch (Throwable ignored) {
        }
    }
}
