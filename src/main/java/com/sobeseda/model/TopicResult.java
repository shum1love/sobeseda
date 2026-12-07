package com.sobeseda.model;

import com.sobeseda.util.Percent;

public record TopicResult(
        String topicName,
        int total,
        int pass,
        int fail,
        int skipped,
        int ungraded) {

    public int successPercent() {
        return Percent.of(pass, pass + fail);
    }
}
