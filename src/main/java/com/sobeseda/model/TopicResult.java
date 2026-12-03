package com.sobeseda.model;

public record TopicResult(
        String topicName,
        int total,
        int pass,
        int fail,
        int ungraded) {

    public int successPercent() {
        int rated = pass + fail;
        return rated == 0 ? 0 : (int) Math.round(pass * 100.0 / rated);
    }
}
