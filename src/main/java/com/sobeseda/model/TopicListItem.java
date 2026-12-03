package com.sobeseda.model;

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
        int rated = ratedCount();
        return rated == 0 ? 0 : (int) Math.round(passCount * 100.0 / rated);
    }
}
