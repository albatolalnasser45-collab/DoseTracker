package com.cs526.dosetracker.ui;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.EmergencyContactDao;
import com.cs526.dosetracker.model.EmergencyContact;
import com.cs526.dosetracker.notify.RescheduleJobService;

/** Add, edit or delete an emergency contact. */
public class ContactEditActivity extends BaseActivity {

    public static final String EXTRA_CONTACT_ID = "contact_id";

    private static final int REQUEST_PICK_CONTACT = 20;
    private static final int REQUEST_SEND_SMS = 21;

    private EmergencyContactDao dao;
    private EmergencyContact editing;          // null when adding

    private EditText nameInput;
    private EditText phoneInput;
    private EditText relationshipInput;
    private Spinner thresholdSpinner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isRedirected()) {
            return;
        }
        setContentView(R.layout.activity_contact_edit);
        dao = new EmergencyContactDao(this);

        nameInput = findViewById(R.id.input_contact_name);
        phoneInput = findViewById(R.id.input_phone);
        relationshipInput = findViewById(R.id.input_relationship);
        thresholdSpinner = findViewById(R.id.spinner_threshold);
        Button deleteButton = findViewById(R.id.btn_delete_contact);

        ArrayAdapter<String> thresholdAdapter = new ArrayAdapter<>(this, R.layout.item_spinner,
                getResources().getStringArray(R.array.threshold_labels));
        thresholdAdapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        thresholdSpinner.setAdapter(thresholdAdapter);
        thresholdSpinner.setSelection(EmergencyContact.thresholdIndex(EmergencyContact.DEFAULT_THRESHOLD_MINUTES));

        long id = getIntent().getLongExtra(EXTRA_CONTACT_ID, -1);
        if (id != -1) {
            editing = dao.getById(id);
            if (editing != null && editing.getUserId() != currentUserId()) {
                editing = null;                 // belongs to another account
            }
        }
        if (editing != null) {
            setTopBarTitle(R.string.title_edit_contact);
            nameInput.setText(editing.getFullName());
            phoneInput.setText(editing.getPhoneNumber());
            relationshipInput.setText(editing.getRelationship());
            thresholdSpinner.setSelection(EmergencyContact.thresholdIndex(editing.getNotificationThreshold()));
            deleteButton.setVisibility(View.VISIBLE);
        } else {
            setTopBarTitle(R.string.title_add_contact);
        }

        findViewById(R.id.btn_pick_contact).setOnClickListener(v -> pickFromPhoneContacts());
        findViewById(R.id.btn_save_contact).setOnClickListener(v -> save());
        deleteButton.setOnClickListener(v -> confirmDelete());
    }

    // =================================================================== pick from phone book

    /** Implicit intent: the phone's Contacts app returns the chosen number (no permission needed). */
    private void pickFromPhoneContacts() {
        Intent pick = new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
        try {
            startActivityForResult(pick, REQUEST_PICK_CONTACT);
        } catch (ActivityNotFoundException e) {
            toast(R.string.toast_no_app);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PICK_CONTACT || resultCode != RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        String[] projection = {
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
        };
        try (Cursor c = getContentResolver().query(uri, projection, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                nameInput.setText(c.getString(0));
                phoneInput.setText(c.getString(1));
            }
        } catch (SecurityException e) {
            toast(R.string.toast_no_app);
        }
    }

    // =================================================================== save / delete

    private void save() {
        EmergencyContact contact = editing != null ? editing : new EmergencyContact();
        contact.setFullName(nameInput.getText().toString().trim());
        contact.setPhoneNumber(phoneInput.getText().toString().trim());
        contact.setRelationship(relationshipInput.getText().toString().trim());
        int index = Math.max(0, thresholdSpinner.getSelectedItemPosition());
        contact.setNotificationThreshold(EmergencyContact.THRESHOLD_OPTIONS[index]);

        switch (contact.validateContact()) {
            case EmergencyContact.ERROR_NAME:
                nameInput.setError(getString(R.string.error_contact_name));
                nameInput.requestFocus();
                return;
            case EmergencyContact.ERROR_PHONE:
                phoneInput.setError(getString(R.string.error_phone));
                phoneInput.requestFocus();
                return;
            case EmergencyContact.ERROR_THRESHOLD:
                toast(R.string.error_threshold);
                return;
            default:
                break;
        }

        if (editing != null) {
            dao.update(contact);
        } else {
            contact.setUserId(currentUserId());
            dao.insert(contact);
        }
        RescheduleJobService.enqueue(this);         // thresholds may have changed
        toast(R.string.toast_contact_saved);

        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            explainSmsPermission();
        } else {
            finish();
        }
    }

    /** Explains why text messages are needed before Android asks for the permission. */
    private void explainSmsPermission() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_sms_title)
                .setMessage(R.string.dialog_sms_message)
                .setPositiveButton(R.string.action_allow, (dialog, which) ->
                        requestPermissions(new String[]{Manifest.permission.SEND_SMS}, REQUEST_SEND_SMS))
                .setNegativeButton(R.string.action_not_now, (dialog, which) -> finish())
                .setCancelable(false)
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_SEND_SMS) {
            finish();
        }
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_delete_contact_title, editing.getFullName()))
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    dao.delete(editing.getId());
                    RescheduleJobService.enqueue(this);
                    toast(R.string.toast_deleted);
                    finish();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }
}
