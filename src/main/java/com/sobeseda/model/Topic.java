package com.sobeseda.model;

import java.time.Instant;

public record Topic(
        long id,
        String name,
        String description,
        Instant createdAt,
        Instant updatedAt) {
}
