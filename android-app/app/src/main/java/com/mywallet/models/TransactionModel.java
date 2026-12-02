package com.mywallet.models;

public class TransactionModel {
    private final String id;
    private final String title;
    private final String category;
    private final String wallet;
    private final String time;
    private final String date; // format "2026-11-23"
    private final long amount; // negative for expense, positive for income
    private final int iconRes;
    private final int iconBgColor;
    private final boolean hasReceiptPhoto;

    // Geo-location & Receipt metadata
    private double latitude;
    private double longitude;
    private String locationName;
    private String photoUri;

    public TransactionModel(String id, String title, String category, String wallet,
                            String time, String date, long amount, int iconRes,
                            int iconBgColor, boolean hasReceiptPhoto) {
        this(id, title, category, wallet, time, date, amount, iconRes, iconBgColor, hasReceiptPhoto, 0.0, 0.0, "", null);
    }

    public TransactionModel(String id, String title, String category, String wallet,
                            String time, String date, long amount, int iconRes,
                            int iconBgColor, boolean hasReceiptPhoto,
                            double latitude, double longitude, String locationName, String photoUri) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.wallet = wallet;
        this.time = time;
        this.date = date;
        this.amount = amount;
        this.iconRes = iconRes;
        this.iconBgColor = iconBgColor;
        this.hasReceiptPhoto = hasReceiptPhoto;
        this.latitude = latitude;
        this.longitude = longitude;
        this.locationName = locationName != null ? locationName : "";
        this.photoUri = photoUri;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getWallet() { return wallet; }
    public String getTime() { return time; }
    public String getDate() { return date; }
    public long getAmount() { return amount; }
    public int getIconRes() { return iconRes; }
    public int getIconBgColor() { return iconBgColor; }
    public boolean isHasReceiptPhoto() { return hasReceiptPhoto; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public String getLocationName() { return locationName != null ? locationName : ""; }
    public void setLocationName(String locationName) { this.locationName = locationName; }

    public String getPhotoUri() { return photoUri; }
    public void setPhotoUri(String photoUri) { this.photoUri = photoUri; }

    public boolean hasLocation() {
        return Math.abs(latitude) > 0.0001 && Math.abs(longitude) > 0.0001;
    }
}
