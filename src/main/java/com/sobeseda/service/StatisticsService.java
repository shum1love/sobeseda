package com.sobeseda.service;

import com.sobeseda.model.DashboardStats;
import com.sobeseda.model.InterviewStatus;
import com.sobeseda.model.InterviewSummary;
import com.sobeseda.model.Verdict;
import com.sobeseda.repository.InterviewRepository;
import com.sobeseda.repository.QuestionRepository;
import com.sobeseda.repository.TopicRepository;

import java.util.List;

public final class StatisticsService {

    private static final int RECENT_LIMIT = 5;

    private final TopicRepository topics;
    private final QuestionRepository questions;
    private final InterviewRepository interviews;

    public StatisticsService(TopicRepository topics, QuestionRepository questions, InterviewRepository interviews) {
        this.topics = topics;
        this.questions = questions;
        this.interviews = interviews;
    }

    public DashboardStats dashboard() {
        List<InterviewSummary> recent = interviews.findSummaries().stream()
                .limit(RECENT_LIMIT)
                .toList();
        return new DashboardStats(
                topics.count(),
                questions.countAll(),
                interviews.countByStatus(InterviewStatus.COMPLETED),
                interviews.countByVerdict(Verdict.PASS),
                interviews.countByVerdict(Verdict.FAIL),
                recent);
    }
}
