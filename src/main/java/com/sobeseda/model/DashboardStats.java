package com.sobeseda.model;

import com.sobeseda.util.Percent;

import java.util.List;

public record DashboardStats(
        int topicCount,
        int questionCount,
        int interviewCount,
        int passCount,
        int failCount,
        List<InterviewSummary> recent) {

    public int ratedCount() {
        return passCount + failCount;
    }

    public int successPercent() {
        return Percent.of(passCount, ratedCount());
    }
}
