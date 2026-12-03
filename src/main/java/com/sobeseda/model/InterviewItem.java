package com.sobeseda.model;

import java.time.Instant;

public record InterviewItem(
        long id,
        long interviewId,
        Long questionId,
        Long topicId,
        int position,
        String topicName,
        String questionText,
        String questionAnswer,
        Difficulty difficulty,
        Verdict verdict,
        String comment,
        Instant answeredAt) {

    public boolean rated() {
        return verdict != null;
    }
}
