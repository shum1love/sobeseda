package com.sobeseda.model;

import java.time.Instant;

public record InterviewSummary(
        long id,
        String candidateName,
        InterviewType type,
        InterviewStatus status,
        InterviewMode mode,
        String topicsLabel,
        Instant startedAt,
        Instant finishedAt,
        int total,
        int pass,
        int fail) {

    public int ungraded() {
        return Math.max(0, total - pass - fail);
    }

    public int successPercent() {
        int rated = pass + fail;
        return rated == 0 ? 0 : (int) Math.round(pass * 100.0 / rated);
    }
}
