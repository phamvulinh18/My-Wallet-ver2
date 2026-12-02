package com.mywallet.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mywallet.R;
import com.mywallet.models.WeekDayModel;

import java.util.List;

public class WeekDayAdapter extends RecyclerView.Adapter<WeekDayAdapter.ViewHolder> {

    public interface OnWeekDayClickListener {
        void onWeekDayClick(WeekDayModel item, int position);
    }

    private final List<WeekDayModel> items;
    private final OnWeekDayClickListener listener;

    public WeekDayAdapter(List<WeekDayModel> items, OnWeekDayClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_week_day, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        WeekDayModel item = items.get(position);

        holder.tvDayName.setText(item.getDayName());
        holder.tvDayNumber.setText(String.valueOf(item.getDayNumber()));

        if (item.isSelected()) {
            holder.itemView.setBackgroundResource(R.drawable.bg_week_day_active);
            holder.tvDayName.setTextColor(Color.WHITE);
            holder.tvDayNumber.setTextColor(Color.WHITE);
        } else {
            holder.itemView.setBackground(null);
            holder.tvDayName.setTextColor(Color.parseColor("#1E293B"));
            holder.tvDayNumber.setTextColor(Color.parseColor("#0F172A"));
        }

        holder.itemView.setOnClickListener(v -> {
            for (int i = 0; i < items.size(); i++) {
                items.get(i).setSelected(i == holder.getAdapterPosition());
            }
            notifyDataSetChanged();
            if (listener != null) {
                listener.onWeekDayClick(item, holder.getAdapterPosition());
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDayName;
        TextView tvDayNumber;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDayName = itemView.findViewById(R.id.tv_week_day_name);
            tvDayNumber = itemView.findViewById(R.id.tv_week_day_number);
        }
    }
}
