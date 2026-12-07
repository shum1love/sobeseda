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
        Map<String, TopicCounters> perTopic = new LinkedHashMap<>();
        for (InterviewItem item : items) {
            perTopic.computeIfAbsent(item.topicName(), key -> new TopicCounters()).add(item.verdict());
        }

        int pass = 0;
        int fail = 0;
        int skipped = 0;
        List<TopicResult> topics = new ArrayList<>();
        for (Map.Entry<String, TopicCounters> entry : perTopic.entrySet()) {
            TopicCounters counters = entry.getValue();
            pass += counters.pass;
            fail += counters.fail;
            skipped += counters.skipped;
            topics.add(new TopicResult(entry.getKey(), counters.total, counters.pass, counters.fail, counters.skipped,
                    counters.ungraded()));
        }
        return new InterviewReport(interview, items, topics, items.size(), pass, fail, skipped,
                items.size() - pass - fail - skipped, interview.note());
    }

    private static final class TopicCounters {

        private int total;
        private int pass;
        private int fail;
        private int skipped;

        private void add(Verdict verdict) {
            total++;
            if (verdict == Verdict.PASS) {
                pass++;
            } else if (verdict == Verdict.FAIL) {
                fail++;
            } else if (verdict == Verdict.SKIP) {
                skipped++;
            }
        }

        private int ungraded() {
            return total - pass - fail - skipped;
        }
    }
}
