package com.sobeseda.model;

import java.time.Instant;
import java.util.List;

public record Question(
        long id,
        String externalId,
        long topicId,
        String text,
        String answer,
        String notes,
        Difficulty difficulty,
        List<String> tags,
        Integer libraryPosition,
        Instant createdAt,
        Instant updatedAt) {
}
