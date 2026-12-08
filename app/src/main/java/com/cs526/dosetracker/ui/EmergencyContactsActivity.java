package com.cs526.dosetracker.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ListView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.EmergencyContactDao;

/** Carers who can be called with SOS and who are texted when a critical dose is missed. */
public class EmergencyContactsActivity extends BaseActivity implements ContactAdapter.Listener {

    private EmergencyContactDao dao;
    private ContactAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isRedirected()) {
            return;
        }
        setContentView(R.layout.activity_emergency_contacts);
        setTopBarTitle(R.string.title_contacts);
        dao = new EmergencyContactDao(this);

        ListView list = findViewById(R.id.list_contacts);
        list.setEmptyView(findViewById(R.id.empty_contacts));
        adapter = new ContactAdapter(this, this);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Intent intent = new Intent(this, ContactEditActivity.class);
            intent.putExtra(ContactEditActivity.EXTRA_CONTACT_ID, adapter.getItem(position).getId());
            startActivity(intent);
        });
        findViewById(R.id.btn_add_contact).setOnClickListener(
                v -> startActivity(new Intent(this, ContactEditActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) {
            adapter.setItems(dao.getAll(currentUserId()));
        }
    }

    /** Implicit intent: opens the phone's dialer with the number ready to call. */
    @Override
    public void onCall(String phoneNumber) {
        startSafely(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phoneNumber))));
    }
}
