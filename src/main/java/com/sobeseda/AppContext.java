package com.sobeseda;

import com.sobeseda.db.Database;
import com.sobeseda.repository.InterviewRepository;
import com.sobeseda.repository.QuestionRepository;
import com.sobeseda.repository.TopicRepository;
import com.sobeseda.service.InterviewService;
import com.sobeseda.service.LibraryService;
import com.sobeseda.service.QuestionService;
import com.sobeseda.service.ReportService;
import com.sobeseda.service.StatisticsService;
import com.sobeseda.service.TopicService;
import com.sobeseda.ui.Navigator;

import java.time.Clock;
import java.util.Random;

public final class AppContext {

    private final TopicService topics;
    private final QuestionService questions;
    private final InterviewService interviews;
    private final StatisticsService statistics;
    private final ReportService reports;
    private final LibraryService library;
    private Navigator navigator;

    private AppContext(TopicService topics, QuestionService questions, InterviewService interviews,
                       StatisticsService statistics, ReportService reports, LibraryService library) {
        this.topics = topics;
        this.questions = questions;
        this.interviews = interviews;
        this.statistics = statistics;
        this.reports = reports;
        this.library = library;
    }

    public static AppContext create(Database database) {
        TopicRepository topicRepository = new TopicRepository(database);
        QuestionRepository questionRepository = new QuestionRepository(database);
        InterviewRepository interviewRepository = new InterviewRepository(database);

        ReportService reportService = new ReportService(interviewRepository);
        InterviewService interviewService = new InterviewService(database, interviewRepository,
                questionRepository, topicRepository, reportService, new Random(), Clock.systemDefaultZone());
        TopicService topicService = new TopicService(topicRepository);
        QuestionService questionService = new QuestionService(questionRepository);

        return new AppContext(topicService,
                questionService,
                interviewService,
                new StatisticsService(topicRepository, questionRepository, interviewRepository),
                reportService,
                new LibraryService(database, topicService, questionService));
    }

    public TopicService topics() {
        return topics;
    }

    public QuestionService questions() {
        return questions;
    }

    public InterviewService interviews() {
        return interviews;
    }

    public StatisticsService statistics() {
        return statistics;
    }

    public ReportService reports() {
        return reports;
    }

    public LibraryService library() {
        return library;
    }

    public Navigator navigator() {
        return navigator;
    }

    public void attachNavigator(Navigator navigator) {
        this.navigator = navigator;
    }
}
