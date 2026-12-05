package com.example.qqmusicassistant;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restores the next local reminder after device restart. */
public class ReminderBootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent != null && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                && context.getSharedPreferences("coin_assistant", Context.MODE_PRIVATE)
                    .getBoolean("daily_reminder_enabled", false)) {
            ReminderReceiver.scheduleNext(context);
        }
    }
}
