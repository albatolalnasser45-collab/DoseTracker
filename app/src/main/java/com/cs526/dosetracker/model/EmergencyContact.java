package com.cs526.dosetracker.model;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telephony.SmsManager;
import android.util.Log;

import com.cs526.dosetracker.R;

import java.util.ArrayList;

/** A carer or relative to contact in an emergency. Maps to the "emergency_contacts" table. */
public class EmergencyContact {

    public static final int DEFAULT_THRESHOLD_MINUTES = 120;

    /** Threshold choices in the form, in minutes. Order matches R.array.threshold_labels. */
    public static final int[] THRESHOLD_OPTIONS = {30, 60, 120, 180, 240, 360};

    /** Results of {@link #validateContact()}. */
    public static final int VALID = 0;
    public static final int ERROR_NAME = 1;
    public static final int ERROR_PHONE = 2;
    public static final int ERROR_THRESHOLD = 3;

    private static final String TAG = "EmergencyContact";

    private long id = -1;
    private long userId;            // owner account (database v3); 0 = none
    private String fullName;
    private String phoneNumber;
    private String relationship;
    private int notificationThreshold = DEFAULT_THRESHOLD_MINUTES;

    public EmergencyContact() {
    }

    public EmergencyContact(String fullName, String phoneNumber, String relationship,
                            int notificationThreshold) {
        this.fullName = fullName;
        this.phoneNumber = phoneNumber;
        this.relationship = relationship;
        this.notificationThreshold = notificationThreshold;
    }

    /** Checks the fields before saving. Returns {@link #VALID} or one of the ERROR_ codes. */
    public int validateContact() {
        if (fullName == null || fullName.trim().isEmpty()) {
            return ERROR_NAME;
        }
        String digits = phoneNumber == null ? "" : phoneNumber.replaceAll("[^0-9]", "");
        if (phoneNumber == null || !phoneNumber.trim().matches("\\+?[0-9 ()\\-]+")
                || digits.length() < 3 || digits.length() > 15) {
            return ERROR_PHONE;
        }
        if (notificationThreshold < 15 || notificationThreshold > 24 * 60) {
            return ERROR_THRESHOLD;
        }
        return VALID;
    }

    /** Human label such as "2 hours" for a threshold in minutes. */
    public static String thresholdLabel(Context context, int minutes) {
        String[] labels = context.getResources().getStringArray(R.array.threshold_labels);
        for (int i = 0; i < THRESHOLD_OPTIONS.length && i < labels.length; i++) {
            if (THRESHOLD_OPTIONS[i] == minutes) {
                return labels[i];
            }
        }
        return context.getString(R.string.threshold_minutes, minutes);
    }

    public static int thresholdIndex(int minutes) {
        for (int i = 0; i < THRESHOLD_OPTIONS.length; i++) {
            if (THRESHOLD_OPTIONS[i] == minutes) {
                return i;
            }
        }
        return 2;   // 2 hours
    }

    /**
     * Sends a text message to this contact. Returns true if the SMS was handed to the
     * phone's SMS service, false if the SEND_SMS permission is missing or sending failed.
     */
    @SuppressWarnings("deprecation")   // SmsManager.getDefault() is only used before Android 12
    public boolean sendAlert(Context context, String message) {
        if (context.checkSelfPermission(Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        try {
            SmsManager sms;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                sms = context.getSystemService(SmsManager.class);
            } else {
                sms = SmsManager.getDefault();
            }
            if (sms == null) {
                return false;
            }
            ArrayList<String> parts = sms.divideMessage(message);
            sms.sendMultipartTextMessage(phoneNumber, null, parts, null, null);
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not send SMS alert", e);
            return false;
        }
    }

    // ------------------------------------------------------------------ getters / setters

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getRelationship() {
        return relationship;
    }

    public void setRelationship(String relationship) {
        this.relationship = relationship;
    }

    public int getNotificationThreshold() {
        return notificationThreshold;
    }

    public void setNotificationThreshold(int notificationThreshold) {
        this.notificationThreshold = notificationThreshold;
    }
}
