package com.cs526.dosetracker.notify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Android deletes all alarms when the phone restarts, and they are wrong after a clock
 * or time-zone change. This receiver starts {@link RescheduleJobService} to rebuild them.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        RescheduleJobService.enqueue(context);
    }
}
