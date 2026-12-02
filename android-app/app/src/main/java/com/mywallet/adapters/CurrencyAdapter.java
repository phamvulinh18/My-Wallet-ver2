package com.mywallet.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.imageview.ShapeableImageView;
import com.mywallet.R;
import com.mywallet.models.CurrencyModel;

import java.util.ArrayList;
import java.util.List;

public class CurrencyAdapter extends RecyclerView.Adapter<CurrencyAdapter.ViewHolder> {

    public interface OnCurrencyClickListener {
        void onCurrencyClick(CurrencyModel item);
    }

    private List<CurrencyModel> fullList = new ArrayList<>();
    private List<CurrencyModel> displayList = new ArrayList<>();
    private String selectedCode = "VND";
    private final OnCurrencyClickListener listener;

    public CurrencyAdapter(List<CurrencyModel> items, String selectedCode, OnCurrencyClickListener listener) {
        this.fullList = new ArrayList<>(items);
        this.displayList = new ArrayList<>(items);
        this.selectedCode = selectedCode;
        this.listener = listener;
    }

    public void filter(String query) {
        displayList.clear();
        if (query == null || query.trim().isEmpty()) {
            displayList.addAll(fullList);
        } else {
            String lower = query.toLowerCase().trim();
            for (CurrencyModel item : fullList) {
                if (item.getName().toLowerCase().contains(lower)
                        || item.getCode().toLowerCase().contains(lower)
                        || item.getCountry().toLowerCase().contains(lower)) {
                    displayList.add(item);
                }
            }
        }
        notifyDataSetChanged();
    }

    public void setSelectedCode(String code) {
        this.selectedCode = code;
        notifyDataSetChanged();
    }

    public String getSelectedCode() {
        return selectedCode;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_currency, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CurrencyModel item = displayList.get(position);
        holder.tvName.setText(item.getName());
        holder.tvCode.setText(item.getCode());
        holder.ivFlag.setImageResource(item.getFlagResId());

        boolean isSelected = item.getCode().equalsIgnoreCase(selectedCode);

        // Matching uploaded image: selected item has purple container pill and purple check circle
        if (isSelected) {
            holder.itemRoot.setBackgroundResource(R.drawable.bg_currency_selected);
            holder.ivChecked.setVisibility(View.VISIBLE);
        } else {
            holder.itemRoot.setBackgroundResource(android.R.color.transparent);
            holder.ivChecked.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            selectedCode = item.getCode();
            notifyDataSetChanged();
            if (listener != null) {
                listener.onCurrencyClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return displayList.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        View itemRoot;
        ShapeableImageView ivFlag;
        TextView tvName;
        TextView tvCode;
        ImageView ivChecked;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            itemRoot = itemView.findViewById(R.id.itemRoot);
            ivFlag = itemView.findViewById(R.id.ivItemFlag);
            tvName = itemView.findViewById(R.id.tvItemName);
            tvCode = itemView.findViewById(R.id.tvItemCode);
            ivChecked = itemView.findViewById(R.id.ivItemChecked);
        }
    }
}
