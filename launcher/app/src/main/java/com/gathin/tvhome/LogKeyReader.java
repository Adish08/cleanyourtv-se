package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads key-down events from WindowManager debug logs when key filtering is off.
 * This preserves native volume repeat while allowing remote button remapping.
 */
public final class LogKeyReader {
    private static final String TAG = "LogKeyReader";
    private static final Pattern KEY_PATTERN =
            Pattern.compile("interceptKeyTi\\s+keyCode=(\\d+)\\s+down=true\\s+repeatCount=0");
    private static final Pattern KEY_UP_PATTERN =
            Pattern.compile("interceptKeyTi\\s+keyCode=(\\d+)\\s+down=false");
    /** How long Power must be held before it opens the system power menu (long press). */
    static final long POWER_LONG_PRESS_MS = 600L;

    private static LogKeyReader instance;
    private Thread workerThread;
    private volatile boolean running = false;
    private Process logcatProcess;

    private LogKeyReader() {}

    public static synchronized LogKeyReader getInstance() {
        if (instance == null) {
            instance = new LogKeyReader();
        }
        return instance;
    }

    public synchronized void start(Context context, Map<Integer, String> appKeys,
                                   int[] settingsKeycodes, boolean settingsPanel,
                                   boolean powerLongPressMenu) {
        stop();
        running = true;
        Context appCtx = context.getApplicationContext();
        workerThread = new Thread(() -> runReader(appCtx, appKeys, settingsKeycodes, settingsPanel,
                powerLongPressMenu), "LogKeyReader");
        workerThread.setDaemon(true);
        workerThread.start();
        Log.i(TAG, "LogKeyReader started for " + (appKeys != null ? appKeys.size() : 0) + " app keys");
    }

    public synchronized void stop() {
        running = false;
        if (logcatProcess != null) {
            logcatProcess.destroy();
            logcatProcess = null;
        }
        if (workerThread != null) {
            workerThread.interrupt();
            workerThread = null;
        }
    }

    private void runReader(Context context, Map<Integer, String> appKeys,
                           int[] settingsKeycodes, boolean settingsPanel,
                           boolean powerLongPressMenu) {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        Runnable openPowerMenu = () -> {
            if (running) {
                Log.i(TAG, "Power long press: opening system power menu");
                HomeKeyService.openPowerMenu();
            }
        };
        Set<Integer> settingsSet = new HashSet<>();
        if (settingsKeycodes != null) {
            for (int k : settingsKeycodes) settingsSet.add(k);
        }
        settingsSet.add(KeyEvent.KEYCODE_SETTINGS);

        while (running) {
            try {
                logcatProcess = new ProcessBuilder("logcat", "-v", "brief", "-T", "1", "-s", "WindowManager:D").start();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(logcatProcess.getInputStream()))) {
                    String line;
                    while (running && (line = reader.readLine()) != null) {
                        Matcher m = KEY_PATTERN.matcher(line);
                        if (m.find()) {
                            int keyCode = Integer.parseInt(m.group(1));
                            if (keyCode == KeyEvent.KEYCODE_POWER && powerLongPressMenu) {
                                mainHandler.removeCallbacks(openPowerMenu);
                                mainHandler.postDelayed(openPowerMenu, POWER_LONG_PRESS_MS);
                            }
                            if (keyCode == KeyEvent.KEYCODE_HOME || keyCode == KeyEvent.KEYCODE_ALL_APPS) {
                                mainHandler.post(() -> {
                                    Intent home = new Intent(Intent.ACTION_MAIN)
                                            .addCategory(Intent.CATEGORY_HOME)
                                            .setPackage(context.getPackageName())
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                                    try {
                                        context.startActivity(home);
                                    } catch (Exception e) {
                                        Log.w(TAG, "Could not open home", e);
                                    }
                                });
                            } else if (settingsSet.contains(keyCode)) {
                                mainHandler.post(() -> {
                                    Intent open = settingsPanel ? new Intent(context, QuickSettingsActivity.class)
                                            : SystemSettings.intent(context, Settings.ACTION_SETTINGS);
                                    try {
                                        context.startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                                    } catch (Exception e) {
                                        Log.w(TAG, "Could not open settings", e);
                                    }
                                });
                            } else if (appKeys != null) {
                                String target = appKeys.get(keyCode);
                                if (target != null) {
                                    Log.i(TAG, "Launching target for keyCode " + keyCode + ": " + target);
                                    mainHandler.post(() -> RemoteKeys.launch(context, target));
                                }
                            }
                        } else if (powerLongPressMenu) {
                            Matcher up = KEY_UP_PATTERN.matcher(line);
                            if (up.find() && Integer.parseInt(up.group(1)) == KeyEvent.KEYCODE_POWER) {
                                mainHandler.removeCallbacks(openPowerMenu);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                if (running) {
                    Log.w(TAG, "Logcat reader interrupted or crashed, restarting...", e);
                }
            }
            if (running) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    break;
                }
            }
        }
    }
}
