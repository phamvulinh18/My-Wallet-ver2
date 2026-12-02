package com.mywallet.models;

public class WeekDayModel {
    private final String dayName; // "THỨ 2", "THỨ 3",...
    private final int dayNumber;
    private final String fullDate; // "2026-11-23"
    private boolean isSelected;

    public WeekDayModel(String dayName, int dayNumber, String fullDate, boolean isSelected) {
        this.dayName = dayName;
        this.dayNumber = dayNumber;
        this.fullDate = fullDate;
        this.isSelected = isSelected;
    }

    public String getDayName() { return dayName; }
    public int getDayNumber() { return dayNumber; }
    public String getFullDate() { return fullDate; }
    public boolean isSelected() { return isSelected; }
    public void setSelected(boolean selected) { isSelected = selected; }
}
