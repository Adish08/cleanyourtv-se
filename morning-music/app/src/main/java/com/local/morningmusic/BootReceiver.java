package com.local.morningmusic;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts the routine after a cold boot. This TV boots straight into Live TV, so Home and Open on start
 *  do not come up until the owner presses Home; BOOT_COMPLETED makes the morning routine run by itself. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        Intent start = new Intent(context, StartActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(start);
        } catch (RuntimeException e) {
            MorningLog.append(context, "boot start failed");
        }
    }
}
