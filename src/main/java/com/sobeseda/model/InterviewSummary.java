package com.sobeseda.model;

import com.sobeseda.util.Percent;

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
        int fail,
        int skipped) {

    public int ungraded() {
        return Math.max(0, total - pass - fail - skipped);
    }

    public int successPercent() {
        return Percent.of(pass, pass + fail);
    }
}
