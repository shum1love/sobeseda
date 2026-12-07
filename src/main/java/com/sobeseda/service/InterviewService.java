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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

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
        return startTopicInterview(candidateName, topicId, mode, false);
    }

    public InterviewSession startTopicInterview(String candidateName, long topicId, InterviewMode mode,
                                                boolean randomOrder) {
        String candidate = requireCandidate(candidateName);
        Topic topic = topics.findById(topicId)
                .orElseThrow(() -> new ValidationException("Тема не найдена"));
        List<Question> pool = questions.findByTopic(topic.id());
        if (pool.isEmpty()) {
            throw new ValidationException("В теме «" + topic.name() + "» нет вопросов");
        }
        List<Question> picked = sample(pool, pool.size(), randomOrder);
        List<Draft> drafts = picked.stream().map(question -> new Draft(topic, question)).toList();
        List<TopicPlan> plan = List.of(new TopicPlan(topic.id(), topic.name(), picked.size()));
        return createSession(candidate, InterviewType.TOPIC, normalizeMode(mode), topic.id(), plan, drafts);
    }

    public InterviewSession startFullInterview(String candidateName, List<TopicPlan> plans, InterviewMode mode) {
        return startFullInterview(candidateName, plans, mode, false);
    }

    public InterviewSession startFullInterview(String candidateName, List<TopicPlan> plans, InterviewMode mode,
                                               boolean randomOrder) {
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
            List<Question> picked = sample(pool, take, randomOrder);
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
        return item.withVerdict(verdict, answeredAt);
    }

    public InterviewItem setComment(InterviewItem item, String comment) {
        String clean = comment == null ? "" : comment.trim();
        interviews.updateComment(item.id(), clean);
        return item.withComment(clean);
    }

    public void saveNote(long interviewId, String note) {
        interviews.updateNote(interviewId, note == null ? "" : note.trim());
    }

    public void delete(long interviewId) {
        Interview interview = interviews.findById(interviewId)
                .orElseThrow(() -> new ValidationException("Собеседование не найдено"));
        interviews.delete(interview.id());
    }

    /**
     * Удаляет все собеседования вместе с оценками. Вопросы, темы и их статистика не затрагиваются.
     */
    public int deleteAllHistory() {
        return interviews.deleteAll();
    }

    public int count() {
        return interviews.countAll();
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
        Map<Long, Integer> questionsPerTopic = new HashMap<>();
        for (Draft draft : drafts) {
            questionsPerTopic.merge(draft.topic().id(), 1, Integer::sum);
        }
        AtomicLong interviewId = new AtomicLong();
        database.inTransaction(() -> {
            long id = interviews.insertInterview(candidateName, type, InterviewStatus.IN_PROGRESS, mode,
                    topicId, topicsLabel, "", startedAt);
            interviewId.set(id);
            for (TopicPlan plan : plans) {
                interviews.insertInterviewTopic(id, plan.topicId(), plan.topicName(),
                        plan.requestedCount(), questionsPerTopic.getOrDefault(plan.topicId(), 0));
            }
            int position = 1;
            for (Draft draft : drafts) {
                interviews.insertItem(id, draft.question().id(), draft.topic().id(), position++,
                        draft.topic().name(), draft.question().text(), draft.question().answer(),
                        draft.question().difficulty());
            }
        });
        return load(interviewId.get());
    }

    private List<Question> sample(List<Question> pool, int count, boolean randomOrder) {
        List<Question> copy = new ArrayList<>(pool);
        if (randomOrder) {
            Collections.shuffle(copy, random);
        }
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
