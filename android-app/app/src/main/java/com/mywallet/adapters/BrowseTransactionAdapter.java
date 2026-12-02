package com.mywallet.adapters;

import android.content.Context;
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
import com.mywallet.models.BrowseCardModel;

import java.util.List;

public class BrowseTransactionAdapter extends RecyclerView.Adapter<BrowseTransactionAdapter.ViewHolder> {

    private final Context context;
    private final List<BrowseCardModel> cardList;

    public BrowseTransactionAdapter(Context context, List<BrowseCardModel> cardList) {
        this.context = context;
        this.cardList = cardList;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_browse_transaction_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        BrowseCardModel item = cardList.get(position);

        // Adjust height in dp dynamically
        ViewGroup.LayoutParams params = holder.rlCardContent.getLayoutParams();
        float density = context.getResources().getDisplayMetrics().density;
        params.height = (int) (item.getHeightDp() * density);
        holder.rlCardContent.setLayoutParams(params);

        holder.tvAmount.setText(item.getAmount());
        holder.tvDate.setText(item.getDate());
        holder.tvCategoryName.setText(item.getCategory());

        // Category dot color
        if ("Ăn uống".equals(item.getCategory())) {
            holder.viewCategoryDot.setBackgroundResource(R.drawable.bg_circle_green);
        } else {
            holder.viewCategoryDot.setBackgroundResource(R.drawable.bg_circle_pink);
        }

        if (item.hasImage()) {
            holder.ivCardImage.setVisibility(View.VISIBLE);
            holder.flColorBackground.setVisibility(View.GONE);
            if (item.getPhotoUri() != null && !item.getPhotoUri().isEmpty()) {
                holder.ivCardImage.setImageURI(android.net.Uri.parse(item.getPhotoUri()));
            } else {
                holder.ivCardImage.setImageResource(item.getImageResId());
            }
        } else {
            holder.ivCardImage.setVisibility(View.GONE);
            holder.flColorBackground.setVisibility(View.VISIBLE);
            if (item.getCardBgColor() != 0) {
                holder.flColorBackground.setBackgroundColor(item.getCardBgColor());
            } else {
                holder.flColorBackground.setBackgroundColor(Color.parseColor("#D81B60"));
            }
            if (item.getIconResId() != 0) {
                holder.ivCenterIcon.setImageResource(item.getIconResId());
            }
        }

        // Open TransactionDetailActivity on click
        holder.itemView.setOnClickListener(v -> {
            String formattedAmount = item.getAmount().startsWith("-") ? "- " + item.getAmount().substring(1) : item.getAmount();
            String dateTime = String.format("lúc %s ngày %s", item.getTime(), item.getDate());
            com.mywallet.activities.TransactionDetailActivity.startWithPhotoUri(
                context,
                formattedAmount,
                item.getCategory(),
                item.getWallet(),
                dateTime,
                "Thêm ghi chú...",
                item.getPhotoUri(),
                item.getImageResId(),
                item.getCardBgColor(),
                (position + 1) + " / " + cardList.size()
            );
        });
    }

    @Override
    public int getItemCount() {
        return cardList != null ? cardList.size() : 0;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        View rlCardContent;
        ImageView ivCardImage;
        FrameLayout flColorBackground;
        ImageView ivCenterIcon;
        TextView tvAmount;
        TextView tvDate;
        View viewCategoryDot;
        TextView tvCategoryName;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            rlCardContent = itemView.findViewById(R.id.rlCardContent);
            ivCardImage = itemView.findViewById(R.id.ivCardImage);
            flColorBackground = itemView.findViewById(R.id.flColorBackground);
            ivCenterIcon = itemView.findViewById(R.id.ivCenterIcon);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvDate = itemView.findViewById(R.id.tvDate);
            viewCategoryDot = itemView.findViewById(R.id.viewCategoryDot);
            tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
        }
    }
}
