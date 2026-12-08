package com.cs526.dosetracker.notify;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.AdherenceLogDao;
import com.cs526.dosetracker.data.EmergencyContactDao;
import com.cs526.dosetracker.data.MedicationDao;
import com.cs526.dosetracker.data.UserDao;
import com.cs526.dosetracker.model.AdherenceLog;
import com.cs526.dosetracker.model.EmergencyContact;
import com.cs526.dosetracker.model.Medication;
import com.cs526.dosetracker.model.PillStyle;
import com.cs526.dosetracker.model.User;
import com.cs526.dosetracker.ui.MainActivity;
import com.cs526.dosetracker.util.DateTimeUtil;
import com.cs526.dosetracker.util.DoseSchedule;
import com.cs526.dosetracker.util.LocaleUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Schedules reminder alarms with AlarmManager and shows the notifications (FR-3).
 * (Called NotificationManager in the proposal; renamed to avoid a clash with
 * android.app.NotificationManager.)
 */
public class DoseNotificationManager {

    public static final String CHANNEL_REMINDERS = "dose_reminders";
    public static final String CHANNEL_ALERTS = "critical_alerts";

    public static final String ACTION_DOSE_DUE = "com.cs526.dosetracker.action.DOSE_DUE";
    public static final String ACTION_MISSED_CHECK = "com.cs526.dosetracker.action.MISSED_CHECK";
    public static final String ACTION_TEST_REMINDER = "com.cs526.dosetracker.action.TEST_REMINDER";
    public static final String ACTION_TAKEN = "com.cs526.dosetracker.action.TAKEN";
    public static final String ACTION_SKIP = "com.cs526.dosetracker.action.SKIP";
    /** App-internal broadcast: the log table changed in the background, so open screens refresh. */
    public static final String ACTION_DATA_CHANGED = "com.cs526.dosetracker.action.DATA_CHANGED";

    public static final String EXTRA_MEDICATION_ID = "medication_id";
    public static final String EXTRA_SCHEDULED_TIME = "scheduled_time";
    public static final String EXTRA_THRESHOLD = "threshold_minutes";

    /** Notification ids: dose reminder = medication id, missed alert = offset + id. */
    private static final int ALERT_ID_OFFSET = 1_000_000;
    private static final int TEST_NOTIFICATION_ID = 2_000_000;
    private static final int LARGE_ICON_PX = 192;

    private static final String ALARM_STATE_FILE = "alarm_state";

    private final Context context;
    private final AlarmManager alarmManager;
    private final NotificationManager notificationManager;
    /** medication id -> scheduled time of the dose its pending alarm is for. */
    private final SharedPreferences alarmState;

    public DoseNotificationManager(Context context) {
        // Notifications, SMS text and voice use the language chosen in the app.
        this.context = LocaleUtil.wrap(context.getApplicationContext());
        this.alarmManager = this.context.getSystemService(AlarmManager.class);
        this.notificationManager = this.context.getSystemService(NotificationManager.class);
        this.alarmState = this.context.getSharedPreferences(ALARM_STATE_FILE, Context.MODE_PRIVATE);
        createChannels();
    }

    private void createChannels() {
        NotificationChannel reminders = new NotificationChannel(CHANNEL_REMINDERS,
                context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH);
        reminders.setDescription(context.getString(R.string.channel_reminders_desc));
        reminders.enableVibration(true);
        reminders.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);

        NotificationChannel alerts = new NotificationChannel(CHANNEL_ALERTS,
                context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH);
        alerts.setDescription(context.getString(R.string.channel_alerts_desc));
        alerts.enableVibration(true);
        alerts.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);

        notificationManager.createNotificationChannel(reminders);
        notificationManager.createNotificationChannel(alerts);
    }

    // =================================================================== alarms

    /** On Android 12+ exact alarms need permission; without it we fall back to inexact alarms. */
    public static boolean canScheduleExact(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = context.getSystemService(AlarmManager.class);
            return am != null && am.canScheduleExactAlarms();
        }
        return true;
    }

    /** Schedules the next reminder for this medication, counting from now. */
    public void scheduleNotification(Medication medication) {
        scheduleNotification(medication, LocalDateTime.now());
    }

    /** Schedules the first reminder at or after {@code from}. Only one dose alarm per medication is kept. */
    public void scheduleNotification(Medication medication, LocalDateTime from) {
        LocalDateTime next = medication.calculateNextDose(from);
        if (next == null) {                 // course finished
            cancelAlarm(medication.getId());
            return;
        }
        // Remember which dose the alarm is for. ReminderReceiver moves this forward when it
        // fires, so a time in the past means that alarm has not been delivered yet.
        alarmState.edit().putString(String.valueOf(medication.getId()), DateTimeUtil.toDb(next)).apply();
        Intent intent = new Intent(context, ReminderReceiver.class)
                .setAction(ACTION_DOSE_DUE)
                .putExtra(EXTRA_MEDICATION_ID, medication.getId())
                .putExtra(EXTRA_SCHEDULED_TIME, DateTimeUtil.toDb(next));
        PendingIntent pending = PendingIntent.getBroadcast(context, (int) medication.getId(),
                intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        setAlarm(DateTimeUtil.toEpochMillis(next), pending);
    }

    /** Schedules a check {@code thresholdMinutes} after the dose to see whether it was missed. */
    public void scheduleMissedCheck(Medication medication, LocalDateTime doseTime, int thresholdMinutes) {
        String time = DateTimeUtil.toDb(doseTime);
        Intent intent = new Intent(context, ReminderReceiver.class)
                .setAction(ACTION_MISSED_CHECK)
                .putExtra(EXTRA_MEDICATION_ID, medication.getId())
                .putExtra(EXTRA_SCHEDULED_TIME, time)
                .putExtra(EXTRA_THRESHOLD, thresholdMinutes);
        int requestCode = ("missed|" + medication.getId() + "|" + time + "|" + thresholdMinutes).hashCode();
        PendingIntent pending = PendingIntent.getBroadcast(context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        setAlarm(DateTimeUtil.toEpochMillis(doseTime.plusMinutes(thresholdMinutes)), pending);
    }

    /** Cancels the medication's reminder alarm and removes its notification. */
    public void cancelPending(long medicationId) {
        cancelAlarm(medicationId);
        cancelDoseReminder(medicationId, null);
    }

    private void cancelAlarm(long medicationId) {
        alarmState.edit().remove(String.valueOf(medicationId)).apply();
        Intent intent = new Intent(context, ReminderReceiver.class).setAction(ACTION_DOSE_DUE);
        PendingIntent pending = PendingIntent.getBroadcast(context, (int) medicationId, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) {
            alarmManager.cancel(pending);
            pending.cancel();
        }
    }

    /**
     * Rebuilds every alarm. Android clears alarms on reboot and when the app is force-stopped,
     * so this runs from {@link RescheduleJobService} at boot and each time the app opens.
     */
    public void rescheduleAll() {
        EmergencyContactDao contactDao = new EmergencyContactDao(context);
        AdherenceLogDao logDao = new AdherenceLogDao(context);
        LocalDateTime now = LocalDateTime.now();
        // Every account on the phone gets its reminders, with its own alert thresholds.
        Map<Long, List<Integer>> thresholdsByUser = new HashMap<>();
        for (Medication medication : new MedicationDao(context).getEverything()) {
            List<Integer> thresholds = thresholdsByUser.get(medication.getUserId());
            if (thresholds == null) {
                thresholds = contactDao.getThresholds(medication.getUserId());
                thresholdsByUser.put(medication.getUserId(), thresholds);
            }
            LocalDateTime dueWindowStart = now.minusMinutes(thresholds.get(0));
            // A recent reminder that never fired (phone restarted, or the alarm was delayed)
            // is re-armed in the past so it shows straight away instead of being skipped.
            LocalDateTime from = now;
            LocalDateTime pending = DateTimeUtil.parseDateTime(
                    alarmState.getString(String.valueOf(medication.getId()), null));
            if (pending != null && pending.isBefore(now) && pending.isAfter(dueWindowStart)) {
                from = pending;
            }
            scheduleNotification(medication, from);
            restoreMissedChecks(medication, thresholds, logDao, now);
        }
    }

    /** Re-creates missed-dose checks for recent doses that are still waiting for an answer. */
    private void restoreMissedChecks(Medication medication, List<Integer> thresholds,
                                     AdherenceLogDao logDao, LocalDateTime now) {
        List<Integer> levels = medication.isCritical()
                ? thresholds : Collections.singletonList(thresholds.get(0));
        int longest = levels.get(levels.size() - 1);
        List<LocalDateTime> recent = DoseSchedule.doseTimesBetween(medication.getStartDateTime(),
                medication.getFrequency(), medication.getEndLocalDate(),
                now.minusMinutes(longest), now);
        for (LocalDateTime dose : recent) {
            AdherenceLog log = logDao.find(medication.getId(), DateTimeUtil.toDb(dose));
            if (log != null && !log.isMissed()) {
                continue;                               // already taken or skipped
            }
            for (int level : levels) {
                if (dose.plusMinutes(level).isAfter(now)) {
                    scheduleMissedCheck(medication, dose, level);
                    break;
                }
            }
        }
    }

    /** A reminder that fires after a few seconds, used from Settings to test notifications. */
    public void scheduleTestReminder(int seconds) {
        Intent intent = new Intent(context, ReminderReceiver.class).setAction(ACTION_TEST_REMINDER);
        PendingIntent pending = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        setAlarm(System.currentTimeMillis() + seconds * 1000L, pending);
    }

    private void setAlarm(long triggerAtMillis, PendingIntent pending) {
        try {
            if (canScheduleExact(context)) {
                // Fires on time even in Doze mode (NFR-1).
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending);
                return;
            }
        } catch (SecurityException ignored) {
            // permission was revoked between the check and the call – use an inexact alarm
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending);
    }

    // =================================================================== notifications

    /** "Time for Metformin" with Taken / Skip buttons. */
    public void showDoseReminder(Medication medication, LocalDateTime doseTime) {
        String time = DateTimeUtil.toDb(doseTime);
        // On a shared phone, say whose medicine it is: "Albatool: time for Metformin".
        UserDao userDao = new UserDao(context);
        User owner = userDao.count() > 1 ? userDao.getById(medication.getUserId()) : null;
        String title = owner == null
                ? context.getString(R.string.notif_dose_title, medication.getName())
                : context.getString(R.string.notif_dose_title_for, owner.getFirstName(), medication.getName());
        String text = context.getString(R.string.notif_dose_text, medication.getDosage(),
                DateTimeUtil.formatTime(context, doseTime));

        Bundle extras = new Bundle();
        extras.putString(EXTRA_SCHEDULED_TIME, time);

        Notification notification = new Notification.Builder(context, CHANNEL_REMINDERS)
                .setSmallIcon(R.drawable.ic_stat_pill)
                .setColor(context.getColor(R.color.brand_primary))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setWhen(DateTimeUtil.toEpochMillis(doseTime))
                .setShowWhen(true)
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion(CHANNEL_REMINDERS))
                .setLargeIcon(PillStyle.toBitmap(context, medication.getPillShape(),
                        medication.getPillColor(), LARGE_ICON_PX))
                .setContentIntent(openAppIntent())
                .addExtras(extras)
                .addAction(doseAction(R.drawable.ic_check, R.string.action_taken,
                        ACTION_TAKEN, medication.getId(), time))
                .addAction(doseAction(R.drawable.ic_close, R.string.action_skip,
                        ACTION_SKIP, medication.getId(), time))
                .build();
        post((int) medication.getId(), notification);
    }

    /**
     * Tells the user a critical dose was missed. If no text could be sent automatically,
     * tapping the notification opens the SMS app addressed to the carers.
     */
    public void showMissedAlert(Medication medication, LocalDateTime doseTime,
                                List<String> textedNames, List<EmergencyContact> allContacts) {
        String timeText = DateTimeUtil.formatTime(context, doseTime);
        String title = context.getString(R.string.notif_missed_title, medication.getName());
        String text;
        PendingIntent tapAction;
        if (!textedNames.isEmpty()) {
            text = context.getString(R.string.notif_missed_texted, medication.getName(), timeText,
                    TextUtils.join(", ", textedNames));
            tapAction = openAppIntent();
        } else if (!allContacts.isEmpty()) {
            text = context.getString(R.string.notif_missed_tap_to_text, medication.getName(), timeText);
            tapAction = PendingIntent.getActivity(context, (int) medication.getId(),
                    smsIntent(context, allContacts, missedSmsText(medication, doseTime)),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            text = context.getString(R.string.notif_missed_no_contacts, medication.getName(), timeText);
            tapAction = openAppIntent();
        }

        Notification notification = new Notification.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_pill)
                .setColor(context.getColor(R.color.brand_danger))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion(CHANNEL_ALERTS))
                .setContentIntent(tapAction)
                .build();
        post(ALERT_ID_OFFSET + (int) medication.getId(), notification);
    }

    public void showTestReminder() {
        Notification notification = new Notification.Builder(context, CHANNEL_REMINDERS)
                .setSmallIcon(R.drawable.ic_stat_pill)
                .setColor(context.getColor(R.color.brand_primary))
                .setContentTitle(context.getString(R.string.notif_test_title))
                .setContentText(context.getString(R.string.notif_test_text))
                .setStyle(new Notification.BigTextStyle()
                        .bigText(context.getString(R.string.notif_test_text)))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(openAppIntent())
                .build();
        post(TEST_NOTIFICATION_ID, notification);
    }

    /**
     * Removes the reminder for a medication. When {@code scheduledTime} is given, the
     * notification is removed only if it belongs to that dose (a newer dose may be showing).
     */
    public void cancelDoseReminder(long medicationId, String scheduledTime) {
        if (scheduledTime == null) {
            notificationManager.cancel((int) medicationId);
            return;
        }
        for (StatusBarNotification sbn : notificationManager.getActiveNotifications()) {
            if (sbn.getId() == (int) medicationId) {
                String shownTime = sbn.getNotification().extras.getString(EXTRA_SCHEDULED_TIME);
                if (shownTime == null || shownTime.equals(scheduledTime)) {
                    notificationManager.cancel((int) medicationId);
                }
            }
        }
    }

    /** Tells open screens (MainActivity) to reload. Limited to this app with setPackage. */
    public static void notifyDataChanged(Context context) {
        context.sendBroadcast(new Intent(ACTION_DATA_CHANGED).setPackage(context.getPackageName()));
    }

    /** SMS text sent to carers when a critical dose is missed (includes the user's name). */
    public String missedSmsText(Medication medication, LocalDateTime doseTime) {
        User user = new UserDao(context).getById(medication.getUserId());
        String who = user == null ? context.getString(R.string.default_user_name) : user.getFirstName();
        return context.getString(R.string.sms_missed_dose, who, medication.getName(),
                medication.getDosage(), DateTimeUtil.friendlyDateTime(context, doseTime));
    }

    /** What the phone says out loud: "Time for Amlodipine, the orange capsule. Take 5 mg." */
    public String spokenText(Medication medication) {
        return context.getString(R.string.tts_dose, medication.getName(),
                PillStyle.describe(context, medication.getPillShape(), medication.getPillColor()),
                medication.getDosage());
    }

    /** Context in the app's language, for code that needs to speak or format text. */
    public Context localizedContext() {
        return context;
    }

    /** Opens the SMS app with all carers' numbers and a pre-filled message (implicit intent). */
    public static Intent smsIntent(Context context, List<EmergencyContact> contacts, String body) {
        List<String> numbers = new ArrayList<>();
        for (EmergencyContact contact : contacts) {
            numbers.add(contact.getPhoneNumber());
        }
        Intent intent = new Intent(Intent.ACTION_SENDTO,
                Uri.parse("smsto:" + TextUtils.join(";", numbers)));
        intent.putExtra("sms_body", body);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

    // =================================================================== helpers

    private Notification.Action doseAction(int icon, int label, String action,
                                           long medicationId, String scheduledTime) {
        Intent intent = new Intent(context, DoseActionReceiver.class)
                .setAction(action)
                .putExtra(EXTRA_MEDICATION_ID, medicationId)
                .putExtra(EXTRA_SCHEDULED_TIME, scheduledTime);
        PendingIntent pending = PendingIntent.getBroadcast(context, (int) medicationId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(Icon.createWithResource(context, icon),
                context.getString(label), pending).build();
    }

    /** What the lock screen shows instead of the medicine name (privacy, NFR-2). */
    private Notification publicVersion(String channel) {
        return new Notification.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_pill)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(context.getString(R.string.notif_public_text))
                .build();
    }

    private PendingIntent openAppIntent() {
        Intent intent = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void post(int id, Notification notification) {
        if (!notificationManager.areNotificationsEnabled()) {
            return;                         // user has not allowed notifications
        }
        notificationManager.notify(id, notification);
    }
}
