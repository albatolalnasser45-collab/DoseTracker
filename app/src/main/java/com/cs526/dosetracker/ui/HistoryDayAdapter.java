package com.cs526.dosetracker.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.model.DayAdherence;
import com.cs526.dosetracker.util.DateTimeUtil;
import com.cs526.dosetracker.util.ThemeUtil;

import java.util.ArrayList;
import java.util.List;

/** One row per day on the History screen (item_history_day.xml). */
public class HistoryDayAdapter extends BaseAdapter {

    private final Context context;
    private final LayoutInflater inflater;
    private List<DayAdherence> days = new ArrayList<>();

    public HistoryDayAdapter(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    public void setDays(List<DayAdherence> days) {
        this.days = new ArrayList<>(days);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return days.size();
    }

    @Override
    public DayAdherence getItem(int position) {
        return days.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_history_day, parent, false);
        }
        DayAdherence day = getItem(position);
        TextView label = convertView.findViewById(R.id.day_label);
        TextView percent = convertView.findViewById(R.id.day_percent);
        TextView counts = convertView.findViewById(R.id.day_counts);
        ProgressBar progress = convertView.findViewById(R.id.day_progress);

        label.setText(DateTimeUtil.friendlyDay(context, day.getDate()));
        progress.setProgress(day.getPercent());
        if (day.getTotal() == 0) {
            percent.setText(R.string.history_no_data_percent);
            counts.setText(R.string.history_day_none);
        } else {
            percent.setText(context.getString(R.string.percent_value, day.getPercent()));
            counts.setText(context.getString(R.string.history_counts,
                    day.getTaken(), day.getSkipped(), day.getMissed()));
        }
        percent.setTextColor(ThemeUtil.color(context,
                HistoryActivity.colorForPercent(day.getPercent(), day.getTotal())));
        return convertView;
    }
}
