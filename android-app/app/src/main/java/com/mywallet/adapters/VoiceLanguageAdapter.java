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
import com.mywallet.models.VoiceLanguageModel;

import java.util.ArrayList;
import java.util.List;

public class VoiceLanguageAdapter extends RecyclerView.Adapter<VoiceLanguageAdapter.ViewHolder> {

    public interface OnVoiceLanguageClickListener {
        void onVoiceLanguageClick(VoiceLanguageModel item);
    }

    private final List<VoiceLanguageModel> list;
    private String selectedId;
    private final OnVoiceLanguageClickListener listener;

    public VoiceLanguageAdapter(List<VoiceLanguageModel> list, String selectedId, OnVoiceLanguageClickListener listener) {
        this.list = new ArrayList<>(list);
        this.selectedId = selectedId;
        this.listener = listener;
    }

    public void setSelectedId(String id) {
        this.selectedId = id;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_voice_language, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        VoiceLanguageModel item = list.get(position);
        holder.tvName.setText(item.getName());
        holder.tvExample.setText(item.getExample());
        holder.ivFlag.setImageResource(item.getFlagResId());

        boolean isSelected = item.getId().equalsIgnoreCase(selectedId);
        if (isSelected) {
            holder.itemRoot.setBackgroundResource(R.drawable.bg_currency_selected);
            holder.ivChecked.setVisibility(View.VISIBLE);
        } else {
            holder.itemRoot.setBackgroundResource(android.R.color.transparent);
            holder.ivChecked.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            selectedId = item.getId();
            notifyDataSetChanged();
            if (listener != null) {
                listener.onVoiceLanguageClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        View itemRoot;
        ShapeableImageView ivFlag;
        TextView tvName;
        TextView tvExample;
        ImageView ivChecked;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            itemRoot = itemView.findViewById(R.id.itemVoiceRoot);
            ivFlag = itemView.findViewById(R.id.ivVoiceFlag);
            tvName = itemView.findViewById(R.id.tvVoiceName);
            tvExample = itemView.findViewById(R.id.tvVoiceExample);
            ivChecked = itemView.findViewById(R.id.ivVoiceChecked);
        }
    }
}
