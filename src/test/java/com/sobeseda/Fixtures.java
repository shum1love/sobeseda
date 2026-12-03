package com.sobeseda;

import com.sobeseda.db.Database;
import com.sobeseda.db.MigrationRunner;
import com.sobeseda.model.Difficulty;
import com.sobeseda.model.Topic;
import com.sobeseda.repository.InterviewRepository;
import com.sobeseda.repository.QuestionRepository;
import com.sobeseda.repository.TopicRepository;
import com.sobeseda.service.InterviewService;
import com.sobeseda.service.LibraryService;
import com.sobeseda.service.QuestionService;
import com.sobeseda.service.ReportService;
import com.sobeseda.service.StatisticsService;
import com.sobeseda.service.TopicService;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;

final class Fixtures implements AutoCloseable {

    static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    final Database database;
    final TopicService topics;
    final QuestionService questions;
    final InterviewService interviews;
    final ReportService reports;
    final StatisticsService statistics;
    final LibraryService library;

    Fixtures() {
        this(openInMemory(), Clock.fixed(NOW, ZoneOffset.UTC), new Random(11));
    }

    Fixtures(Clock clock, Random random) {
        this(openInMemory(), clock, random);
    }

    Fixtures(Database database) {
        this(database, Clock.fixed(NOW, ZoneOffset.UTC), new Random(11));
    }

    private Fixtures(Database database, Clock clock, Random random) {
        this.database = database;

        TopicRepository topicRepository = new TopicRepository(database);
        QuestionRepository questionRepository = new QuestionRepository(database);
        InterviewRepository interviewRepository = new InterviewRepository(database);

        topics = new TopicService(topicRepository);
        questions = new QuestionService(questionRepository);
        reports = new ReportService(interviewRepository);
        interviews = new InterviewService(database, interviewRepository, questionRepository, topicRepository,
                reports, random, clock);
        statistics = new StatisticsService(topicRepository, questionRepository, interviewRepository);
        library = new LibraryService(database, topics, questions);
    }

    private static Database openInMemory() {
        Database database = Database.openInMemory();
        new MigrationRunner().migrate(database);
        return database;
    }

    Topic topicWithQuestions(String name, int count) {
        Topic topic = topics.create(name, "Описание темы " + name);
        for (int index = 1; index <= count; index++) {
            questions.create(topic.id(), name + ": вопрос " + index, "Эталонный ответ " + index,
                    "Пояснение " + index, Difficulty.MIDDLE, List.of("тег" + index));
        }
        return topic;
    }

    @Override
    public void close() {
        database.close();
    }
}
