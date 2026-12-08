package com.cs526.dosetracker.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.cs526.dosetracker.model.EmergencyContact;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import static com.cs526.dosetracker.data.DatabaseHelper.CONTACT_FULL_NAME;
import static com.cs526.dosetracker.data.DatabaseHelper.CONTACT_ID;
import static com.cs526.dosetracker.data.DatabaseHelper.CONTACT_PHONE;
import static com.cs526.dosetracker.data.DatabaseHelper.CONTACT_RELATIONSHIP;
import static com.cs526.dosetracker.data.DatabaseHelper.CONTACT_THRESHOLD;
import static com.cs526.dosetracker.data.DatabaseHelper.CONTACT_USER_ID;
import static com.cs526.dosetracker.data.DatabaseHelper.TABLE_CONTACTS;

/** Create / read / update / delete for the emergency_contacts table (FR-4). */
public class EmergencyContactDao {

    private final DatabaseHelper helper;

    public EmergencyContactDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    public long insert(EmergencyContact contact) {
        SQLiteDatabase db = helper.getWritableDatabase();
        long id = db.insertOrThrow(TABLE_CONTACTS, null, toValues(contact));
        contact.setId(id);
        return id;
    }

    public int update(EmergencyContact contact) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(TABLE_CONTACTS, toValues(contact), CONTACT_ID + " = ?",
                new String[]{String.valueOf(contact.getId())});
    }

    public int delete(long id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(TABLE_CONTACTS, CONTACT_ID + " = ?", new String[]{String.valueOf(id)});
    }

    public EmergencyContact getById(long id) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(TABLE_CONTACTS, null, CONTACT_ID + " = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? fromCursor(c) : null;
        }
    }

    /** One account's contacts; the first one added is the main carer used first by SOS. */
    public List<EmergencyContact> getAll(long userId) {
        List<EmergencyContact> list = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        // userId 0 = contacts not yet owned by an account (old data before the first sign-up)
        String where = userId > 0 ? CONTACT_USER_ID + " = ?" : CONTACT_USER_ID + " IS NULL";
        String[] args = userId > 0 ? new String[]{String.valueOf(userId)} : null;
        try (Cursor c = db.query(TABLE_CONTACTS, null, where, args, null, null,
                CONTACT_ID + " ASC")) {
            while (c.moveToNext()) {
                list.add(fromCursor(c));
            }
        }
        return list;
    }

    /** Distinct alert thresholds of one account, smallest first; [120] when it has no contacts. */
    public List<Integer> getThresholds(long userId) {
        TreeSet<Integer> set = new TreeSet<>();
        for (EmergencyContact contact : getAll(userId)) {
            set.add(contact.getNotificationThreshold());
        }
        if (set.isEmpty()) {
            set.add(EmergencyContact.DEFAULT_THRESHOLD_MINUTES);
        }
        return new ArrayList<>(set);
    }

    /** A dose counts as missed after the account's smallest contact threshold (120 min by default). */
    public int getMissedThresholdMinutes(long userId) {
        return getThresholds(userId).get(0);
    }

    private static ContentValues toValues(EmergencyContact c) {
        ContentValues v = new ContentValues();
        v.put(CONTACT_FULL_NAME, c.getFullName());
        v.put(CONTACT_PHONE, c.getPhoneNumber());
        v.put(CONTACT_RELATIONSHIP, c.getRelationship());
        v.put(CONTACT_THRESHOLD, c.getNotificationThreshold());
        if (c.getUserId() > 0) {
            v.put(CONTACT_USER_ID, c.getUserId());
        } else {
            v.putNull(CONTACT_USER_ID);
        }
        return v;
    }

    private static EmergencyContact fromCursor(Cursor c) {
        EmergencyContact contact = new EmergencyContact();
        contact.setId(c.getLong(c.getColumnIndexOrThrow(CONTACT_ID)));
        contact.setFullName(c.getString(c.getColumnIndexOrThrow(CONTACT_FULL_NAME)));
        contact.setPhoneNumber(c.getString(c.getColumnIndexOrThrow(CONTACT_PHONE)));
        contact.setRelationship(c.getString(c.getColumnIndexOrThrow(CONTACT_RELATIONSHIP)));
        contact.setNotificationThreshold(c.getInt(c.getColumnIndexOrThrow(CONTACT_THRESHOLD)));
        int owner = c.getColumnIndexOrThrow(CONTACT_USER_ID);
        contact.setUserId(c.isNull(owner) ? 0 : c.getLong(owner));
        return contact;
    }
}
