package com.cs526.dosetracker.notify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.cs526.dosetracker.model.AdherenceLog;
import com.cs526.dosetracker.util.AppExecutors;
import com.cs526.dosetracker.util.DateTimeUtil;

import java.time.LocalDateTime;

/** Handles the "Taken" and "Skip" buttons on a reminder notification (FR-2). */
public class DoseActionReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, final Intent intent) {
        final Context app = context.getApplicationContext();
        final PendingResult result = goAsync();
        AppExecutors.db().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    handle(app, intent);
                } finally {
                    result.finish();
                }
            }
        });
    }

    private static void handle(Context context, Intent intent) {
        long medicationId = intent.getLongExtra(DoseNotificationManager.EXTRA_MEDICATION_ID, -1);
        String scheduledTime = intent.getStringExtra(DoseNotificationManager.EXTRA_SCHEDULED_TIME);
        if (medicationId < 0 || scheduledTime == null) {
            return;
        }
        AdherenceLog log;
        if (DoseNotificationManager.ACTION_TAKEN.equals(intent.getAction())) {
            log = new AdherenceLog(medicationId, scheduledTime,
                    DateTimeUtil.toDb(LocalDateTime.now()), AdherenceLog.STATUS_TAKEN);
        } else if (DoseNotificationManager.ACTION_SKIP.equals(intent.getAction())) {
            log = new AdherenceLog(medicationId, scheduledTime, null, AdherenceLog.STATUS_SKIPPED);
        } else {
            return;
        }
        log.recordEntry(context);
        new DoseNotificationManager(context).cancelDoseReminder(medicationId, scheduledTime);
        DoseNotificationManager.notifyDataChanged(context);
    }
}
