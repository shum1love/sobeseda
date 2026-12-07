package com.sobeseda.model;

import java.time.Instant;

public record InterviewItem(
        long id,
        long interviewId,
        Long questionId,
        Long topicId,
        int position,
        String topicName,
        String questionText,
        String questionAnswer,
        Difficulty difficulty,
        Verdict verdict,
        String comment,
        Instant answeredAt) {

    public boolean rated() {
        return verdict == Verdict.PASS || verdict == Verdict.FAIL;
    }

    public InterviewItem withVerdict(Verdict newVerdict, Instant at) {
        return new InterviewItem(id, interviewId, questionId, topicId, position, topicName, questionText,
                questionAnswer, difficulty, newVerdict, comment, at);
    }

    public InterviewItem withComment(String newComment) {
        return new InterviewItem(id, interviewId, questionId, topicId, position, topicName, questionText,
                questionAnswer, difficulty, verdict, newComment, answeredAt);
    }
}
