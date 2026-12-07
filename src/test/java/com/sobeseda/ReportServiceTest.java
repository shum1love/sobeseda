package com.sobeseda;

import com.sobeseda.model.InterviewItem;
import com.sobeseda.model.InterviewMode;
import com.sobeseda.model.InterviewReport;
import com.sobeseda.model.InterviewSession;
import com.sobeseda.model.Topic;
import com.sobeseda.model.TopicPlan;
import com.sobeseda.model.TopicResult;
import com.sobeseda.model.Verdict;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportServiceTest {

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
    void buildsBreakdownPerTopic() {
        Topic java = fixtures.topicWithQuestions("Java", 2);
        Topic sql = fixtures.topicWithQuestions("SQL", 2);
        InterviewSession session = fixtures.interviews.startFullInterview("Иван", List.of(
                new TopicPlan(java.id(), "Java", 2),
                new TopicPlan(sql.id(), "SQL", 2)), InterviewMode.REVIEWER);

        for (InterviewItem item : session.items()) {
            if ("Java".equals(item.topicName())) {
                fixtures.interviews.setVerdict(item, item.position() == 1 ? Verdict.PASS : Verdict.FAIL);
            } else {
                fixtures.interviews.setVerdict(item, Verdict.PASS);
            }
        }

        InterviewReport report = fixtures.reports.build(session.interview().id());

        assertEquals(4, report.total());
        assertEquals(3, report.pass());
        assertEquals(1, report.fail());
        assertEquals(0, report.ungraded());
        assertEquals(75, report.successPercent());

        List<TopicResult> topics = report.topics();
        assertEquals(2, topics.size());
        assertEquals("Java", topics.get(0).topicName());
        assertEquals(2, topics.get(0).total());
        assertEquals(1, topics.get(0).pass());
        assertEquals(1, topics.get(0).fail());
        assertEquals(50, topics.get(0).successPercent());
        assertEquals("SQL", topics.get(1).topicName());
        assertEquals(100, topics.get(1).successPercent());

        assertEquals(1, report.failedItems().size());
        assertTrue(report.failedItems().get(0).questionText().startsWith("Java"));
    }

    @Test
    void countsUngradedQuestions() {
        Topic topic = fixtures.topicWithQuestions("Java", 3);
        InterviewSession session = fixtures.interviews.startTopicInterview("Анна", topic.id(),
                InterviewMode.REVIEWER);
        fixtures.interviews.setVerdict(session.items().get(0), Verdict.PASS);

        InterviewReport report = fixtures.reports.build(session.interview().id());

        assertEquals(2, report.ungraded());
        assertEquals(100, report.successPercent());
        assertEquals(2, report.topics().get(0).ungraded());
        assertEquals(3, report.topics().get(0).total());
    }

    @Test
    void countsSkippedSeparatelyAndExcludesThemFromSuccessPercent() {
        Topic topic = fixtures.topicWithQuestions("Java", 4);
        InterviewSession session = fixtures.interviews.startTopicInterview("Анна", topic.id(),
                InterviewMode.REVIEWER);
        fixtures.interviews.setVerdict(session.items().get(0), Verdict.PASS);
        fixtures.interviews.setVerdict(session.items().get(1), Verdict.SKIP);

        InterviewReport report = fixtures.reports.build(session.interview().id());

        assertEquals(1, report.skipped());
        assertEquals(2, report.ungraded());
        assertEquals(1, report.topics().get(0).skipped());
        assertEquals(2, report.topics().get(0).ungraded());
        assertEquals(100, report.successPercent());
    }

    @Test
    void reportReflectsNoteFromCompletion() {
        Topic topic = fixtures.topicWithQuestions("Java", 1);
        InterviewSession session = fixtures.interviews.startTopicInterview("Анна", topic.id(),
                InterviewMode.REVIEWER);
        fixtures.interviews.setVerdict(session.items().get(0), Verdict.PASS);

        InterviewReport report = fixtures.interviews.complete(session.interview().id(), "Рекомендую");

        assertEquals("Рекомендую", report.note());
        assertTrue(report.failedItems().isEmpty());
    }
}
