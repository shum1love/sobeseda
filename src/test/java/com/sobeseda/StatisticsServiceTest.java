package com.sobeseda;

import com.sobeseda.model.DashboardStats;
import com.sobeseda.model.InterviewMode;
import com.sobeseda.model.InterviewSession;
import com.sobeseda.model.InterviewSummary;
import com.sobeseda.model.Topic;
import com.sobeseda.model.Verdict;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatisticsServiceTest {

    private Fixtures fixtures;

    @BeforeEach
    void setUp() {
        fixtures = new Fixtures();
    }

    @AfterEach
    void tearDown() {
        fixtures.close();
    }

    @Test
    void aggregatesDashboardCounters() {
        Topic java = fixtures.topicWithQuestions("Java", 2);
        fixtures.topics.create("SQL", "");

        InterviewSession completed = fixtures.interviews.startTopicInterview("Первый", java.id(),
                InterviewMode.REVIEWER);
        fixtures.interviews.setVerdict(completed.items().get(0), Verdict.PASS);
        fixtures.interviews.complete(completed.interview().id(), "");

        InterviewSession running = fixtures.interviews.startTopicInterview("Второй", java.id(),
                InterviewMode.SELF);
        fixtures.interviews.setVerdict(running.items().get(0), Verdict.FAIL);

        DashboardStats stats = fixtures.statistics.dashboard();

        assertEquals(2, stats.topicCount());
        assertEquals(2, stats.questionCount());
        assertEquals(1, stats.interviewCount());
        assertEquals(1, stats.passCount());
        assertEquals(1, stats.failCount());
        assertEquals(2, stats.ratedCount());
        assertEquals(50, stats.successPercent());
        assertEquals(2, stats.recent().size());
    }

    @Test
    void limitsRecentToFiveEntries() {
        Topic topic = fixtures.topicWithQuestions("Java", 1);
        for (int index = 0; index < 7; index++) {
            InterviewSession session = fixtures.interviews.startTopicInterview("Кандидат " + index, topic.id(),
                    InterviewMode.REVIEWER);
            fixtures.interviews.complete(session.interview().id(), "");
        }

        DashboardStats stats = fixtures.statistics.dashboard();

        assertEquals(5, stats.recent().size());
        assertEquals(7, stats.interviewCount());
        assertEquals(0, stats.passCount());
        assertEquals(0, stats.ratedCount());
        assertTrue(stats.recent().stream().allMatch(summary -> summary.total() == 1));
        for (InterviewSummary summary : stats.recent()) {
            assertTrue(summary.candidateName().startsWith("Кандидат"));
        }
    }

    @Test
    void handlesEmptyDatabase() {
        DashboardStats stats = fixtures.statistics.dashboard();

        assertEquals(0, stats.topicCount());
        assertEquals(0, stats.questionCount());
        assertEquals(0, stats.interviewCount());
        assertEquals(0, stats.ratedCount());
        assertEquals(0, stats.successPercent());
        assertEquals(List.of(), stats.recent());
    }
}
