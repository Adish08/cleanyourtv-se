package com.gathin.tvhome;

import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;

/**
 * consume_volume_keys: a key-filtering service can prevent Android/vendor volume repeat from reaching the
 * audio policy. When enabled, swallow Volume Up/Down and reproduce the TV's suggested-stream adjustment here,
 * including a repeat while the physical key is down. Use the suggested stream rather than hard-coding MUSIC:
 * TV firmware may route its volume buttons to a vendor-selected stream or output device.
 *
 * State is process-wide so two bound key services cannot start duplicate repeat loops.
 */
final class VolumeKeys {
    static final long REPEAT_DELAY_MS = 350;
    static final long REPEAT_INTERVAL_MS = 40;

    /** Created on first use, so the class loads in JVM tests that only call the pure methods. */
    private static Handler handler;
    private static Runnable step;
    private static AudioManager audioManager;
    private static int activeDirection;
    private static long activeDownTime = -1;

    private VolumeKeys() {
    }

    /** AudioManager direction for a volume key, or 0 for any other key. */
    static int direction(int keyCode) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) return AudioManager.ADJUST_RAISE;
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) return AudioManager.ADJUST_LOWER;
        return 0;
    }

    /** Swallows a volume key and repeats it while held; any other key is left alone. */
    static boolean handle(Context context, KeyEvent event) {
        int direction = direction(event.getKeyCode());
        if (direction == 0) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() == 0 && activeDirection == direction
                    && samePress(event)) return true;
            if (event.getRepeatCount() == 0 || activeDirection != direction) {
                stop();
                AudioManager audio = context.getSystemService(AudioManager.class);
                if (audio == null) return true;
                audioManager = audio;
                activeDirection = direction;
                activeDownTime = event.getDownTime();
                adjust(audio, direction);
                if (handler == null) handler = new Handler(Looper.getMainLooper());
                step = new Runnable() {
                    @Override
                    public void run() {
                        if (audioManager != audio || activeDirection != direction) return;
                        adjust(audio, direction);
                        handler.postDelayed(this, REPEAT_INTERVAL_MS);
                    }
                };
                handler.postDelayed(step, REPEAT_DELAY_MS);
            }
        } else if (event.getAction() == KeyEvent.ACTION_UP && activeDirection == direction) {
            stop();
        }
        return true;
    }

    private static boolean samePress(KeyEvent event) {
        return activeDownTime == event.getDownTime();
    }

    private static void adjust(AudioManager audio, int direction) {
        audio.adjustSuggestedStreamVolume(direction, AudioManager.USE_DEFAULT_STREAM_TYPE,
                AudioManager.FLAG_SHOW_UI | AudioManager.FLAG_VIBRATE);
    }

    /** Ends a repeat in progress, e.g. when the service goes away while a key is held. */
    static void stop() {
        if (handler != null && step != null) handler.removeCallbacks(step);
        step = null;
        activeDirection = 0;
        activeDownTime = -1;
        audioManager = null;
    }
}
