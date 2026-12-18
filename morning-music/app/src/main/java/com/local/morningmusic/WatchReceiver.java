package com.local.morningmusic;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** One-shot check after a video launch: if audio is playing, stop; otherwise try the next link. */
public class WatchReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int attempt = Math.max(1, intent.getIntExtra("attempt", 1));
        int index = intent.getIntExtra("index", -1);

        if (Launcher.isMusicActive(context)) {
            MorningLog.append(context, "watchdog audio=yes");
            return;
        }

        Playlist playlist = Playlist.read(context);
        if (playlist.urls.isEmpty()) {
            MorningLog.append(context, "watchdog no links");
            Launcher.openDvr(context);
            return;
        }
        if (attempt < playlist.retries) {
            int next = playlist.normalizeIndex(index + 1);
            MorningLog.append(context, "watchdog no audio, retry attempt=" + (attempt + 1));
            Intent retry = new Intent(context, StartActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(StartActivity.EXTRA_INDEX, next)
                    .putExtra(StartActivity.EXTRA_ATTEMPT, attempt + 1);
            try {
                context.startActivity(retry);
            } catch (RuntimeException e) {
                Launcher.openDvr(context);
            }
        } else {
            MorningLog.append(context, "gave up");
            Launcher.openDvr(context);
        }
    }
}
