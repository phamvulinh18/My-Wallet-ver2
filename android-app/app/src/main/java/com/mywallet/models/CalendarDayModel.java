package com.mywallet.models;

public class CalendarDayModel {
    private final int day;
    private final boolean isCurrentMonth;
    private final boolean isToday;
    private final boolean isSelected;
    private final boolean hasTransactions;
    private final boolean isFuture;

    public CalendarDayModel(int day, boolean isCurrentMonth, boolean isToday, boolean isSelected, boolean hasTransactions, boolean isFuture) {
        this.day = day;
        this.isCurrentMonth = isCurrentMonth;
        this.isToday = isToday;
        this.isSelected = isSelected;
        this.hasTransactions = hasTransactions;
        this.isFuture = isFuture;
    }

    public int getDay() { return day; }
    public boolean isCurrentMonth() { return isCurrentMonth; }
    public boolean isToday() { return isToday; }
    public boolean isSelected() { return isSelected; }
    public boolean hasTransactions() { return hasTransactions; }
    public boolean isFuture() { return isFuture; }
}
