package com.sobeseda.service;

import com.sobeseda.model.Topic;
import com.sobeseda.model.TopicListItem;
import com.sobeseda.repository.TopicRepository;

import java.text.Collator;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class TopicService {

    private static final int MAX_NAME_LENGTH = 120;
    private static final int MAX_DESCRIPTION_LENGTH = 2000;
    private static final Collator RUSSIAN = Collator.getInstance(Locale.of("ru", "RU"));

    private final TopicRepository topics;

    public TopicService(TopicRepository topics) {
        this.topics = topics;
    }

    public List<TopicListItem> library(String search) {
        String term = normalizeSearch(search);
        return topics.findAllWithStats().stream()
                .filter(topic -> matches(topic, term))
                .sorted(Comparator.comparing(TopicListItem::name, RUSSIAN::compare))
                .toList();
    }

    public TopicListItem requireListItem(long id) {
        return topics.findListItem(id)
                .orElseThrow(() -> new ValidationException("Тема не найдена"));
    }

    public Topic require(long id) {
        return topics.findById(id)
                .orElseThrow(() -> new ValidationException("Тема не найдена"));
    }

    public Topic create(String name, String description) {
        String cleanName = requireName(name);
        String cleanDescription = cleanDescription(description);
        if (topics.existsWithName(cleanName, null)) {
            throw new ValidationException("Тема с названием «" + cleanName + "» уже существует");
        }
        long id = topics.insert(cleanName, cleanDescription, Instant.now());
        return require(id);
    }

    public Topic update(long id, String name, String description) {
        Topic existing = require(id);
        String cleanName = requireName(name);
        String cleanDescription = cleanDescription(description);
        if (topics.existsWithName(cleanName, existing.id())) {
            throw new ValidationException("Тема с названием «" + cleanName + "» уже существует");
        }
        topics.update(id, cleanName, cleanDescription, Instant.now());
        return require(id);
    }

    public void delete(long id) {
        require(id);
        topics.delete(id);
    }

    private String requireName(String name) {
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty()) {
            throw new ValidationException("Название темы не может быть пустым");
        }
        if (clean.length() > MAX_NAME_LENGTH) {
            throw new ValidationException("Название темы длиннее " + MAX_NAME_LENGTH + " символов");
        }
        return clean;
    }

    private String cleanDescription(String description) {
        String clean = description == null ? "" : description.trim();
        if (clean.length() > MAX_DESCRIPTION_LENGTH) {
            throw new ValidationException("Описание длиннее " + MAX_DESCRIPTION_LENGTH + " символов");
        }
        return clean;
    }

    private boolean matches(TopicListItem topic, String term) {
        if (term.isEmpty()) {
            return true;
        }
        return topic.name().toLowerCase(Locale.ROOT).contains(term)
                || topic.description().toLowerCase(Locale.ROOT).contains(term);
    }

    private String normalizeSearch(String search) {
        return search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
    }
}
