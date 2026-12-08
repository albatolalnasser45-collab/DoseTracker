package com.cs526.dosetracker.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;

import com.cs526.dosetracker.model.User;

import java.util.ArrayList;
import java.util.List;

import static com.cs526.dosetracker.data.DatabaseHelper.CONTACT_USER_ID;
import static com.cs526.dosetracker.data.DatabaseHelper.MED_USER_ID;
import static com.cs526.dosetracker.data.DatabaseHelper.TABLE_CONTACTS;
import static com.cs526.dosetracker.data.DatabaseHelper.TABLE_MEDICATIONS;
import static com.cs526.dosetracker.data.DatabaseHelper.TABLE_USERS;
import static com.cs526.dosetracker.data.DatabaseHelper.USER_CREATED_AT;
import static com.cs526.dosetracker.data.DatabaseHelper.USER_FULL_NAME;
import static com.cs526.dosetracker.data.DatabaseHelper.USER_ID;
import static com.cs526.dosetracker.data.DatabaseHelper.USER_PIN_HASH;
import static com.cs526.dosetracker.data.DatabaseHelper.USER_PIN_SALT;
import static com.cs526.dosetracker.data.DatabaseHelper.USER_REQUIRE_PIN;

/** Reads and writes the users table. Several people can have an account on one phone. */
public class UserDao {

    private final DatabaseHelper helper;

    public UserDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    public User getById(long id) {
        if (id <= 0) {
            return null;
        }
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(TABLE_USERS, null, USER_ID + " = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? fromCursor(c) : null;
        }
    }

    /** The oldest account, used when updating from a version that had only one account. */
    public User getFirst() {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(TABLE_USERS, null, null, null, null, null, USER_ID + " ASC", "1")) {
            return c.moveToFirst() ? fromCursor(c) : null;
        }
    }

    /** All accounts A–Z, for the "Who is using DoseTracker?" list. */
    public List<User> getAll() {
        List<User> list = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(TABLE_USERS, null, null, null, null, null,
                USER_FULL_NAME + " COLLATE NOCASE ASC")) {
            while (c.moveToNext()) {
                list.add(fromCursor(c));
            }
        }
        return list;
    }

    public int count() {
        return (int) DatabaseUtils.queryNumEntries(helper.getReadableDatabase(), TABLE_USERS);
    }

    /** Two accounts with the same name would be confusing in the list, so names are unique. */
    public boolean nameExists(String fullName, long exceptId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(TABLE_USERS, new String[]{USER_ID},
                USER_FULL_NAME + " = ? COLLATE NOCASE AND " + USER_ID + " != ?",
                new String[]{fullName.trim(), String.valueOf(exceptId)}, null, null, null)) {
            return c.moveToFirst();
        }
    }

    public long insert(User user) {
        SQLiteDatabase db = helper.getWritableDatabase();
        long id = db.insertOrThrow(TABLE_USERS, null, toValues(user));
        user.setId(id);
        return id;
    }

    public int update(User user) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(TABLE_USERS, toValues(user), USER_ID + " = ?",
                new String[]{String.valueOf(user.getId())});
    }

    /** Deletes the account; its medicines, history and contacts go with it (ON DELETE CASCADE). */
    public int delete(long id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(TABLE_USERS, USER_ID + " = ?", new String[]{String.valueOf(id)});
    }

    /**
     * Medicines and contacts saved before the first account existed (data from version 1)
     * are given to the first account that is created.
     */
    public void adoptUnownedData(long userId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues medOwner = new ContentValues();
        medOwner.put(MED_USER_ID, userId);
        db.update(TABLE_MEDICATIONS, medOwner, MED_USER_ID + " IS NULL", null);
        ContentValues contactOwner = new ContentValues();
        contactOwner.put(CONTACT_USER_ID, userId);
        db.update(TABLE_CONTACTS, contactOwner, CONTACT_USER_ID + " IS NULL", null);
    }

    private static ContentValues toValues(User u) {
        ContentValues v = new ContentValues();
        v.put(USER_FULL_NAME, u.getFullName());
        v.put(USER_PIN_HASH, u.getPinHash());
        v.put(USER_PIN_SALT, u.getPinSalt());
        v.put(USER_REQUIRE_PIN, u.isRequirePin() ? 1 : 0);
        v.put(USER_CREATED_AT, u.getCreatedAt());
        return v;
    }

    private static User fromCursor(Cursor c) {
        User u = new User();
        u.setId(c.getLong(c.getColumnIndexOrThrow(USER_ID)));
        u.setFullName(c.getString(c.getColumnIndexOrThrow(USER_FULL_NAME)));
        u.setPinHash(c.getString(c.getColumnIndexOrThrow(USER_PIN_HASH)));
        u.setPinSalt(c.getString(c.getColumnIndexOrThrow(USER_PIN_SALT)));
        u.setRequirePin(c.getInt(c.getColumnIndexOrThrow(USER_REQUIRE_PIN)) == 1);
        u.setCreatedAt(c.getString(c.getColumnIndexOrThrow(USER_CREATED_AT)));
        return u;
    }
}
