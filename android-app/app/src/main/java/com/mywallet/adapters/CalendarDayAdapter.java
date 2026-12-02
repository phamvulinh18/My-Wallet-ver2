package com.mywallet.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mywallet.R;
import com.mywallet.models.CalendarDayModel;

import java.util.List;

public class CalendarDayAdapter extends RecyclerView.Adapter<CalendarDayAdapter.ViewHolder> {

    public interface OnDayClickListener {
        void onDayClick(CalendarDayModel day);
    }

    private final List<CalendarDayModel> days;
    private final OnDayClickListener listener;

    public CalendarDayAdapter(List<CalendarDayModel> days, OnDayClickListener listener) {
        this.days = days;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_calendar_day, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CalendarDayModel item = days.get(position);

        if (item.getDay() <= 0) {
            holder.itemView.setVisibility(View.INVISIBLE);
            return;
        }

        holder.itemView.setVisibility(View.VISIBLE);
        holder.tvDayNumber.setText(String.valueOf(item.getDay()));

        if (item.hasTransactions()) {
            // Ngày có chi tiêu (như ngày 23 trong ảnh)
            holder.layoutTransBadge.setVisibility(View.VISIBLE);
            holder.ivPlus.setVisibility(View.GONE);
            holder.layoutCircle.setBackgroundResource(R.drawable.bg_calendar_day_circle);
        } else if (item.isFuture()) {
            // Ngày tương lai (như ngày 24-29 trong ảnh)
            holder.layoutTransBadge.setVisibility(View.GONE);
            holder.ivPlus.setVisibility(View.GONE);
            holder.layoutCircle.setBackgroundResource(R.drawable.bg_circle_icon_button);
            holder.layoutCircle.setAlpha(0.6f);
        } else {
            // Ngày quá khứ bình thường có nút +
            holder.layoutTransBadge.setVisibility(View.GONE);
            holder.ivPlus.setVisibility(View.VISIBLE);
            holder.layoutCircle.setAlpha(1.0f);
            holder.layoutCircle.setBackgroundResource(R.drawable.bg_calendar_day_circle);
        }

        if (item.isSelected() || item.isToday()) {
            holder.tvDayNumber.setTextColor(Color.parseColor("#0284C7"));
            holder.viewActiveDot.setVisibility(View.VISIBLE);
        } else {
            holder.tvDayNumber.setTextColor(Color.parseColor("#0F172A"));
            holder.viewActiveDot.setVisibility(View.INVISIBLE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDayClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return days.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        FrameLayout layoutCircle;
        ImageView ivPlus;
        FrameLayout layoutTransBadge;
        TextView tvDayNumber;
        View viewActiveDot;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutCircle = itemView.findViewById(R.id.layout_day_circle);
            ivPlus = itemView.findViewById(R.id.iv_day_plus);
            layoutTransBadge = itemView.findViewById(R.id.layout_trans_badge);
            tvDayNumber = itemView.findViewById(R.id.tv_day_number);
            viewActiveDot = itemView.findViewById(R.id.view_active_dot);
        }
    }
}
