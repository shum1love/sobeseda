package com.sobeseda.model;

import com.sobeseda.util.Percent;

import java.util.List;

public record InterviewReport(
        Interview interview,
        List<InterviewItem> items,
        List<TopicResult> topics,
        int total,
        int pass,
        int fail,
        int skipped,
        int ungraded,
        String note) {

    public int successPercent() {
        return Percent.of(pass, pass + fail);
    }

    public List<InterviewItem> failedItems() {
        return items.stream().filter(item -> item.verdict() == Verdict.FAIL).toList();
    }
}
