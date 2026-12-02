package com.mywallet.models;

import java.util.List;

public class IntroSlideModel {
    public static class FeatureItem {
        public final int iconRes;
        public final String title;
        public final int iconBgColor;

        public FeatureItem(int iconRes, String title, int iconBgColor) {
            this.iconRes = iconRes;
            this.title = title;
            this.iconBgColor = iconBgColor;
        }
    }

    public final int heroIconRes;
    public final int heroGlowColorStart;
    public final int heroGlowColorEnd;
    public final String title;
    public final String subtitle;
    public final List<FeatureItem> features;

    public IntroSlideModel(int heroIconRes, int heroGlowColorStart, int heroGlowColorEnd, String title, String subtitle, List<FeatureItem> features) {
        this.heroIconRes = heroIconRes;
        this.heroGlowColorStart = heroGlowColorStart;
        this.heroGlowColorEnd = heroGlowColorEnd;
        this.title = title;
        this.subtitle = subtitle;
        this.features = features;
    }
}
