package com.daylight.solos.contextual.engine;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Crash-recovery display lease healer invoked on BOOT_COMPLETED and MY_PACKAGE_REPLACED.
 * Guarantees that if the DC-1 rebooted or the process was killed while Light Ring or a
 * Display macro held a frontlight/amber lease, baseline settings are restored immediately.
 */
public class BootRestoreReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            DisplayFrontlightController controller = new DisplayFrontlightController(context);
            controller.restoreOrphanedLeaseIfNeeded(false);
        }
    }
}
