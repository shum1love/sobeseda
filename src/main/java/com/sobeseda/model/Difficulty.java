package com.sobeseda.model;

public enum Difficulty {

    JUNIOR("Junior", 1),
    MIDDLE("Middle", 2),
    SENIOR("Senior", 3);

    private final String label;
    private final int order;

    Difficulty(String label, int order) {
        this.label = label;
        this.order = order;
    }

    public String label() {
        return label;
    }

    public int order() {
        return order;
    }

    public String cssModifier() {
        return name().toLowerCase();
    }

    public static Difficulty fromDb(String value) {
        return value == null ? MIDDLE : Difficulty.valueOf(value);
    }
}
