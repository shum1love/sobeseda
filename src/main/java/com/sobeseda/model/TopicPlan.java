package com.sobeseda.model;

public record TopicPlan(
        long topicId,
        String topicName,
        int requestedCount) {

    public TopicPlan withRequestedCount(int count) {
        return new TopicPlan(topicId, topicName, count);
    }
}
