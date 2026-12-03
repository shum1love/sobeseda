package com.sobeseda.model;

public record TopicShortage(
        long topicId,
        String topicName,
        int requested,
        int available) {
}
