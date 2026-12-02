package com.mywallet.models;

public class CurrencyModel {
    private final String country;
    private final String name;
    private final String code;
    private final String symbol;
    private final int flagResId;

    public CurrencyModel(String country, String name, String code, String symbol, int flagResId) {
        this.country = country;
        this.name = name;
        this.code = code;
        this.symbol = symbol;
        this.flagResId = flagResId;
    }

    public String getCountry() {
        return country;
    }

    public String getName() {
        return name;
    }

    public String getCode() {
        return code;
    }

    public String getSymbol() {
        return symbol;
    }

    public int getFlagResId() {
        return flagResId;
    }
}
