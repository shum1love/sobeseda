package com.sobeseda;

import com.sobeseda.db.Database;
import com.sobeseda.db.MigrationRunner;
import com.sobeseda.model.InterviewItem;
import com.sobeseda.model.InterviewMode;
import com.sobeseda.model.InterviewSession;
import com.sobeseda.model.InterviewSummary;
import com.sobeseda.model.Topic;
import com.sobeseda.model.Verdict;
import com.sobeseda.service.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersistenceTest {

    @TempDir
    Path directory;

    @Test
    void keepsDataAfterReopen() {
        Path file = directory.resolve("nested").resolve("sobeseda.db");
        long interviewId;

        try (Database database = Database.open(file)) {
            new MigrationRunner().migrate(database);
            Fixtures fixtures = new Fixtures(database);
            Topic topic = fixtures.topicWithQuestions("Java", 2);
            InterviewSession session = fixtures.interviews.startTopicInterview("Иван", topic.id(),
                    InterviewMode.REVIEWER);
            fixtures.interviews.setVerdict(session.items().get(0), Verdict.PASS);
            fixtures.interviews.setVerdict(session.items().get(1), Verdict.SKIP);
            interviewId = session.interview().id();
        }

        try (Database database = Database.open(file)) {
            MigrationRunner runner = new MigrationRunner();
            runner.migrate(database);
            assertEquals(5, runner.currentVersion(database));

            Fixtures fixtures = new Fixtures(database);
            assertEquals(1, fixtures.topics.library("").size());
            assertEquals(2, fixtures.questions.countAll());

            List<InterviewSummary> history = fixtures.interviews.history("");
            assertEquals(1, history.size());
            assertEquals("Иван", history.get(0).candidateName());
            assertEquals(1, history.get(0).pass());
            assertEquals(1, history.get(0).skipped());
            assertEquals(0, history.get(0).ungraded());
            assertEquals(InterviewMode.REVIEWER, history.get(0).mode());

            InterviewSession reloaded = fixtures.interviews.load(interviewId);
            assertEquals(2, reloaded.items().size());
            assertEquals(Verdict.PASS, reloaded.items().get(0).verdict());
            assertEquals(Verdict.SKIP, reloaded.items().get(1).verdict());
            assertEquals(InterviewMode.REVIEWER, reloaded.interview().mode());
        }
    }

    @Test
    void deletesQuestionsWithTopic() {
        try (Database database = Database.open(directory.resolve("cascade.db"))) {
            new MigrationRunner().migrate(database);
            Fixtures fixtures = new Fixtures(database);
            Topic topic = fixtures.topicWithQuestions("Java", 3);

            fixtures.topics.delete(topic.id());

            assertEquals(0, fixtures.questions.countAll());
        }
    }

    @Test
    void keepsInterviewSnapshotAfterQuestionAndTopicRemoved() {
        try (Database database = Database.open(directory.resolve("snapshot.db"))) {
            new MigrationRunner().migrate(database);
            Fixtures fixtures = new Fixtures(database);
            Topic topic = fixtures.topicWithQuestions("Java", 1);
            InterviewSession session = fixtures.interviews.startTopicInterview("Иван", topic.id(),
                    InterviewMode.SELF);
            InterviewItem item = session.items().get(0);
            assertNotNull(item.questionId());
            fixtures.interviews.setVerdict(item, Verdict.FAIL);
            fixtures.interviews.complete(session.interview().id(), "Заметка");

            fixtures.questions.delete(item.questionId());
            fixtures.topics.delete(topic.id());

            InterviewSession reloaded = fixtures.interviews.load(session.interview().id());
            assertEquals(1, reloaded.items().size());
            InterviewItem survivor = reloaded.items().get(0);
            assertNull(survivor.questionId());
            assertNull(survivor.topicId());
            assertEquals("Java", survivor.topicName());
            assertEquals("Java: вопрос 1", survivor.questionText());
            assertEquals("Эталонный ответ 1", survivor.questionAnswer());
            assertEquals(Verdict.FAIL, survivor.verdict());
            assertEquals("Заметка", reloaded.interview().note());
            assertEquals(InterviewMode.SELF, reloaded.interview().mode());
            assertTrue(reloaded.interview().finishedAt() != null);
        }
    }

    @Test
    void deletedInterviewStaysDeletedAfterReopen() {
        Path file = directory.resolve("delete.db");
        long interviewId;

        try (Database database = Database.open(file)) {
            new MigrationRunner().migrate(database);
            Fixtures fixtures = new Fixtures(database);
            Topic topic = fixtures.topicWithQuestions("Java", 2);
            InterviewSession session = fixtures.interviews.startTopicInterview("Иван", topic.id(),
                    InterviewMode.REVIEWER);
            fixtures.interviews.setVerdict(session.items().get(0), Verdict.PASS);
            interviewId = session.interview().id();
            fixtures.interviews.delete(interviewId);
        }

        try (Database database = Database.open(file)) {
            new MigrationRunner().migrate(database);
            Fixtures fixtures = new Fixtures(database);

            assertTrue(fixtures.interviews.history("").isEmpty());
            assertEquals(0, fixtures.statistics.dashboard().ratedCount());
            assertThrows(ValidationException.class, () -> fixtures.interviews.load(interviewId));
            assertEquals(2, fixtures.questions.countAll());
        }
    }

    @Test
    void createsDatabaseDirectoryAutomatically() {
        Path file = directory.resolve("deep").resolve("deeper").resolve("data.db");

        try (Database database = Database.open(file)) {
            new MigrationRunner().migrate(database);
            assertTrue(java.nio.file.Files.exists(file));
        }
    }
}
