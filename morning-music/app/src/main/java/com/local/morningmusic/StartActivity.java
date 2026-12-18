package com.local.morningmusic;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

import java.time.LocalTime;

/**
 * Opens once per boot from the launcher's Open on start setting: waits for network and a sane clock,
 * plays today's video in SmartTube, and (with auto_live_tv=1) hands over to the Live TV/DVR app once
 * audio is playing so SmartTube keeps playing in the background.
 */
public class StartActivity extends Activity {
    static final String EXTRA_FORCE = "force";
    static final String EXTRA_INDEX = "index";
    static final String EXTRA_ATTEMPT = "attempt";
    private static final String PREFS = "routine";
    private static final String PREF_BOOT = "handled_boot";

    private static final long NETWORK_TIMEOUT_MS = 60_000L;
    private static final long CLOCK_TIMEOUT_MS = 15_000L;
    private static final long WATCHDOG_DELAY_MS = 60_000L;
    private static final long CLOCK_FLOOR_MS = 1_577_836_800_000L; // 2020-01-01

    private Handler handler;
    private TextView status;
    private boolean stopped;
    private Playlist playlist;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        overridePendingTransition(0, 0);

        status = new TextView(this);
        status.setBackgroundColor(Color.rgb(14, 14, 16));
        status.setTextColor(Color.WHITE);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        status.setGravity(Gravity.CENTER);
        setContentView(status);

        handler = new Handler(Looper.getMainLooper());
        playlist = Playlist.read(this);

        int attempt = Math.max(1, getIntent().getIntExtra(EXTRA_ATTEMPT, 1));
        int index = getIntent().getIntExtra(EXTRA_INDEX, -1);
        boolean force = getIntent().getBooleanExtra(EXTRA_FORCE, false);
        if (!force && attempt == 1) {
            int boot = Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, -1);
            android.content.SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            if (boot >= 0 && prefs.getInt(PREF_BOOT, -1) == boot) {
                MorningLog.append(this, "already ran this boot");
                finishAndRemoveTask();
                return;
            }
            if (boot >= 0) prefs.edit().putInt(PREF_BOOT, boot).commit();
        }
        long started = SystemClock.elapsedRealtime();

        MorningLog.append(this, (attempt > 1 ? "retry start" : "start")
                + " window=" + playlist.windowText()
                + " volume=" + playlist.volume
                + " links=" + playlist.urls.size()
                + " auto_live_tv=" + (playlist.autoLiveTv ? 1 : 0)
                + " attempt=" + attempt
                + (playlist.rejectedLines > 0 ? " rejected=" + playlist.rejectedLines : ""));

        if (playlist.urls.isEmpty()) {
            openDvrAndFinish("playlist empty");
            return;
        }
        if (!force && !playlist.inWindow(LocalTime.now())) {
            openDvrAndFinish("outside window");
            return;
        }
        showStatus("Waiting for Wi-Fi...");
        waitForNetwork(started, force, index, attempt);
    }

    @Override
    protected void onDestroy() {
        stopped = true;
        if (handler != null) handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void waitForNetwork(final long started, final boolean force, final int index,
                                final int attempt) {
        final long deadline = SystemClock.elapsedRealtime() + NETWORK_TIMEOUT_MS;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (stopped || isFinishing()) return;
                if (Launcher.hasValidatedNetwork(StartActivity.this)) {
                    MorningLog.append(StartActivity.this,
                            "net ok " + (SystemClock.elapsedRealtime() - started) + "ms");
                    showStatus("Starting...");
                    waitForClock(force, index, attempt);
                } else if (SystemClock.elapsedRealtime() >= deadline) {
                    openDvrAndFinish("net timeout");
                } else {
                    handler.postDelayed(this, 500);
                }
            }
        }, 0);
    }

    private void waitForClock(final boolean force, final int index, final int attempt) {
        final long deadline = SystemClock.elapsedRealtime() + CLOCK_TIMEOUT_MS;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (stopped || isFinishing()) return;
                if (System.currentTimeMillis() > CLOCK_FLOOR_MS) {
                    if (!force && !playlist.inWindow(LocalTime.now())) {
                        openDvrAndFinish("outside window after clock");
                    } else {
                        launchMorning(index, attempt);
                    }
                } else if (SystemClock.elapsedRealtime() >= deadline) {
                    openDvrAndFinish("clock invalid");
                } else {
                    handler.postDelayed(this, 500);
                }
            }
        }, 0);
    }

    private void launchMorning(int requestedIndex, int attempt) {
        int index = requestedIndex >= 0
                ? playlist.normalizeIndex(requestedIndex) : playlist.todayIndex();
        String url = playlist.urlAt(index);
        if (url == null) {
            openDvrAndFinish("no video");
            return;
        }
        Launcher.setVolume(this, playlist.volume);
        if (!Launcher.launchVideo(this, url)) {
            openDvrAndFinish("smarttube unavailable");
            return;
        }
        MorningLog.append(this, (attempt > 1 ? "retry " : "play ")
                + (index + 1) + "/" + playlist.urls.size() + " " + url + " attempt=" + attempt);
        scheduleWatchdog(attempt, index);
        if (playlist.autoLiveTv) {
            showStatus("Starting SmartTube...");
            waitForAudioThenLive();
        } else {
            finishAndRemoveTask();
        }
    }

    private void waitForAudioThenLive() {
        final long deadline = SystemClock.elapsedRealtime() + playlist.autoLiveTvWaitSec * 1000L;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (stopped || isFinishing()) return;
                if (Launcher.isMusicActive(StartActivity.this)) {
                    MorningLog.append(StartActivity.this, "audio=yes");
                    showStatus("Music playing. Opening Live TV...");
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (stopped || isFinishing()) return;
                            MorningLog.append(StartActivity.this, "handover live_tv");
                            Launcher.openDvr(StartActivity.this);
                            finishAndRemoveTask();
                        }
                    }, playlist.autoLiveTvDelaySec * 1000L);
                } else if (SystemClock.elapsedRealtime() >= deadline) {
                    openDvrAndFinish("audio wait timeout");
                } else {
                    handler.postDelayed(this, 500);
                }
            }
        }, 1000);
    }

    private void scheduleWatchdog(int attempt, int index) {
        Intent intent = new Intent(this, WatchReceiver.class)
                .putExtra("attempt", attempt)
                .putExtra("index", index);
        PendingIntent pending = PendingIntent.getBroadcast(this, 100 + attempt, intent,
                PendingIntent.FLAG_UPDATE_CURRENT);
        AlarmManager alarms = getSystemService(AlarmManager.class);
        if (alarms == null) return;
        try {
            alarms.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + WATCHDOG_DELAY_MS, pending);
        } catch (RuntimeException ignored) {
            // the routine still works; only the dead-video retry is lost
        }
    }

    private void openDvrAndFinish(String reason) {
        MorningLog.append(this, reason);
        Launcher.openDvr(this);
        finishAndRemoveTask();
    }

    private void showStatus(String message) {
        if (status != null) status.setText("Morning music\n" + message);
    }
}
