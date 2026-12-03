package com.sobeseda.model;

public enum InterviewStatus {

    IN_PROGRESS("В процессе"),
    COMPLETED("Завершено");

    private final String label;

    InterviewStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static InterviewStatus fromDb(String value) {
        return InterviewStatus.valueOf(value);
    }
}
