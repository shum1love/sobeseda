package com.sobeseda.service;

import com.sobeseda.model.Difficulty;
import com.sobeseda.model.Question;
import com.sobeseda.repository.QuestionRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class QuestionService {

    private static final int MAX_TEXT_LENGTH = 5000;
    private static final int MAX_ANSWER_LENGTH = 20000;
    private static final int MAX_NOTES_LENGTH = 5000;
    private static final int MAX_TAGS = 12;
    private static final int MAX_TAG_LENGTH = 40;

    private final QuestionRepository questions;

    public QuestionService(QuestionRepository questions) {
        this.questions = questions;
    }

    public List<Question> list(long topicId, String search, Difficulty difficulty) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        return questions.findByTopic(topicId).stream()
                .filter(question -> difficulty == null || question.difficulty() == difficulty)
                .filter(question -> matches(question, term))
                .sorted(Comparator.comparingInt((Question question) -> question.difficulty().order())
                        .thenComparing(Question::text, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<Question> listInLibraryOrder(long topicId) {
        return questions.findByTopic(topicId);
    }

    public Question require(long id) {
        return questions.findById(id)
                .orElseThrow(() -> new ValidationException("Вопрос не найден"));
    }

    public Question create(long topicId, String text, String answer, String notes,
                           Difficulty difficulty, List<String> tags) {
        return create(topicId, null, text, answer, notes, difficulty, tags);
    }

    public Question create(long topicId, String externalId, String text, String answer, String notes,
                           Difficulty difficulty, List<String> tags) {
        String cleanText = requireText(text);
        String cleanAnswer = clean(answer, MAX_ANSWER_LENGTH, "Ответ");
        String cleanNotes = clean(notes, MAX_NOTES_LENGTH, "Пояснение");
        Difficulty cleanDifficulty = difficulty == null ? Difficulty.MIDDLE : difficulty;
        List<String> cleanTags = cleanTags(tags);
        if (questions.existsWithText(topicId, cleanText, null)) {
            throw new ValidationException("Такой вопрос уже есть в этой теме");
        }
        long id = questions.insert(topicId, externalId, cleanText, cleanAnswer, cleanNotes, cleanDifficulty,
                cleanTags, Instant.now());
        return require(id);
    }

    public Question update(long id, String text, String answer, String notes,
                           Difficulty difficulty, List<String> tags) {
        Question existing = require(id);
        String cleanText = requireText(text);
        String cleanAnswer = clean(answer, MAX_ANSWER_LENGTH, "Ответ");
        String cleanNotes = clean(notes, MAX_NOTES_LENGTH, "Пояснение");
        Difficulty cleanDifficulty = difficulty == null ? existing.difficulty() : difficulty;
        List<String> cleanTags = cleanTags(tags);
        if (questions.existsWithText(existing.topicId(), cleanText, existing.id())) {
            throw new ValidationException("Такой вопрос уже есть в этой теме");
        }
        questions.update(id, cleanText, cleanAnswer, cleanNotes, cleanDifficulty, cleanTags, Instant.now());
        return require(id);
    }

    public void delete(long id) {
        require(id);
        questions.delete(id);
    }

    public void assignExternalId(long id, String externalId) {
        Question question = require(id);
        String clean = externalId == null ? "" : externalId.trim();
        if (clean.isEmpty()) {
            throw new ValidationException("Идентификатор вопроса для обмена не может быть пустым");
        }
        questions.setExternalId(question.id(), clean);
    }

    public void setLibraryPosition(long id, int position) {
        require(id);
        questions.setLibraryPosition(id, position);
    }

    public int countAll() {
        return questions.countAll();
    }

    public int availableIn(long topicId) {
        return questions.findByTopic(topicId).size();
    }

    private String requireText(String text) {
        String clean = text == null ? "" : text.trim();
        if (clean.isEmpty()) {
            throw new ValidationException("Текст вопроса не может быть пустым");
        }
        if (clean.length() > MAX_TEXT_LENGTH) {
            throw new ValidationException("Текст вопроса длиннее " + MAX_TEXT_LENGTH + " символов");
        }
        return clean;
    }

    private String clean(String value, int maxLength, String field) {
        String clean = value == null ? "" : value.trim();
        if (clean.length() > maxLength) {
            throw new ValidationException(field + " длиннее " + maxLength + " символов");
        }
        return clean;
    }

    private List<String> cleanTags(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        Set<String> unique = new HashSet<>();
        List<String> result = new ArrayList<>();
        for (String raw : tags) {
            if (raw == null) {
                continue;
            }
            for (String piece : raw.split(",")) {
                String tag = piece.trim();
                if (tag.isEmpty()) {
                    continue;
                }
                if (tag.length() > MAX_TAG_LENGTH) {
                    throw new ValidationException("Тег «" + tag + "» длиннее " + MAX_TAG_LENGTH + " символов");
                }
                if (result.size() >= MAX_TAGS) {
                    return List.copyOf(result);
                }
                if (unique.add(tag.toLowerCase(Locale.ROOT))) {
                    result.add(tag);
                }
            }
        }
        return List.copyOf(result);
    }

    private boolean matches(Question question, String term) {
        if (term.isEmpty()) {
            return true;
        }
        if (question.text().toLowerCase(Locale.ROOT).contains(term)
                || question.answer().toLowerCase(Locale.ROOT).contains(term)
                || question.notes().toLowerCase(Locale.ROOT).contains(term)) {
            return true;
        }
        return question.tags().stream().anyMatch(tag -> tag.toLowerCase(Locale.ROOT).contains(term));
    }
}
