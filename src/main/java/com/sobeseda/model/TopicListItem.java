package com.sobeseda.model;

import com.sobeseda.util.Percent;

public record TopicListItem(
        long id,
        String name,
        String description,
        int questionCount,
        int passCount,
        int failCount) {

    public int ratedCount() {
        return passCount + failCount;
    }

    public int successPercent() {
        return Percent.of(passCount, ratedCount());
    }
}
