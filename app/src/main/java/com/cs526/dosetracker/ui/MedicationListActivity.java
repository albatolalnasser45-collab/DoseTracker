package com.cs526.dosetracker.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ListView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.MedicationDao;

/** "My medicines": every saved medicine; tap one to edit or delete it (FR-1). */
public class MedicationListActivity extends BaseActivity {

    private MedicationDao dao;
    private MedicationAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isRedirected()) {
            return;
        }
        setContentView(R.layout.activity_medication_list);
        setTopBarTitle(R.string.title_medicines);
        dao = new MedicationDao(this);

        ListView list = findViewById(R.id.list_medications);
        list.setEmptyView(findViewById(R.id.empty_medications));
        adapter = new MedicationAdapter(this);
        list.setAdapter(adapter);

        // Explicit intent carrying the medication id as an extra
        list.setOnItemClickListener((parent, view, position, id) -> {
            Intent intent = new Intent(this, AddMedicationActivity.class);
            intent.putExtra(AddMedicationActivity.EXTRA_MEDICATION_ID, adapter.getItem(position).getId());
            startActivity(intent);
        });
        findViewById(R.id.btn_add_medication).setOnClickListener(
                v -> startActivity(new Intent(this, AddMedicationActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) {
            adapter.setItems(dao.getAll(currentUserId()));
        }
    }
}
