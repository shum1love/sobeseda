package com.sobeseda.model;

import java.time.Instant;

public record Interview(
        long id,
        String candidateName,
        InterviewType type,
        InterviewStatus status,
        InterviewMode mode,
        Long topicId,
        String topicsLabel,
        String note,
        Instant startedAt,
        Instant finishedAt) {
}
