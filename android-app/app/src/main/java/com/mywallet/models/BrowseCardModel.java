package com.mywallet.models;

public class BrowseCardModel {
    private String id;
    private String amount;
    private String date;
    private String category;
    private String categoryColor;
    private int imageResId;
    private int cardBgColor;
    private int iconResId;
    private int heightDp;
    private String photoUri;
    private String wallet;
    private String time;

    public BrowseCardModel(String id, String amount, String date, String category, String categoryColor,
                           int imageResId, int cardBgColor, int iconResId, int heightDp,
                           String photoUri, String wallet, String time) {
        this.id = id;
        this.amount = amount;
        this.date = date;
        this.category = category;
        this.categoryColor = categoryColor;
        this.imageResId = imageResId;
        this.cardBgColor = cardBgColor;
        this.iconResId = iconResId;
        this.heightDp = heightDp;
        this.photoUri = photoUri;
        this.wallet = wallet;
        this.time = time;
    }

    public BrowseCardModel(String amount, String date, String category, String categoryColor, int imageResId, int cardBgColor, int iconResId, int heightDp) {
        this(String.valueOf(System.currentTimeMillis()), amount, date, category, categoryColor, imageResId, cardBgColor, iconResId, heightDp, null, "Wallet", "12:00");
    }

    public String getId() { return id; }
    public String getAmount() { return amount; }
    public String getDate() { return date; }
    public String getCategory() { return category; }
    public String getCategoryColor() { return categoryColor; }
    public int getImageResId() { return imageResId; }
    public int getCardBgColor() { return cardBgColor; }
    public int getIconResId() { return iconResId; }
    public int getHeightDp() { return heightDp; }
    public String getPhotoUri() { return photoUri; }
    public String getWallet() { return wallet != null ? wallet : "Wallet"; }
    public String getTime() { return time != null ? time : "12:00"; }
    public boolean hasImage() { return (photoUri != null && !photoUri.isEmpty()) || imageResId != 0; }
}
