package com.sobeseda.model;

import java.time.Instant;
import java.util.List;

public record Question(
        long id,
        long topicId,
        String text,
        String answer,
        String notes,
        Difficulty difficulty,
        List<String> tags,
        Instant createdAt,
        Instant updatedAt) {
}
