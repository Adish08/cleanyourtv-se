package com.local.morningmusic;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads playlist.txt (header options + one single-video YouTube URL per line). */
final class Playlist {
    private static final String FILE_NAME = "playlist.txt";
    private static final Pattern VIDEO_URL =
            Pattern.compile("^https://(?:www\\.|m\\.)?youtube\\.com/watch\\?v=[A-Za-z0-9_-]{6,}$");
    private static final Pattern WINDOW =
            Pattern.compile("^(\\d{1,2}):(\\d{2})-(\\d{1,2}):(\\d{2})$");

    final List<String> urls;
    final int volume;
    final int retries;
    final int windowStartMinute;
    final int windowEndMinute;
    final boolean autoLiveTv;
    final int autoLiveTvWaitSec;
    final int autoLiveTvDelaySec;
    final int rejectedLines;

    private Playlist(List<String> urls, int volume, int retries, int windowStartMinute,
                     int windowEndMinute, boolean autoLiveTv, int autoLiveTvWaitSec,
                     int autoLiveTvDelaySec, int rejectedLines) {
        this.urls = Collections.unmodifiableList(urls);
        this.volume = volume;
        this.retries = retries;
        this.windowStartMinute = windowStartMinute;
        this.windowEndMinute = windowEndMinute;
        this.autoLiveTv = autoLiveTv;
        this.autoLiveTvWaitSec = autoLiveTvWaitSec;
        this.autoLiveTvDelaySec = autoLiveTvDelaySec;
        this.rejectedLines = rejectedLines;
    }

    static Playlist read(Context context) {
        File file = playlistFile(context);
        if (file != null && !file.isFile()) copyRaw(context, file);
        String text = null;
        if (file != null && file.isFile()) {
            try (InputStream in = new FileInputStream(file)) {
                text = readAll(in);
            } catch (IOException ignored) {
                // fall through to the bundled copy
            }
        }
        if (text == null) {
            try (InputStream in = context.getResources().openRawResource(R.raw.playlist)) {
                text = readAll(in);
            } catch (IOException | RuntimeException ignored) {
                text = "";
            }
        }
        return parse(text);
    }

    static File playlistFile(Context context) {
        File dir = context.getExternalFilesDir(null);
        return dir == null ? null : new File(dir, FILE_NAME);
    }

    private static void copyRaw(Context context, File file) {
        File dir = file.getParentFile();
        if (dir == null || (!dir.isDirectory() && !dir.mkdirs())) return;
        try (InputStream in = context.getResources().openRawResource(R.raw.playlist);
             OutputStream out = new FileOutputStream(file)) {
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        } catch (IOException | RuntimeException ignored) {
            // read() will fall back to the bundled copy
        }
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int n;
        while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    static Playlist parse(String text) {
        List<String> urls = new ArrayList<>();
        int volume = 25;
        int retries = 3;
        int startMinute = 5 * 60;
        int endMinute = 11 * 60;
        boolean autoLiveTv = false;
        int autoWait = 45;
        int autoDelay = 3;
        int rejected = 0;

        for (String rawLine : text.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#")) {
                String header = line.substring(1).trim();
                int eq = header.indexOf('=');
                if (eq <= 0) continue;
                String key = header.substring(0, eq).trim().toLowerCase(Locale.US);
                String value = header.substring(eq + 1).trim();
                if ("window".equals(key)) {
                    Matcher m = WINDOW.matcher(value);
                    if (m.matches()) {
                        try {
                            int sh = Integer.parseInt(m.group(1));
                            int sm = Integer.parseInt(m.group(2));
                            int eh = Integer.parseInt(m.group(3));
                            int em = Integer.parseInt(m.group(4));
                            if (sh <= 23 && eh <= 23 && sm <= 59 && em <= 59) {
                                startMinute = sh * 60 + sm;
                                endMinute = eh * 60 + em;
                            }
                        } catch (NumberFormatException ignored) {
                            // keep defaults
                        }
                    }
                } else if ("volume".equals(key)) {
                    volume = clamp(parseInt(value, volume), 0, 100);
                } else if ("retries".equals(key)) {
                    retries = clamp(parseInt(value, retries), 0, 10);
                } else if ("auto_live_tv".equals(key)) {
                    autoLiveTv = "1".equals(value) || "true".equalsIgnoreCase(value)
                            || "yes".equalsIgnoreCase(value) || "on".equalsIgnoreCase(value);
                } else if ("auto_live_tv_wait".equals(key)) {
                    autoWait = clamp(parseInt(value, autoWait), 5, 120);
                } else if ("auto_live_tv_delay".equals(key)) {
                    autoDelay = clamp(parseInt(value, autoDelay), 0, 60);
                }
                continue;
            }
            if (VIDEO_URL.matcher(line).matches()) {
                urls.add(line);
            } else {
                rejected++;
            }
        }
        return new Playlist(urls, volume, retries, startMinute, endMinute, autoLiveTv,
                autoWait, autoDelay, rejected);
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    boolean inWindow(LocalTime now) {
        int minute = now.getHour() * 60 + now.getMinute();
        if (windowStartMinute == windowEndMinute) return true;
        if (windowStartMinute < windowEndMinute) {
            return minute >= windowStartMinute && minute < windowEndMinute;
        }
        return minute >= windowStartMinute || minute < windowEndMinute;
    }

    String windowText() {
        return String.format(Locale.US, "%02d:%02d-%02d:%02d",
                windowStartMinute / 60, windowStartMinute % 60,
                windowEndMinute / 60, windowEndMinute % 60);
    }

    /**
     * Fixed deterministic shuffle, rotated by one slot per calendar day. With 40 links this gives
     * every link once in 40 consecutive days, so no link repeats within any month.
     */
    private static final long ORDER_SEED = 20261217L;

    List<String> dailyOrder() {
        List<String> order = new ArrayList<>(urls);
        Collections.shuffle(order, new Random(ORDER_SEED));
        return order;
    }

    int todayIndex() {
        if (urls.isEmpty()) return -1;
        long day = LocalDate.now().toEpochDay();
        int slot = (int) (day % urls.size());
        return slot < 0 ? slot + urls.size() : slot;
    }

    int normalizeIndex(int index) {
        if (urls.isEmpty()) return -1;
        int n = index % urls.size();
        return n < 0 ? n + urls.size() : n;
    }

    String urlAt(int index) {
        if (urls.isEmpty()) return null;
        return dailyOrder().get(normalizeIndex(index));
    }

    String todayUrl() {
        int index = todayIndex();
        return index < 0 ? null : urlAt(index);
    }
}
