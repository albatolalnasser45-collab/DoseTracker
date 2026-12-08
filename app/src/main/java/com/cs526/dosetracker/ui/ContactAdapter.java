package com.cs526.dosetracker.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.model.EmergencyContact;

import java.util.ArrayList;
import java.util.List;

/** Rows of the emergency contacts screen (item_contact.xml). */
public class ContactAdapter extends BaseAdapter {

    public interface Listener {
        void onCall(String phoneNumber);
    }

    private final Context context;
    private final Listener listener;
    private final LayoutInflater inflater;
    private List<EmergencyContact> items = new ArrayList<>();

    public ContactAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        this.inflater = LayoutInflater.from(context);
    }

    public void setItems(List<EmergencyContact> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public EmergencyContact getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).getId();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_contact, parent, false);
        }
        final EmergencyContact contact = getItem(position);
        TextView name = convertView.findViewById(R.id.contact_name);
        TextView relationship = convertView.findViewById(R.id.contact_relationship);
        TextView phone = convertView.findViewById(R.id.contact_phone);
        TextView threshold = convertView.findViewById(R.id.contact_threshold);
        View call = convertView.findViewById(R.id.contact_call);

        String fullName = contact.getFullName();
        if (position == 0) {
            fullName = context.getString(R.string.contact_main_carer, fullName);
        }
        name.setText(fullName);
        String rel = contact.getRelationship();
        relationship.setVisibility(rel == null || rel.isEmpty() ? View.GONE : View.VISIBLE);
        relationship.setText(rel);
        phone.setText(contact.getPhoneNumber());
        threshold.setText(context.getString(R.string.contact_threshold_line,
                EmergencyContact.thresholdLabel(context, contact.getNotificationThreshold())));
        call.setContentDescription(context.getString(R.string.cd_call, contact.getFullName()));
        call.setOnClickListener(v -> listener.onCall(contact.getPhoneNumber()));
        return convertView;
    }
}
