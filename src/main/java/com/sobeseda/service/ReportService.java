package com.sobeseda.service;

import com.sobeseda.model.Interview;
import com.sobeseda.model.InterviewItem;
import com.sobeseda.model.InterviewReport;
import com.sobeseda.model.TopicResult;
import com.sobeseda.model.Verdict;
import com.sobeseda.repository.InterviewRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ReportService {

    private final InterviewRepository interviews;

    public ReportService(InterviewRepository interviews) {
        this.interviews = interviews;
    }

    public InterviewReport build(long interviewId) {
        Interview interview = interviews.findById(interviewId)
                .orElseThrow(() -> new ValidationException("Собеседование не найдено"));
        List<InterviewItem> items = interviews.findItems(interviewId);
        int pass = 0;
        int fail = 0;
        Map<String, int[]> perTopic = new LinkedHashMap<>();
        for (InterviewItem item : items) {
            int[] counters = perTopic.computeIfAbsent(item.topicName(), key -> new int[3]);
            counters[0]++;
            if (item.verdict() == Verdict.PASS) {
                counters[1]++;
                pass++;
            } else if (item.verdict() == Verdict.FAIL) {
                counters[2]++;
                fail++;
            }
        }
        List<TopicResult> topics = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : perTopic.entrySet()) {
            int[] counters = entry.getValue();
            int total = counters[0];
            int topicPass = counters[1];
            int topicFail = counters[2];
            topics.add(new TopicResult(entry.getKey(), total, topicPass, topicFail, total - topicPass - topicFail));
        }
        return new InterviewReport(interview, items, topics, items.size(), pass, fail,
                items.size() - pass - fail, interview.note());
    }
}
