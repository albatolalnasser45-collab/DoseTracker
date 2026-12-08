package com.cs526.dosetracker.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.model.Medication;
import com.cs526.dosetracker.model.PillStyle;
import com.cs526.dosetracker.util.DateTimeUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Rows of the "My medicines" screen (item_medication.xml). */
public class MedicationAdapter extends BaseAdapter {

    private final Context context;
    private final LayoutInflater inflater;
    private List<Medication> items = new ArrayList<>();

    public MedicationAdapter(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    public void setItems(List<Medication> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Medication getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).getId();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_medication, parent, false);
        }
        Medication medication = getItem(position);
        TextView name = convertView.findViewById(R.id.med_name);
        TextView details = convertView.findViewById(R.id.med_details);
        TextView next = convertView.findViewById(R.id.med_next);
        TextView critical = convertView.findViewById(R.id.med_critical);
        PillStyle.apply((ImageView) convertView.findViewById(R.id.med_pill), medication);

        name.setText(medication.getName());
        details.setText(context.getString(R.string.med_details, medication.getDosage(),
                Medication.frequencyLabel(context, medication.getFrequency())));

        LocalDateTime nextDose = medication.calculateNextDose(LocalDateTime.now());
        next.setText(nextDose == null
                ? context.getString(R.string.med_course_finished)
                : context.getString(R.string.med_next_dose, DateTimeUtil.friendlyDateTime(context, nextDose)));
        critical.setVisibility(medication.isCritical() ? View.VISIBLE : View.GONE);
        return convertView;
    }
}
