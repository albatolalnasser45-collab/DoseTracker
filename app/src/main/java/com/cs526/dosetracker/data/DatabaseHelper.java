package com.cs526.dosetracker.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * Creates, opens and upgrades the local SQLite database "dosetracker.db".
 * All data stays on the phone (NFR-2); the file lives in the app's private storage,
 * which other apps cannot read.
 *
 * Version history
 *   1 – medications, adherence_logs, emergency_contacts (as in the proposal)
 *   2 – users table (sign-in) and pill_shape / pill_color columns on medications
 *   3 – several accounts per phone: medications and emergency_contacts belong to a user
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "dosetracker.db";
    public static final int DATABASE_VERSION = 3;

    // ---------------------------------------------------------------- table: medications
    public static final String TABLE_MEDICATIONS = "medications";
    public static final String MED_ID = "id";
    public static final String MED_NAME = "name";
    public static final String MED_DOSAGE = "dosage";
    public static final String MED_FREQUENCY = "frequency";
    public static final String MED_START_DATE = "start_date";
    public static final String MED_END_DATE = "end_date";
    public static final String MED_IS_CRITICAL = "is_critical";
    public static final String MED_PILL_SHAPE = "pill_shape";      // since v2
    public static final String MED_PILL_COLOR = "pill_color";      // since v2
    public static final String MED_USER_ID = "user_id";            // since v3

    // ---------------------------------------------------------------- table: adherence_logs
    public static final String TABLE_LOGS = "adherence_logs";
    public static final String LOG_ID = "id";
    public static final String LOG_MEDICATION_ID = "medication_id";
    public static final String LOG_SCHEDULED_TIME = "scheduled_time";
    public static final String LOG_ACTUAL_TIME = "actual_time";
    public static final String LOG_STATUS = "status";

    // ---------------------------------------------------------------- table: emergency_contacts
    public static final String TABLE_CONTACTS = "emergency_contacts";
    public static final String CONTACT_ID = "id";
    public static final String CONTACT_FULL_NAME = "full_name";
    public static final String CONTACT_PHONE = "phone_number";
    public static final String CONTACT_RELATIONSHIP = "relationship";
    public static final String CONTACT_THRESHOLD = "notification_threshold";
    public static final String CONTACT_USER_ID = "user_id";        // since v3

    // ---------------------------------------------------------------- table: users (since v2)
    public static final String TABLE_USERS = "users";
    public static final String USER_ID = "id";
    public static final String USER_FULL_NAME = "full_name";
    public static final String USER_PIN_HASH = "pin_hash";
    public static final String USER_PIN_SALT = "pin_salt";
    public static final String USER_REQUIRE_PIN = "require_pin";
    public static final String USER_CREATED_AT = "created_at";

    static final String SQL_CREATE_MEDICATIONS =
            "CREATE TABLE " + TABLE_MEDICATIONS + " ("
                    + MED_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + MED_NAME + " TEXT NOT NULL, "
                    + MED_DOSAGE + " TEXT NOT NULL, "
                    + MED_FREQUENCY + " INTEGER NOT NULL CHECK (" + MED_FREQUENCY + " > 0), "
                    + MED_START_DATE + " TEXT NOT NULL, "
                    + MED_END_DATE + " TEXT, "
                    + MED_IS_CRITICAL + " INTEGER NOT NULL DEFAULT 0 CHECK (" + MED_IS_CRITICAL + " IN (0, 1)), "
                    + MED_PILL_SHAPE + " TEXT NOT NULL DEFAULT 'TABLET', "
                    + MED_PILL_COLOR + " TEXT NOT NULL DEFAULT 'WHITE', "
                    + MED_USER_ID + " INTEGER REFERENCES " + "users" + "(id) ON DELETE CASCADE"
                    + ")";

    static final String SQL_CREATE_LOGS =
            "CREATE TABLE " + TABLE_LOGS + " ("
                    + LOG_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + LOG_MEDICATION_ID + " INTEGER NOT NULL REFERENCES "
                    + TABLE_MEDICATIONS + "(" + MED_ID + ") ON DELETE CASCADE, "
                    + LOG_SCHEDULED_TIME + " TEXT NOT NULL, "
                    + LOG_ACTUAL_TIME + " TEXT, "
                    + LOG_STATUS + " TEXT NOT NULL CHECK (" + LOG_STATUS
                    + " IN ('TAKEN', 'SKIPPED', 'MISSED'))"
                    + ")";

    /** One log row per dose: the same medication + scheduled time can only be recorded once. */
    static final String SQL_CREATE_LOGS_INDEX =
            "CREATE UNIQUE INDEX idx_logs_medication_time ON " + TABLE_LOGS
                    + " (" + LOG_MEDICATION_ID + ", " + LOG_SCHEDULED_TIME + ")";

    static final String SQL_CREATE_CONTACTS =
            "CREATE TABLE " + TABLE_CONTACTS + " ("
                    + CONTACT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + CONTACT_FULL_NAME + " TEXT NOT NULL, "
                    + CONTACT_PHONE + " TEXT NOT NULL, "
                    + CONTACT_RELATIONSHIP + " TEXT, "
                    + CONTACT_THRESHOLD + " INTEGER NOT NULL DEFAULT 120, "
                    + CONTACT_USER_ID + " INTEGER REFERENCES " + "users" + "(id) ON DELETE CASCADE"
                    + ")";

    /** The PIN itself is never stored: only a salted SHA-256 hash. */
    static final String SQL_CREATE_USERS =
            "CREATE TABLE " + TABLE_USERS + " ("
                    + USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + USER_FULL_NAME + " TEXT NOT NULL, "
                    + USER_PIN_HASH + " TEXT NOT NULL, "
                    + USER_PIN_SALT + " TEXT NOT NULL, "
                    + USER_REQUIRE_PIN + " INTEGER NOT NULL DEFAULT 1 CHECK (" + USER_REQUIRE_PIN + " IN (0, 1)), "
                    + USER_CREATED_AT + " TEXT NOT NULL"
                    + ")";

    /** Version 1 → 2: keep every existing medicine, log and contact. */
    static final String[] SQL_UPGRADE_TO_V2 = {
            "ALTER TABLE " + TABLE_MEDICATIONS + " ADD COLUMN "
                    + MED_PILL_SHAPE + " TEXT NOT NULL DEFAULT 'TABLET'",
            "ALTER TABLE " + TABLE_MEDICATIONS + " ADD COLUMN "
                    + MED_PILL_COLOR + " TEXT NOT NULL DEFAULT 'WHITE'",
            SQL_CREATE_USERS
    };

    static final String SQL_CREATE_MEDICATIONS_USER_INDEX =
            "CREATE INDEX idx_medications_user ON " + TABLE_MEDICATIONS + " (" + MED_USER_ID + ")";
    static final String SQL_CREATE_CONTACTS_USER_INDEX =
            "CREATE INDEX idx_contacts_user ON " + TABLE_CONTACTS + " (" + CONTACT_USER_ID + ")";

    /**
     * Version 2 → 3: medicines and contacts get an owner. Existing rows go to the first
     * account; if there is no account yet they stay unowned and the first account created
     * adopts them (UserDao.adoptUnownedData). Deleting a user deletes their data (CASCADE).
     */
    static final String[] SQL_UPGRADE_TO_V3 = {
            "ALTER TABLE " + TABLE_MEDICATIONS + " ADD COLUMN " + MED_USER_ID
                    + " INTEGER REFERENCES users(id) ON DELETE CASCADE",
            "ALTER TABLE " + TABLE_CONTACTS + " ADD COLUMN " + CONTACT_USER_ID
                    + " INTEGER REFERENCES users(id) ON DELETE CASCADE",
            "UPDATE " + TABLE_MEDICATIONS + " SET " + MED_USER_ID + " = (SELECT MIN(id) FROM users)",
            "UPDATE " + TABLE_CONTACTS + " SET " + CONTACT_USER_ID + " = (SELECT MIN(id) FROM users)",
            SQL_CREATE_MEDICATIONS_USER_INDEX,
            SQL_CREATE_CONTACTS_USER_INDEX
    };

    private static DatabaseHelper instance;

    /** One shared helper for the whole app (SQLiteOpenHelper is thread-safe). */
    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);   // needed for ON DELETE CASCADE
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_USERS);
        db.execSQL(SQL_CREATE_MEDICATIONS);
        db.execSQL(SQL_CREATE_LOGS);
        db.execSQL(SQL_CREATE_LOGS_INDEX);
        db.execSQL(SQL_CREATE_CONTACTS);
        db.execSQL(SQL_CREATE_MEDICATIONS_USER_INDEX);
        db.execSQL(SQL_CREATE_CONTACTS_USER_INDEX);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            for (String sql : SQL_UPGRADE_TO_V2) {
                db.execSQL(sql);
            }
        }
        if (oldVersion < 3) {
            for (String sql : SQL_UPGRADE_TO_V3) {
                db.execSQL(sql);
            }
        }
    }
}
