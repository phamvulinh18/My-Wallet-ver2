package com.mywallet.models;

public class VoiceLanguageModel {
    private final String id;
    private final String name;
    private final String example;
    private final int flagResId;

    public VoiceLanguageModel(String id, String name, String example, int flagResId) {
        this.id = id;
        this.name = name;
        this.example = example;
        this.flagResId = flagResId;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getExample() {
        return example;
    }

    public int getFlagResId() {
        return flagResId;
    }
}
