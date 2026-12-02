package com.mywallet.models;

public class BatchItemModel {
    private String title;
    private String categoryName;
    private String accountName;
    private double amount;
    private boolean isExpense;
    private int iconRes;
    private int iconBgColor;

    public BatchItemModel(String title, String categoryName, String accountName, double amount, boolean isExpense, int iconRes, int iconBgColor) {
        this.title = title;
        this.categoryName = categoryName;
        this.accountName = accountName;
        this.amount = amount;
        this.isExpense = isExpense;
        this.iconRes = iconRes;
        this.iconBgColor = iconBgColor;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getAccountName() {
        return accountName;
    }

    public void setAccountName(String accountName) {
        this.accountName = accountName;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public boolean isExpense() {
        return isExpense;
    }

    public void setExpense(boolean expense) {
        isExpense = expense;
    }

    public int getIconRes() {
        return iconRes;
    }

    public void setIconRes(int iconRes) {
        this.iconRes = iconRes;
    }

    public int getIconBgColor() {
        return iconBgColor;
    }

    public void setIconBgColor(int iconBgColor) {
        this.iconBgColor = iconBgColor;
    }
}
