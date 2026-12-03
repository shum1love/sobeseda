package com.sobeseda.service;

import com.sobeseda.db.Database;
import com.sobeseda.model.Interview;
import com.sobeseda.model.InterviewItem;
import com.sobeseda.model.InterviewMode;
import com.sobeseda.model.InterviewReport;
import com.sobeseda.model.InterviewSession;
import com.sobeseda.model.InterviewStatus;
import com.sobeseda.model.InterviewSummary;
import com.sobeseda.model.InterviewType;
import com.sobeseda.model.Question;
import com.sobeseda.model.Topic;
import com.sobeseda.model.TopicPlan;
import com.sobeseda.model.TopicShortage;
import com.sobeseda.model.Verdict;
import com.sobeseda.repository.InterviewRepository;
import com.sobeseda.repository.QuestionRepository;
import com.sobeseda.repository.TopicRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

public final class InterviewService {

    private static final int MAX_CANDIDATE_LENGTH = 120;

    private final Database database;
    private final InterviewRepository interviews;
    private final QuestionRepository questions;
    private final TopicRepository topics;
    private final ReportService reports;
    private final Random random;
    private final Clock clock;

    public InterviewService(Database database, InterviewRepository interviews, QuestionRepository questions,
                            TopicRepository topics, ReportService reports, Random random, Clock clock) {
        this.database = database;
        this.interviews = interviews;
        this.questions = questions;
        this.topics = topics;
        this.reports = reports;
        this.random = random;
        this.clock = clock;
    }

    public List<TopicShortage> findShortages(List<TopicPlan> plans) {
        List<TopicShortage> shortages = new ArrayList<>();
        for (TopicPlan plan : normalize(plans)) {
            int available = questions.findByTopic(plan.topicId()).size();
            if (plan.requestedCount() > available) {
                shortages.add(new TopicShortage(plan.topicId(), plan.topicName(), plan.requestedCount(), available));
            }
        }
        return shortages;
    }

    public InterviewSession startTopicInterview(String candidateName, long topicId, InterviewMode mode) {
        String candidate = requireCandidate(candidateName);
        Topic topic = topics.findById(topicId)
                .orElseThrow(() -> new ValidationException("Тема не найдена"));
        List<Question> pool = questions.findByTopic(topic.id());
        if (pool.isEmpty()) {
            throw new ValidationException("В теме «" + topic.name() + "» нет вопросов");
        }
        List<Question> picked = sample(pool, pool.size());
        List<Draft> drafts = picked.stream().map(question -> new Draft(topic, question)).toList();
        List<TopicPlan> plan = List.of(new TopicPlan(topic.id(), topic.name(), picked.size()));
        return createSession(candidate, InterviewType.TOPIC, normalizeMode(mode), topic.id(), plan, drafts);
    }

    public InterviewSession startFullInterview(String candidateName, List<TopicPlan> plans, InterviewMode mode) {
        String candidate = requireCandidate(candidateName);
        List<TopicPlan> requested = normalize(plans);
        if (requested.isEmpty()) {
            throw new ValidationException("Выберите хотя бы одну тему");
        }
        List<Draft> drafts = new ArrayList<>();
        List<TopicPlan> effective = new ArrayList<>();
        for (TopicPlan plan : requested) {
            Topic topic = topics.findById(plan.topicId())
                    .orElseThrow(() -> new ValidationException("Тема не найдена: " + plan.topicName()));
            List<Question> pool = questions.findByTopic(topic.id());
            if (pool.isEmpty()) {
                continue;
            }
            int take = Math.min(plan.requestedCount(), pool.size());
            List<Question> picked = sample(pool, take);
            effective.add(new TopicPlan(topic.id(), topic.name(), take));
            for (Question question : picked) {
                drafts.add(new Draft(topic, question));
            }
        }
        if (drafts.isEmpty()) {
            throw new ValidationException("В выбранных темах нет вопросов. Сначала добавьте вопросы в библиотеку");
        }
        return createSession(candidate, InterviewType.FULL, normalizeMode(mode), null, effective, drafts);
    }

    public InterviewSession load(long interviewId) {
        Interview interview = interviews.findById(interviewId)
                .orElseThrow(() -> new ValidationException("Собеседование не найдено"));
        return new InterviewSession(interview, interviews.findItems(interviewId));
    }

    public Optional<Interview> find(long interviewId) {
        return interviews.findById(interviewId);
    }

    public List<InterviewSummary> history(String search) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        return interviews.findSummaries().stream()
                .filter(summary -> term.isEmpty()
                        || summary.candidateName().toLowerCase(Locale.ROOT).contains(term)
                        || summary.topicsLabel().toLowerCase(Locale.ROOT).contains(term))
                .toList();
    }

    public InterviewItem setVerdict(InterviewItem item, Verdict verdict) {
        Instant answeredAt = Instant.now(clock);
        interviews.updateVerdict(item.id(), verdict, answeredAt);
        return new InterviewItem(item.id(), item.interviewId(), item.questionId(), item.topicId(), item.position(),
                item.topicName(), item.questionText(), item.questionAnswer(), item.difficulty(),
                verdict, item.comment(), answeredAt);
    }

    public InterviewItem setComment(InterviewItem item, String comment) {
        String clean = comment == null ? "" : comment.trim();
        interviews.updateComment(item.id(), clean);
        return new InterviewItem(item.id(), item.interviewId(), item.questionId(), item.topicId(), item.position(),
                item.topicName(), item.questionText(), item.questionAnswer(), item.difficulty(),
                item.verdict(), clean, item.answeredAt());
    }

    public void saveNote(long interviewId, String note) {
        interviews.updateNote(interviewId, note == null ? "" : note.trim());
    }

    public InterviewReport complete(long interviewId, String note) {
        Interview interview = interviews.findById(interviewId)
                .orElseThrow(() -> new ValidationException("Собеседование не найдено"));
        if (interview.status() == InterviewStatus.COMPLETED) {
            return reports.build(interviewId);
        }
        interviews.complete(interviewId, note == null ? "" : note.trim(), Instant.now(clock));
        return reports.build(interviewId);
    }

    private InterviewSession createSession(String candidateName, InterviewType type, InterviewMode mode, Long topicId,
                                           List<TopicPlan> plans, List<Draft> drafts) {
        String topicsLabel = String.join(", ", plans.stream().map(TopicPlan::topicName).toList());
        Instant startedAt = Instant.now(clock);
        long[] interviewId = new long[1];
        database.inTransaction(() -> {
            long id = interviews.insertInterview(candidateName, type, InterviewStatus.IN_PROGRESS, mode,
                    topicId, topicsLabel, "", startedAt);
            interviewId[0] = id;
            for (TopicPlan plan : plans) {
                long actual = drafts.stream().filter(draft -> draft.topic().id() == plan.topicId()).count();
                interviews.insertInterviewTopic(id, plan.topicId(), plan.topicName(),
                        plan.requestedCount(), (int) actual);
            }
            int position = 1;
            for (Draft draft : drafts) {
                interviews.insertItem(id, draft.question().id(), draft.topic().id(), position++,
                        draft.topic().name(), draft.question().text(), draft.question().answer(),
                        draft.question().difficulty());
            }
        });
        return load(interviewId[0]);
    }

    private List<Question> sample(List<Question> pool, int count) {
        List<Question> copy = new ArrayList<>(pool);
        Collections.shuffle(copy, random);
        return copy.subList(0, Math.min(count, copy.size()));
    }

    private List<TopicPlan> normalize(List<TopicPlan> plans) {
        Map<Long, TopicPlan> merged = new LinkedHashMap<>();
        if (plans == null) {
            return List.of();
        }
        for (TopicPlan plan : plans) {
            if (plan == null || plan.requestedCount() < 1) {
                continue;
            }
            merged.merge(plan.topicId(), plan,
                    (first, second) -> first.withRequestedCount(first.requestedCount() + second.requestedCount()));
        }
        return List.copyOf(merged.values());
    }

    private InterviewMode normalizeMode(InterviewMode mode) {
        return mode == null ? InterviewMode.REVIEWER : mode;
    }

    private String requireCandidate(String candidateName) {
        String clean = candidateName == null ? "" : candidateName.trim();
        if (clean.isEmpty()) {
            throw new ValidationException("Укажите имя кандидата");
        }
        if (clean.length() > MAX_CANDIDATE_LENGTH) {
            throw new ValidationException("Имя кандидата длиннее " + MAX_CANDIDATE_LENGTH + " символов");
        }
        return clean;
    }

    private record Draft(Topic topic, Question question) {
    }
}
