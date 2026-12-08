package com.cs526.dosetracker.notify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.cs526.dosetracker.data.AdherenceLogDao;
import com.cs526.dosetracker.data.EmergencyContactDao;
import com.cs526.dosetracker.data.MedicationDao;
import com.cs526.dosetracker.model.AdherenceLog;
import com.cs526.dosetracker.model.EmergencyContact;
import com.cs526.dosetracker.model.Medication;
import com.cs526.dosetracker.util.AppExecutors;
import com.cs526.dosetracker.util.AppPrefs;
import com.cs526.dosetracker.util.DateTimeUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Receives the AlarmManager broadcasts:
 * <ul>
 *   <li>DOSE_DUE – show the reminder, plan the missed-dose check, plan the next reminder.</li>
 *   <li>MISSED_CHECK – if the dose still has no answer, record MISSED and, for critical
 *       medicines, text the emergency contacts (FR-4).</li>
 * </ul>
 */
public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, final Intent intent) {
        final Context app = context.getApplicationContext();
        final PendingResult result = goAsync();            // keep the receiver alive for DB work
        AppExecutors.db().execute(new Runnable() {
            @Override
            public void run() {
                Speech speech = null;
                try {
                    speech = handle(app, intent);
                } finally {
                    if (speech == null) {
                        result.finish();
                    } else {
                        // "Read reminders aloud": the receiver stays alive until speech ends.
                        ReminderSpeaker.speak(speech.context, speech.text, result::finish);
                    }
                }
            }
        });
    }

    /** Text to read aloud after the reminder is shown. */
    private static final class Speech {
        final Context context;
        final String text;

        Speech(Context context, String text) {
            this.context = context;
            this.text = text;
        }
    }

    private static Speech handle(Context context, Intent intent) {
        String action = intent.getAction();
        DoseNotificationManager notifier = new DoseNotificationManager(context);

        if (DoseNotificationManager.ACTION_TEST_REMINDER.equals(action)) {
            notifier.showTestReminder();
            return null;
        }

        long medicationId = intent.getLongExtra(DoseNotificationManager.EXTRA_MEDICATION_ID, -1);
        LocalDateTime doseTime = DateTimeUtil.parseDateTime(
                intent.getStringExtra(DoseNotificationManager.EXTRA_SCHEDULED_TIME));
        Medication medication = new MedicationDao(context).getById(medicationId);
        if (medication == null || doseTime == null) {
            return null;                                    // medication was deleted
        }

        if (DoseNotificationManager.ACTION_DOSE_DUE.equals(action)) {
            boolean shown = onDoseDue(context, notifier, medication, doseTime);
            if (shown && AppPrefs.isSpeakReminders(context)) {
                return new Speech(notifier.localizedContext(), notifier.spokenText(medication));
            }
        } else if (DoseNotificationManager.ACTION_MISSED_CHECK.equals(action)) {
            int threshold = intent.getIntExtra(DoseNotificationManager.EXTRA_THRESHOLD,
                    EmergencyContact.DEFAULT_THRESHOLD_MINUTES);
            onMissedCheck(context, notifier, medication, doseTime, threshold);
        }
        return null;
    }

    /** Returns true if a reminder notification was shown. */
    private static boolean onDoseDue(Context context, DoseNotificationManager notifier,
                                     Medication medication, LocalDateTime doseTime) {
        LocalDateTime now = LocalDateTime.now();
        String time = DateTimeUtil.toDb(doseTime);
        int firstThreshold = new EmergencyContactDao(context).getMissedThresholdMinutes(medication.getUserId());

        // Only remind if the user has not already answered this dose from the app.
        boolean shown = false;
        if (new AdherenceLogDao(context).find(medication.getId(), time) == null) {
            if (now.isBefore(doseTime.plusMinutes(firstThreshold))) {
                notifier.showDoseReminder(medication, doseTime);
                shown = true;
            }
            notifier.scheduleMissedCheck(medication, doseTime, firstThreshold);
        }

        // Chain the next reminder (never in the past, or old alarms would fire in a burst).
        LocalDateTime from = doseTime.plusMinutes(1);
        if (from.isBefore(now)) {
            from = now;
        }
        notifier.scheduleNotification(medication, from);
        return shown;
    }

    private static void onMissedCheck(Context context, DoseNotificationManager notifier,
                                      Medication medication, LocalDateTime doseTime, int threshold) {
        AdherenceLogDao logDao = new AdherenceLogDao(context);
        String time = DateTimeUtil.toDb(doseTime);

        AdherenceLog log = logDao.find(medication.getId(), time);
        if (log != null && !log.isMissed()) {
            return;                                         // taken or skipped in time
        }
        if (log == null) {
            logDao.insertIfAbsent(new AdherenceLog(medication.getId(), time, null,
                    AdherenceLog.STATUS_MISSED));
            notifier.cancelDoseReminder(medication.getId(), time);
            DoseNotificationManager.notifyDataChanged(context);
        }
        if (!medication.isCritical()) {
            return;
        }

        // Critical medicine: alert this account's contacts whose threshold is this one.
        EmergencyContactDao contactDao = new EmergencyContactDao(context);
        List<EmergencyContact> contacts = contactDao.getAll(medication.getUserId());
        String message = notifier.missedSmsText(medication, doseTime);
        List<String> texted = new ArrayList<>();
        for (EmergencyContact contact : contacts) {
            if (contact.getNotificationThreshold() == threshold && contact.sendAlert(context, message)) {
                texted.add(contact.getFullName());
            }
        }
        List<Integer> thresholds = contactDao.getThresholds(medication.getUserId());
        if (threshold == thresholds.get(0) || !texted.isEmpty()) {
            notifier.showMissedAlert(medication, doseTime, texted, contacts);
        }

        // Plan the check for the next contact with a longer threshold, if any.
        for (int next : thresholds) {
            if (next > threshold) {
                notifier.scheduleMissedCheck(medication, doseTime, next);
                break;
            }
        }
    }
}
