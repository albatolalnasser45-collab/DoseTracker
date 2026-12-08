package com.cs526.dosetracker.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.cs526.dosetracker.model.Medication;

import java.util.ArrayList;
import java.util.List;

import static com.cs526.dosetracker.data.DatabaseHelper.MED_DOSAGE;
import static com.cs526.dosetracker.data.DatabaseHelper.MED_END_DATE;
import static com.cs526.dosetracker.data.DatabaseHelper.MED_FREQUENCY;
import static com.cs526.dosetracker.data.DatabaseHelper.MED_ID;
import static com.cs526.dosetracker.data.DatabaseHelper.MED_IS_CRITICAL;
import static com.cs526.dosetracker.data.DatabaseHelper.MED_NAME;
import static com.cs526.dosetracker.data.DatabaseHelper.MED_PILL_COLOR;
import static com.cs526.dosetracker.data.DatabaseHelper.MED_PILL_SHAPE;
import static com.cs526.dosetracker.data.DatabaseHelper.MED_START_DATE;
import static com.cs526.dosetracker.data.DatabaseHelper.MED_USER_ID;
import static com.cs526.dosetracker.data.DatabaseHelper.TABLE_MEDICATIONS;

/** Create / read / update / delete for the medications table (FR-1). */
public class MedicationDao {

    private final DatabaseHelper helper;

    public MedicationDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    public long insert(Medication medication) {
        SQLiteDatabase db = helper.getWritableDatabase();
        long id = db.insertOrThrow(TABLE_MEDICATIONS, null, toValues(medication));
        medication.setId(id);
        return id;
    }

    public int update(Medication medication) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(TABLE_MEDICATIONS, toValues(medication),
                MED_ID + " = ?", new String[]{String.valueOf(medication.getId())});
    }

    /** Deleting a medication also deletes its log rows (ON DELETE CASCADE). */
    public int delete(long id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(TABLE_MEDICATIONS, MED_ID + " = ?", new String[]{String.valueOf(id)});
    }

    public Medication getById(long id) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(TABLE_MEDICATIONS, null, MED_ID + " = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? fromCursor(c) : null;
        }
    }

    /** Medicines of one account, A–Z. */
    public List<Medication> getAll(long userId) {
        return query(MED_USER_ID + " = ?", new String[]{String.valueOf(userId)});
    }

    /** Medicines of every account (reminders run for everyone who uses this phone). */
    public List<Medication> getEverything() {
        return query(null, null);
    }

    private List<Medication> query(String where, String[] args) {
        List<Medication> list = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(TABLE_MEDICATIONS, null, where, args, null, null,
                MED_NAME + " COLLATE NOCASE ASC")) {
            while (c.moveToNext()) {
                list.add(fromCursor(c));
            }
        }
        return list;
    }

    private static ContentValues toValues(Medication m) {
        ContentValues v = new ContentValues();
        v.put(MED_NAME, m.getName());
        v.put(MED_DOSAGE, m.getDosage());
        v.put(MED_FREQUENCY, m.getFrequency());
        v.put(MED_START_DATE, m.getStartDate());
        v.put(MED_END_DATE, m.getEndDate());
        v.put(MED_IS_CRITICAL, m.isCritical() ? 1 : 0);
        v.put(MED_PILL_SHAPE, m.getPillShape());
        v.put(MED_PILL_COLOR, m.getPillColor());
        if (m.getUserId() > 0) {
            v.put(MED_USER_ID, m.getUserId());
        } else {
            v.putNull(MED_USER_ID);
        }
        return v;
    }

    private static Medication fromCursor(Cursor c) {
        Medication m = new Medication();
        m.setId(c.getLong(c.getColumnIndexOrThrow(MED_ID)));
        m.setName(c.getString(c.getColumnIndexOrThrow(MED_NAME)));
        m.setDosage(c.getString(c.getColumnIndexOrThrow(MED_DOSAGE)));
        m.setFrequency(c.getInt(c.getColumnIndexOrThrow(MED_FREQUENCY)));
        m.setStartDate(c.getString(c.getColumnIndexOrThrow(MED_START_DATE)));
        m.setEndDate(c.getString(c.getColumnIndexOrThrow(MED_END_DATE)));
        m.setCritical(c.getInt(c.getColumnIndexOrThrow(MED_IS_CRITICAL)) == 1);
        m.setPillShape(c.getString(c.getColumnIndexOrThrow(MED_PILL_SHAPE)));
        m.setPillColor(c.getString(c.getColumnIndexOrThrow(MED_PILL_COLOR)));
        int owner = c.getColumnIndexOrThrow(MED_USER_ID);
        m.setUserId(c.isNull(owner) ? 0 : c.getLong(owner));
        return m;
    }
}
