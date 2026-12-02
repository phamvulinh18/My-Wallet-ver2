package com.mywallet.adapters;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mywallet.R;
import com.mywallet.models.TransactionModel;

import java.text.DecimalFormat;
import java.util.List;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.ViewHolder> {

    private final List<TransactionModel> items;
    private final DecimalFormat formatter = new DecimalFormat("#,###");

    public TransactionAdapter(List<TransactionModel> items) {
        this.items = items;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_transaction, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TransactionModel item = items.get(position);

        holder.tvTitle.setText(item.getTitle());
        holder.tvSubtitle.setText(String.format("%s  •  %s  •  %s", item.getCategory(), item.getWallet(), item.getTime()));

        String photoUri = item.getPhotoUri();
        boolean hasRealPhoto = photoUri != null && !photoUri.trim().isEmpty();
        holder.ivCamera.setVisibility(hasRealPhoto ? View.VISIBLE : View.GONE);

        float radiusPx = 14f * holder.itemView.getResources().getDisplayMetrics().density;
        holder.layoutIcon.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        holder.layoutIcon.setClipToOutline(true);

        if (hasRealPhoto) {
            holder.ivPhoto.setVisibility(View.VISIBLE);
            holder.ivIcon.setVisibility(View.GONE);
            holder.ivPhoto.setImageURI(Uri.parse(photoUri));
            holder.layoutIcon.setBackgroundColor(Color.WHITE);
        } else {
            holder.ivPhoto.setVisibility(View.GONE);
            holder.ivIcon.setVisibility(View.VISIBLE);
            holder.ivIcon.setImageResource(item.getIconRes());
            holder.ivIcon.setColorFilter(item.getIconBgColor());

            // Custom icon background with colored stroke glow on light card
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(radiusPx);
            bg.setColor(Color.parseColor("#FFFFFF"));
            bg.setStroke(3, item.getIconBgColor());
            holder.layoutIcon.setBackground(bg);
        }

        // Subtitle text color tint
        holder.tvSubtitle.setTextColor(item.getIconBgColor());

        if (item.getAmount() < 0) {
            holder.tvAmount.setText(String.format("-%sđ", formatter.format(Math.abs(item.getAmount()))));
            holder.tvAmount.setTextColor(Color.parseColor("#F43F5E"));
        } else {
            holder.tvAmount.setText(String.format("+%sđ", formatter.format(item.getAmount())));
            holder.tvAmount.setTextColor(Color.parseColor("#4ADE80"));
        }

        // Open TransactionDetailActivity on click (chỉ hiển thị ảnh nếu giao dịch thật có chụp ảnh)
        holder.itemView.setOnClickListener(v -> {
            String formattedAmount = (item.getAmount() < 0 ? "- " : "+ ") + formatter.format(Math.abs(item.getAmount())) + "đ";
            String dateTime = String.format("lúc %s ngày %s", item.getTime(), formatReadableDate(item.getDate()));
            String noteText = (item.getTitle() != null && !item.getTitle().isEmpty()) ? item.getTitle() : "Thêm ghi chú...";
            com.mywallet.activities.TransactionDetailActivity.startWithPhotoUri(
                holder.itemView.getContext(),
                formattedAmount,
                item.getCategory(),
                item.getWallet(),
                dateTime,
                noteText,
                hasRealPhoto ? photoUri : null,
                0,
                item.getIconBgColor(),
                (position + 1) + " / " + items.size()
            );
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String formatReadableDate(String iso) {
        if (iso == null || iso.length() < 10) return "";
        try {
            int y = Integer.parseInt(iso.substring(0, 4));
            int m = Integer.parseInt(iso.substring(5, 7));
            int d = Integer.parseInt(iso.substring(8, 10));
            return d + " tháng " + m + ", " + y;
        } catch (Exception e) {
            return iso;
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        FrameLayout layoutIcon;
        ImageView ivPhoto;
        ImageView ivIcon;
        TextView tvTitle;
        ImageView ivCamera;
        TextView tvSubtitle;
        TextView tvAmount;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutIcon = itemView.findViewById(R.id.layout_item_icon);
            ivPhoto = itemView.findViewById(R.id.iv_trans_photo);
            ivIcon = itemView.findViewById(R.id.iv_trans_icon);
            tvTitle = itemView.findViewById(R.id.tv_trans_title);
            ivCamera = itemView.findViewById(R.id.iv_trans_camera);
            tvSubtitle = itemView.findViewById(R.id.tv_trans_subtitle);
            tvAmount = itemView.findViewById(R.id.tv_trans_amount);
        }
    }
}
