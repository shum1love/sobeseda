package com.sobeseda.model;

import java.util.List;

public record InterviewReport(
        Interview interview,
        List<InterviewItem> items,
        List<TopicResult> topics,
        int total,
        int pass,
        int fail,
        int ungraded,
        String note) {

    public int successPercent() {
        int rated = pass + fail;
        return rated == 0 ? 0 : (int) Math.round(pass * 100.0 / rated);
    }

    public List<InterviewItem> failedItems() {
        return items.stream().filter(item -> item.verdict() == Verdict.FAIL).toList();
    }
}
