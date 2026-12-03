package com.sobeseda.model;

public enum InterviewType {

    TOPIC("Тематическое"),
    FULL("Полное");

    private final String label;

    InterviewType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static InterviewType fromDb(String value) {
        return InterviewType.valueOf(value);
    }
}
