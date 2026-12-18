package com.local.morningmusic;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;

/** Small Android entry points shared by StartActivity and WatchReceiver. */
final class Launcher {
    static final String SMARTTUBE = "org.smarttube.stable";
    static final String LIVE_TV = "com.android.tv";

    private Launcher() {
    }

    static Intent videoIntent(String url) {
        return new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .setPackage(SMARTTUBE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    static boolean launchVideo(Context context, String url) {
        Intent intent = videoIntent(url);
        PackageManager pm = context.getPackageManager();
        if (intent.resolveActivity(pm) == null) return false;
        try {
            context.startActivity(intent);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    static void openDvr(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent intent = pm.getLeanbackLaunchIntentForPackage(LIVE_TV);
        if (intent == null) intent = pm.getLaunchIntentForPackage(LIVE_TV);
        if (intent == null) return;
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException ignored) {
            // Home stays on screen
        }
    }

    static boolean hasValidatedNetwork(Context context) {
        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
        if (cm == null) return false;
        Network network = cm.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    static boolean isMusicActive(Context context) {
        AudioManager audio = context.getSystemService(AudioManager.class);
        return audio != null && audio.isMusicActive();
    }

    static void setVolume(Context context, int volume) {
        AudioManager audio = context.getSystemService(AudioManager.class);
        if (audio == null) return;
        try {
            int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int target = Math.max(0, Math.min(volume, max));
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
        } catch (RuntimeException ignored) {
            // volume is a convenience, not a reason to skip the music
        }
    }
}
