package com.local.morningmusic;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** morning.log in the app's external files dir; entries older than 7 days are pruned on every append. */
final class MorningLog {
    private static final String FILE_NAME = "morning.log";
    private static final int MAX_LINES = 400;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private MorningLog() {
    }

    static synchronized void append(Context context, String message) {
        File dir = context.getExternalFilesDir(null);
        if (dir == null) return;
        File file = new File(dir, FILE_NAME);
        LocalDate cutoff = LocalDate.now().minusDays(6);
        List<String> keep = new ArrayList<>();
        if (file.isFile()) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(file), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.length() < 10) continue;
                    try {
                        LocalDate day = LocalDate.parse(line.substring(0, 10));
                        if (!day.isBefore(cutoff)) keep.add(line);
                    } catch (DateTimeParseException ignored) {
                        // drop unparsable lines
                    }
                }
            } catch (IOException ignored) {
                keep.clear();
            }
        }
        keep.add(LocalDate.now() + " " + LocalTime.now().format(TIME) + " " + message);
        if (keep.size() > MAX_LINES) {
            keep = new ArrayList<>(keep.subList(keep.size() - MAX_LINES, keep.size()));
        }
        if (!dir.isDirectory() && !dir.mkdirs()) return;
        try (OutputStreamWriter out = new OutputStreamWriter(
                new FileOutputStream(file, false), StandardCharsets.UTF_8)) {
            for (String line : keep) {
                out.write(line);
                out.write('\n');
            }
        } catch (IOException ignored) {
            // logging must never break the routine
        }
    }
}
