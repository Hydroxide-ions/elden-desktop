package com.elden.desktop;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.util.Log;

/**
 * Watches a live call through the microphone (never written to disk) and hangs up
 * when both sides have been silent for a while. Bails out completely if the mic
 * never produced real audio, so a blocked microphone can never cause a hang-up.
 */
final class CallWatch {

    private static final String TAG = "EldenWatch";
    private static final int SAMPLE_RATE = 8000;
    private static final int CHUNK = 1600;             // 200 ms
    private static final int FRAME_MS = 200;
    /** Audio sources tried in order; ColorOS mutes some of them during a call. */
    private static final int[] SOURCES = {
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.DEFAULT
    };
    private int srcIndex;
    private int quietFrames;
    private int frames;
    private long screenOffSince;
    private long startedAt;
    private final long maxMs;
    /** Any frame above this counts as "someone is talking" (~-40 dBFS). */
    private static final int SPEECH_RMS = 1200;
    /** Continuous frames below this are ignored as background hiss (~-52 dBFS). */
    private static final int NOISE_RMS = 260;
    private static final int ALIVE_RMS = 60;           // lower than this = mic producing nothing


    private static CallWatch current;

    private final Context ctx;
    private final Call call;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final int limitMs;

    private AudioRecord rec;
    private volatile boolean running;
    private volatile long lastSpeech;
    private volatile int peak;

    private CallWatch(Context c, Call call) {
        this.ctx = c;
        this.call = call;
        this.limitMs = Math.max(3, Prefs.silenceSeconds(c)) * 1000;
        this.maxMs = Math.max(0, Prefs.maxCallMinutes(c)) * 60_000L;
    }

    static void start(Context c, Call call) {
        if (call == null) return;
        if (!Prefs.silenceHangup(c)) return;
        if (current != null && current.call == call) return;
        stop();
        current = new CallWatch(c.getApplicationContext(), call);
        current.begin();
    }

    static void stop() {
        CallWatch w = current;
        current = null;
        if (w != null) w.end();
    }

    private void begin() {
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            Log.i(TAG, "no RECORD_AUDIO, auto hang-up disabled");
            return;
        }
        rec = open(SOURCES[srcIndex]);
        if (rec == null) {
            while (++srcIndex < SOURCES.length && rec == null) rec = open(SOURCES[srcIndex]);
        }
        if (rec == null) {
            Log.i(TAG, "cannot open microphone, auto hang-up disabled");
            return;
        }
        try {
            rec.startRecording();
        } catch (Throwable t) {
            Log.w(TAG, "startRecording failed", t);
            end();
            return;
        }
        running = true;
        lastSpeech = System.currentTimeMillis();
        startedAt = lastSpeech;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                loop();
            }
        }, "elden-callwatch");
        t.setDaemon(true);
        t.start();
        Log.i(TAG, "watching call, limit=" + (limitMs / 1000) + "s src=" + SOURCES[srcIndex]);
    }

    private void switchSource() {
        running = false;
        try {
            if (rec != null) {
                rec.stop();
                rec.release();
            }
        } catch (Throwable ignored) {
        }
        rec = null;
        while (++srcIndex < SOURCES.length) {
            AudioRecord r = open(SOURCES[srcIndex]);
            if (r != null) {
                rec = r;
                break;
            }
        }
        if (rec == null) {
            Log.i(TAG, "no usable audio source, silence detection off");
            return;
        }
        try {
            rec.startRecording();
        } catch (Throwable t) {
            Log.w(TAG, "restart failed", t);
            return;
        }
        frames = 0;
        peak = 0;
        running = true;
        Log.i(TAG, "switched to src=" + SOURCES[srcIndex]);
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                loop();
            }
        }, "elden-callwatch");
        t.setDaemon(true);
        t.start();
    }

    private AudioRecord open(int source) {
        try {
            int min = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            int size = Math.max(min, CHUNK * 2 * 4);
            AudioRecord r = new AudioRecord(source, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, size);
            if (r.getState() != AudioRecord.STATE_INITIALIZED) {
                r.release();
                return null;
            }
            return r;
        } catch (Throwable t) {
            return null;
        }
    }

    private void loop() {
        short[] buf = new short[CHUNK];
        while (running && rec != null) {
            int n;
            try {
                n = rec.read(buf, 0, buf.length);
            } catch (Throwable t) {
                break;
            }
            if (n <= 0) {
                try { Thread.sleep(50); } catch (InterruptedException e) { break; }
                continue;
            }
            long sum = 0;
            for (int i = 0; i < n; i++) {
                long v = buf[i];
                sum += v * v;
            }
            int rms = (int) Math.sqrt(sum / (double) n);
            if (rms > peak) peak = rms;
            if (frames == 10 && peak == 0 && srcIndex + 1 < SOURCES.length) {
                Log.i(TAG, "source " + SOURCES[srcIndex] + " gives silence, switching");
                switchSource();
                return;
            }
            if (frames++ % 15 == 0) {
                Log.i(TAG, "lvl=" + rms + " peak=" + peak + " quiet=" + (System.currentTimeMillis() - lastSpeech) / 1000 + "s");
            }
            long now = System.currentTimeMillis();
            // Speech sits well above the noise band; anything in between still counts as "alive"
            // but is not treated as talking, so the 30s window keeps running.
            if (rms > SPEECH_RMS) {
                lastSpeech = now;
                quietFrames = 0;
            } else if (rms > NOISE_RMS) {
                quietFrames++;
                lastSpeech = now - (long) (quietFrames * FRAME_MS);
            }
            // Power button = hang up. Polled here because ColorOS freezes broadcast receivers
            // while the screen is off, so ACTION_SCREEN_OFF never arrives in time.
            if (Prefs.screenHangup(ctx)) {
                android.os.PowerManager pm =
                        (android.os.PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                if (pm != null && !pm.isInteractive()) {
                    if (screenOffSince == 0) screenOffSince = now;
                    if (now - screenOffSince >= 1200) {
                        Log.i(TAG, "screen off during call, hanging up");
                        hangUp();
                        break;
                    }
                } else {
                    screenOffSince = 0;
                }
            }

            if (peak < ALIVE_RMS) continue;                 // microphone is dead: never hang up
            if (call.getState() != Call.STATE_ACTIVE) continue;

            long quiet = now - lastSpeech;
            if (maxMs > 0 && now - startedAt >= maxMs) {
                Log.i(TAG, "max call duration reached, hanging up");
                hangUp();
                break;
            }
            if (quiet >= limitMs) {
                Log.i(TAG, "silent " + (quiet / 1000) + "s, hanging up");
                hangUp();
                break;
            }
        }
    }

    private void hangUp() {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    if (call.getState() == Call.STATE_ACTIVE) call.disconnect();
                } catch (Throwable t) {
                    Log.w(TAG, "disconnect failed", t);
                }
            }
        });
    }

    private void end() {
        running = false;
        AudioRecord r = rec;
        rec = null;
        if (r != null) {
            try { r.stop(); } catch (Throwable ignored) { }
            try { r.release(); } catch (Throwable ignored) { }
        }
        Log.i(TAG, "watch stopped");
    }
}
