package com.sobeseda;

import com.sobeseda.model.InterviewItem;
import com.sobeseda.model.InterviewMode;
import com.sobeseda.model.InterviewReport;
import com.sobeseda.model.InterviewSession;
import com.sobeseda.model.InterviewStatus;
import com.sobeseda.model.InterviewSummary;
import com.sobeseda.model.InterviewType;
import com.sobeseda.model.Topic;
import com.sobeseda.model.TopicPlan;
import com.sobeseda.model.TopicShortage;
import com.sobeseda.model.Verdict;
import com.sobeseda.service.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterviewServiceTest {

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
    void topicInterviewIncludesEveryQuestionOnce() {
        Topic topic = fixtures.topicWithQuestions("Java", 3);

        InterviewSession session = fixtures.interviews.startTopicInterview("Иван Петров", topic.id(),
                InterviewMode.REVIEWER);

        assertEquals(InterviewType.TOPIC, session.interview().type());
        assertEquals(InterviewStatus.IN_PROGRESS, session.interview().status());
        assertEquals(topic.id(), session.interview().topicId());
        assertEquals("Java", session.interview().topicsLabel());
        assertEquals(3, session.items().size());
        assertEquals(List.of(1, 2, 3), session.items().stream().map(InterviewItem::position).toList());
        assertEquals(3, session.items().stream().map(InterviewItem::questionText).distinct().count());
        assertTrue(session.items().stream().noneMatch(InterviewItem::rated));
    }

    @Test
    void topicInterviewKeepsRepositoryQuestionOrder() {
        Topic topic = fixtures.topicWithQuestions("Java", 3);

        InterviewSession session = fixtures.interviews.startTopicInterview("Иван Петров", topic.id(),
                InterviewMode.REVIEWER);

        assertEquals(List.of("Java: вопрос 1", "Java: вопрос 2", "Java: вопрос 3"),
                session.items().stream().map(InterviewItem::questionText).toList());
    }

    @Test
    void topicInterviewCanUseRandomQuestionOrder() {
        Topic topic = fixtures.topicWithQuestions("Java", 3);
        List<String> sequential = List.of("Java: вопрос 1", "Java: вопрос 2", "Java: вопрос 3");

        InterviewSession session = fixtures.interviews.startTopicInterview("Иван Петров", topic.id(),
                InterviewMode.REVIEWER, true);

        List<String> randomized = session.items().stream()
                .map(InterviewItem::questionText)
                .toList();
        assertEquals(3, randomized.stream().distinct().count());
        assertNotEquals(sequential, randomized);
    }

    @Test
    void storesAndExposesInterviewMode() {
        Topic topic = fixtures.topicWithQuestions("Java", 1);

        InterviewSession reviewer = fixtures.interviews.startTopicInterview("Иван", topic.id(),
                InterviewMode.REVIEWER);
        InterviewSession self = fixtures.interviews.startTopicInterview("Пётр", topic.id(), InterviewMode.SELF);
        InterviewSession fallback = fixtures.interviews.startTopicInterview("Анна", topic.id(), null);

        assertEquals(InterviewMode.REVIEWER, fixtures.interviews.load(reviewer.interview().id()).interview().mode());
        assertEquals(InterviewMode.SELF, fixtures.interviews.load(self.interview().id()).interview().mode());
        assertEquals(InterviewMode.REVIEWER, fallback.interview().mode());

        assertEquals(InterviewMode.SELF, fixtures.interviews.history("Пётр").get(0).mode());
        assertTrue(InterviewMode.REVIEWER.showsAnswerImmediately());
        assertFalse(InterviewMode.SELF.showsAnswerImmediately());
        assertEquals("Я спрашиваю", InterviewMode.REVIEWER.label());
        assertEquals("Проверяю себя", InterviewMode.SELF.label());
    }

    @Test
    void rejectsTopicInterviewWithoutCandidateOrQuestions() {
        Topic empty = fixtures.topics.create("Пустая тема", "");

        assertThrows(ValidationException.class, () -> fixtures.interviews
                .startTopicInterview("  ", empty.id(), InterviewMode.REVIEWER));
        assertThrows(ValidationException.class, () -> fixtures.interviews
                .startTopicInterview("Иван", empty.id(), InterviewMode.REVIEWER));
        assertThrows(ValidationException.class, () -> fixtures.interviews
                .startTopicInterview("Иван", 999L, InterviewMode.REVIEWER));
    }

    @Test
    void fullInterviewCapsRequestedCountByAvailability() {
        Topic java = fixtures.topicWithQuestions("Java", 3);
        Topic sql = fixtures.topicWithQuestions("SQL", 12);
        List<TopicPlan> plans = List.of(new TopicPlan(java.id(), "Java", 10), new TopicPlan(sql.id(), "SQL", 10));

        List<TopicShortage> shortages = fixtures.interviews.findShortages(plans);
        assertEquals(1, shortages.size());
        assertEquals("Java", shortages.get(0).topicName());
        assertEquals(10, shortages.get(0).requested());
        assertEquals(3, shortages.get(0).available());

        InterviewSession session = fixtures.interviews.startFullInterview("Пётр", plans, InterviewMode.SELF);

        assertEquals(InterviewType.FULL, session.interview().type());
        assertEquals(InterviewMode.SELF, session.interview().mode());
        assertEquals(13, session.items().size());
        assertEquals("Java, SQL", session.interview().topicsLabel());
        assertEquals(13, session.items().stream().map(InterviewItem::questionText).distinct().count());
        assertFalse(session.items().stream().anyMatch(item -> item.topicName().isBlank()));
    }

    @Test
    void mergesDuplicateTopicPlans() {
        Topic topic = fixtures.topicWithQuestions("Java", 5);

        InterviewSession session = fixtures.interviews.startFullInterview("Иван", List.of(
                new TopicPlan(topic.id(), "Java", 2),
                new TopicPlan(topic.id(), "Java", 2)), InterviewMode.REVIEWER);

        assertEquals(4, session.items().size());
        assertEquals(4, session.items().stream().map(InterviewItem::questionText).distinct().count());
    }

    @Test
    void rejectsFullInterviewWithoutUsableTopics() {
        Topic empty = fixtures.topics.create("Пустая", "");

        assertThrows(ValidationException.class, () -> fixtures.interviews
                .startFullInterview("Иван", List.of(), InterviewMode.REVIEWER));
        assertThrows(ValidationException.class, () -> fixtures.interviews
                .startFullInterview("Иван", List.of(new TopicPlan(empty.id(), "Пустая", 10)),
                        InterviewMode.REVIEWER));
        assertThrows(ValidationException.class, () -> fixtures.interviews
                .startFullInterview("  ", List.of(new TopicPlan(empty.id(), "Пустая", 10)),
                        InterviewMode.REVIEWER));
    }

    @Test
    void persistsVerdictAndComment() {
        Topic topic = fixtures.topicWithQuestions("Java", 2);
        InterviewSession session = fixtures.interviews.startTopicInterview("Анна", topic.id(),
                InterviewMode.REVIEWER);
        InterviewItem first = session.items().get(0);

        InterviewItem rated = fixtures.interviews.setVerdict(first, Verdict.PASS);
        assertEquals(Verdict.PASS, rated.verdict());
        assertNotNull(rated.answeredAt());

        InterviewItem commented = fixtures.interviews.setComment(rated, "  подробный ответ  ");
        assertEquals("подробный ответ", commented.comment());

        InterviewSession reloaded = fixtures.interviews.load(session.interview().id());
        assertEquals(Verdict.PASS, reloaded.items().get(0).verdict());
        assertEquals("подробный ответ", reloaded.items().get(0).comment());
    }

    @Test
    void persistsSkippedVerdictWithoutTreatingItAsRated() {
        Topic topic = fixtures.topicWithQuestions("Java", 1);
        InterviewSession session = fixtures.interviews.startTopicInterview("Анна", topic.id(),
                InterviewMode.REVIEWER);

        InterviewItem skipped = fixtures.interviews.setVerdict(session.items().get(0), Verdict.SKIP);

        assertEquals(Verdict.SKIP, skipped.verdict());
        assertFalse(skipped.rated());
        assertEquals(Verdict.SKIP, fixtures.interviews.load(session.interview().id()).items().get(0).verdict());
    }

    @Test
    void completesInterviewAndKeepsReportStable() {
        Topic topic = fixtures.topicWithQuestions("Java", 3);
        InterviewSession session = fixtures.interviews.startTopicInterview("Анна", topic.id(),
                InterviewMode.SELF);
        fixtures.interviews.setVerdict(session.items().get(0), Verdict.PASS);
        fixtures.interviews.setVerdict(session.items().get(1), Verdict.FAIL);
        fixtures.interviews.setVerdict(session.items().get(2), Verdict.SKIP);

        InterviewReport report = fixtures.interviews.complete(session.interview().id(), "Сильный кандидат");

        assertEquals(InterviewStatus.COMPLETED, report.interview().status());
        assertEquals(InterviewMode.SELF, report.interview().mode());
        assertNotNull(report.interview().finishedAt());
        assertEquals(3, report.total());
        assertEquals(1, report.pass());
        assertEquals(1, report.fail());
        assertEquals(1, report.skipped());
        assertEquals(0, report.ungraded());
        assertEquals(50, report.successPercent());
        assertEquals("Сильный кандидат", report.note());
        assertEquals(1, report.failedItems().size());

        InterviewReport repeated = fixtures.interviews.complete(session.interview().id(), "Другая заметка");
        assertEquals(1, repeated.pass());
        assertEquals("Сильный кандидат", repeated.note());
    }

    @Test
    void savesNoteSeparatelyFromCompletion() {
        Topic topic = fixtures.topicWithQuestions("Java", 1);
        InterviewSession session = fixtures.interviews.startTopicInterview("Анна", topic.id(),
                InterviewMode.REVIEWER);

        fixtures.interviews.saveNote(session.interview().id(), "  заметка  ");
        assertEquals("заметка", fixtures.interviews.find(session.interview().id()).orElseThrow().note());

        fixtures.interviews.complete(session.interview().id(), "");
        assertEquals("", fixtures.interviews.find(session.interview().id()).orElseThrow().note());
    }

    @Test
    void keepsHistoryOrderedByStartDate() {
        Fixtures older = new Fixtures(Clock.fixed(Instant.parse("2025-12-01T09:00:00Z"), ZoneOffset.UTC),
                new Random(3));
        try {
            Topic topic = older.topicWithQuestions("Java", 1);
            InterviewSession session = older.interviews.startTopicInterview("Старый кандидат", topic.id(),
                    InterviewMode.REVIEWER);
            older.interviews.complete(session.interview().id(), "");

            List<InterviewSummary> byTopic = older.interviews.history("Java");
            assertEquals(1, byTopic.size());

            assertEquals(1, older.interviews.history("старый").size());
            assertTrue(older.interviews.history("нет такого").isEmpty());
        } finally {
            older.close();
        }
    }

    @Test
    void samplesWithoutRepeatsForLargePool() {
        Topic topic = fixtures.topicWithQuestions("Java", 40);

        InterviewSession session = fixtures.interviews.startFullInterview("Иван",
                List.of(new TopicPlan(topic.id(), "Java", 10)), InterviewMode.SELF);

        assertEquals(10, session.items().size());
        assertEquals(10, session.items().stream().map(InterviewItem::questionText).distinct().count());
    }

    @Test
    void deletesSingleInterviewAndKeepsLibrary() {
        Topic topic = fixtures.topicWithQuestions("Java", 2);
        InterviewSession removed = fixtures.interviews.startTopicInterview("Иван", topic.id(),
                InterviewMode.REVIEWER);
        InterviewSession kept = fixtures.interviews.startTopicInterview("Пётр", topic.id(), InterviewMode.SELF);
        fixtures.interviews.setVerdict(removed.items().get(0), Verdict.PASS);
        fixtures.interviews.complete(removed.interview().id(), "заметка");
        fixtures.interviews.setVerdict(kept.items().get(0), Verdict.FAIL);

        fixtures.interviews.delete(removed.interview().id());

        List<InterviewSummary> history = fixtures.interviews.history("");
        assertEquals(1, history.size());
        assertEquals("Пётр", history.get(0).candidateName());
        assertThrows(ValidationException.class, () -> fixtures.interviews.load(removed.interview().id()));

        assertEquals(2, fixtures.questions.countAll());
        assertEquals(1, fixtures.topics.library("").size());
        assertEquals(0, fixtures.statistics.dashboard().passCount());
        assertEquals(1, fixtures.statistics.dashboard().failCount());
        assertEquals(0, fixtures.statistics.dashboard().interviewCount());
    }

    @Test
    void clearsWholeHistoryKeepingLibrary() {
        Topic topic = fixtures.topicWithQuestions("Java", 2);
        InterviewSession first = fixtures.interviews.startTopicInterview("Иван", topic.id(),
                InterviewMode.REVIEWER);
        InterviewSession second = fixtures.interviews.startTopicInterview("Пётр", topic.id(),
                InterviewMode.REVIEWER);
        fixtures.interviews.setVerdict(first.items().get(0), Verdict.PASS);
        fixtures.interviews.setVerdict(second.items().get(0), Verdict.FAIL);

        int removed = fixtures.interviews.deleteAllHistory();

        assertEquals(2, removed);
        assertTrue(fixtures.interviews.history("").isEmpty());
        assertEquals(0, fixtures.statistics.dashboard().ratedCount());
        assertEquals(2, fixtures.questions.countAll());
        assertEquals(1, fixtures.topics.library("").size());
    }

    @Test
    void rejectsDeletingUnknownInterview() {
        assertThrows(ValidationException.class, () -> fixtures.interviews.delete(404L));
        assertEquals(0, fixtures.interviews.deleteAllHistory());
    }

    @Test
    void reportsUnknownInterviewAsValidationError() {
        assertThrows(ValidationException.class, () -> fixtures.interviews.load(404L));
        assertThrows(ValidationException.class, () -> fixtures.interviews.complete(404L, ""));
        assertNull(fixtures.interviews.find(404L).orElse(null));
    }
}
