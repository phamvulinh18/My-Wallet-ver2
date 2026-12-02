package com.mywallet.adapters;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mywallet.R;
import com.mywallet.models.IntroSlideModel;

import java.util.List;

public class IntroSlideAdapter extends RecyclerView.Adapter<IntroSlideAdapter.ViewHolder> {

    private final List<IntroSlideModel> slides;

    public IntroSlideAdapter(List<IntroSlideModel> slides) {
        this.slides = slides;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_intro_slide, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        IntroSlideModel item = slides.get(position);
        holder.tvTitle.setText(item.title);
        holder.tvSubtitle.setText(item.subtitle);
        holder.ivHeroIcon.setImageResource(item.heroIconRes);
        holder.ivHeroIcon.setColorFilter(Color.WHITE);

        // Apply dynamic gradient to hero circle
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{item.heroGlowColorStart, item.heroGlowColorEnd}
        );
        gd.setShape(GradientDrawable.OVAL);
        holder.viewHeroGlow.setBackground(gd);

        // Bind 3 feature items with vibrant colored containers and crisp white icons
        if (item.features.size() >= 3) {
            bindFeature(holder.iconContainer1, holder.ivFeature1, holder.tvFeature1, item.features.get(0));
            bindFeature(holder.iconContainer2, holder.ivFeature2, holder.tvFeature2, item.features.get(1));
            bindFeature(holder.iconContainer3, holder.ivFeature3, holder.tvFeature3, item.features.get(2));
        }
    }

    private void bindFeature(View container, ImageView icon, TextView title, IntroSlideModel.FeatureItem item) {
        icon.setImageResource(item.iconRes);
        icon.setColorFilter(Color.WHITE);
        title.setText(item.title);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(item.iconBgColor);
        container.setBackground(bg);
    }

    @Override
    public int getItemCount() {
        return slides.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        View viewHeroGlow;
        ImageView ivHeroIcon;
        TextView tvTitle, tvSubtitle;
        View iconContainer1, iconContainer2, iconContainer3;
        ImageView ivFeature1, ivFeature2, ivFeature3;
        TextView tvFeature1, tvFeature2, tvFeature3;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            viewHeroGlow = itemView.findViewById(R.id.viewHeroGlow);
            ivHeroIcon = itemView.findViewById(R.id.ivHeroIcon);
            tvTitle = itemView.findViewById(R.id.tvIntroTitle);
            tvSubtitle = itemView.findViewById(R.id.tvIntroSubtitle);

            iconContainer1 = itemView.findViewById(R.id.iconContainer1);
            iconContainer2 = itemView.findViewById(R.id.iconContainer2);
            iconContainer3 = itemView.findViewById(R.id.iconContainer3);

            ivFeature1 = itemView.findViewById(R.id.ivFeatureIcon1);
            tvFeature1 = itemView.findViewById(R.id.tvFeatureTitle1);

            ivFeature2 = itemView.findViewById(R.id.ivFeatureIcon2);
            tvFeature2 = itemView.findViewById(R.id.tvFeatureTitle2);

            ivFeature3 = itemView.findViewById(R.id.ivFeatureIcon3);
            tvFeature3 = itemView.findViewById(R.id.tvFeatureTitle3);
        }
    }
}
