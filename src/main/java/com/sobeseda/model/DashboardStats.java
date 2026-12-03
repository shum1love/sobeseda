package com.sobeseda.model;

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
        int rated = ratedCount();
        return rated == 0 ? 0 : (int) Math.round(passCount * 100.0 / rated);
    }
}
