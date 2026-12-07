package com.sobeseda.model;

public enum Verdict {

    PASS("Зачёт"),
    FAIL("Незачёт"),
    SKIP("Пропущен");

    private final String label;

    Verdict(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Verdict fromDb(String value) {
        return value == null ? null : Verdict.valueOf(value);
    }
}
