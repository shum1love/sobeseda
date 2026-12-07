package com.sobeseda.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sobeseda.db.Database;
import com.sobeseda.model.Difficulty;
import com.sobeseda.model.LibraryDocument;
import com.sobeseda.model.LibraryQuestion;
import com.sobeseda.model.Question;
import com.sobeseda.model.Topic;
import com.sobeseda.model.TopicListItem;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Обмен библиотекой вопросов через файлы в репозитории.
 *
 * <p>Файл — источник правды для общих вопросов: импорт обновляет найденные по
 * стабильному {@code id} вопросы, добавляет новые и никогда не удаляет локальные.
 * История собеседований в файлы не попадает.
 */
public final class LibraryService {

    public static final int FORMAT_VERSION = 1;
    private static final String EXTENSION = ".json";

    private final Database database;
    private final TopicService topics;
    private final QuestionService questions;
    private final ObjectMapper mapper = new ObjectMapper();

    public LibraryService(Database database, TopicService topics, QuestionService questions) {
        this.database = database;
        this.topics = topics;
        this.questions = questions;
    }

    public record ImportResult(int files, int topicsCreated, int added, int updated, int unchanged) {

        public int touched() {
            return added + updated;
        }
    }

    public record ExportResult(int topics, int questions, List<Path> files) {
    }

    public static Path defaultDirectory() {
        return Path.of(System.getProperty("user.dir", ".")).resolve("library").toAbsolutePath();
    }

    /**
     * Импорт целиком в одной транзакции: ошибка в любом файле оставляет библиотеку в исходном
     * состоянии, поэтому повторный импорт после исправления файла начинается с чистого листа.
     */
    public ImportResult importDirectory(Path directory) {
        List<Path> files = jsonFiles(directory);
        return database.inTransaction(() -> {
            ImportCounters counters = new ImportCounters();
            for (Path file : files) {
                importFile(file, counters);
            }
            return new ImportResult(files.size(), counters.topicsCreated, counters.added, counters.updated,
                    counters.unchanged);
        });
    }

    public ExportResult exportDirectory(Path directory) {
        createDirectory(directory);
        List<TopicListItem> all = topics.library("");
        List<Path> written = new ArrayList<>();
        Set<String> usedFileNames = new HashSet<>();
        int questionCount = 0;

        for (TopicListItem topic : all) {
            Set<String> usedIds = new HashSet<>();
            List<LibraryQuestion> items = new ArrayList<>();
            for (Question question : questions.listInLibraryOrder(topic.id())) {
                String id = question.externalId();
                if (id == null || id.isBlank()) {
                    id = Slugs.unique(Slugs.of(question.text()), usedIds);
                    questions.assignExternalId(question.id(), id);
                }
                usedIds.add(id);
                items.add(new LibraryQuestion(id, question.difficulty().name(), question.tags(),
                        question.text(), question.answer(), question.notes()));
            }
            questionCount += items.size();

            String fileName = Slugs.unique(Slugs.of(topic.name()), usedFileNames);
            usedFileNames.add(fileName);
            Path file = directory.resolve(fileName + EXTENSION);
            write(file, new LibraryDocument(FORMAT_VERSION, topic.name(), topic.description(), items));
            written.add(file);
        }

        return new ExportResult(all.size(), questionCount, written);
    }

    private void importFile(Path file, ImportCounters counters) {
        LibraryDocument document = read(file);
        String topicName = requireTopicName(document, file);
        Topic topic = resolveTopic(topicName, trimToEmpty(document.description()), counters);

        Map<String, Question> byExternalId = new HashMap<>();
        Map<String, Question> byText = new HashMap<>();
        for (Question question : questions.list(topic.id(), "", null)) {
            if (question.externalId() != null && !question.externalId().isBlank()) {
                byExternalId.put(question.externalId(), question);
            }
            byText.putIfAbsent(normalizeText(question.text()), question);
        }

        Set<String> seenIds = new HashSet<>();
        int position = 0;
        for (LibraryQuestion incoming : document.questions()) {
            String id = trimToEmpty(incoming.id());
            String text = trimToEmpty(incoming.text());
            if (id.isEmpty()) {
                throw new ValidationException("В файле " + fileName(file) + " у вопроса без id: «"
                        + preview(text) + "». Укажите id — по нему вопросы сливаются между машинами");
            }
            if (!seenIds.add(id)) {
                throw new ValidationException("В файле " + fileName(file)
                        + " повторяется id «" + id + "»");
            }
            if (text.isEmpty()) {
                throw new ValidationException("В файле " + fileName(file)
                        + " пустой текст вопроса с id «" + id + "»");
            }
            String answer = trimToEmpty(incoming.answer());
            String notes = trimToEmpty(incoming.notes());
            Difficulty difficulty = parseDifficulty(incoming.difficulty(), file, id);
            List<String> tags = incoming.tags();

            Question existing = byExternalId.get(id);
            if (existing != null) {
                if (differs(existing, text, answer, notes, difficulty, tags)) {
                    questions.update(existing.id(), text, answer, notes, difficulty, tags);
                    counters.updated++;
                } else {
                    counters.unchanged++;
                }
                questions.setLibraryPosition(existing.id(), position++);
                continue;
            }

            Question adopted = byText.get(normalizeText(text));
            if (adopted != null && (adopted.externalId() == null || adopted.externalId().isBlank())) {
                questions.assignExternalId(adopted.id(), id);
                if (differs(adopted, text, answer, notes, difficulty, tags)) {
                    questions.update(adopted.id(), text, answer, notes, difficulty, tags);
                }
                byText.remove(normalizeText(text));
                counters.updated++;
                questions.setLibraryPosition(adopted.id(), position++);
                continue;
            }

            Question created = questions.create(topic.id(), id, text, answer, notes, difficulty, tags);
            questions.setLibraryPosition(created.id(), position++);
            counters.added++;
        }
    }

    private Topic resolveTopic(String name, String description, ImportCounters counters) {
        TopicListItem known = findTopic(name);
        if (known == null) {
            counters.topicsCreated++;
            return topics.create(name, description);
        }
        Topic topic = topics.require(known.id());
        if (!description.isEmpty() && !description.equals(topic.description())) {
            return topics.update(topic.id(), topic.name(), description);
        }
        return topic;
    }

    private List<Path> jsonFiles(Path directory) {
        if (directory == null || !Files.isDirectory(directory)) {
            throw new ValidationException("Папка библиотеки не найдена: " + directory);
        }
        try (Stream<Path> stream = Files.list(directory)) {
            List<Path> files = stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(EXTENSION))
                    .sorted()
                    .toList();
            if (files.isEmpty()) {
                throw new ValidationException("В папке " + directory + " нет файлов " + EXTENSION);
            }
            return files;
        } catch (IOException e) {
            throw new ValidationException("Не удалось прочитать папку " + directory + ": " + e.getMessage());
        }
    }

    private LibraryDocument read(Path file) {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            LibraryDocument document = mapper.readValue(reader, LibraryDocument.class);
            if (document.version() > FORMAT_VERSION) {
                throw new ValidationException("Файл " + fileName(file) + " формата версии " + document.version()
                        + ", приложение поддерживает версию " + FORMAT_VERSION);
            }
            return document;
        } catch (JsonProcessingException e) {
            throw new ValidationException("Не удалось разобрать " + fileName(file) + ": " + e.getOriginalMessage());
        } catch (IOException e) {
            throw new ValidationException("Не удалось прочитать " + fileName(file) + ": " + e.getMessage());
        }
    }

    private void write(Path file, LibraryDocument document) {
        try {
            String json = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(document) + "\n";
            Files.writeString(file, json, StandardCharsets.UTF_8);
        } catch (JsonProcessingException e) {
            throw new ValidationException("Не удалось собрать " + fileName(file) + ": " + e.getMessage());
        } catch (IOException e) {
            throw new ValidationException("Не удалось записать " + fileName(file) + ": " + e.getMessage());
        }
    }

    private void createDirectory(Path directory) {
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new ValidationException("Не удалось создать папку " + directory + ": " + e.getMessage());
        }
    }

    private TopicListItem findTopic(String name) {
        return topics.library("").stream()
                .filter(item -> item.name().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    private String requireTopicName(LibraryDocument document, Path file) {
        String name = trimToEmpty(document.topic());
        if (name.isEmpty()) {
            throw new ValidationException("В файле " + fileName(file) + " не указано название темы (поле topic)");
        }
        return name;
    }

    private Difficulty parseDifficulty(String value, Path file, String id) {
        String clean = trimToEmpty(value).toUpperCase(Locale.ROOT);
        if (clean.isEmpty()) {
            return Difficulty.MIDDLE;
        }
        try {
            return Difficulty.valueOf(clean);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("В файле " + fileName(file) + " у вопроса «" + id
                    + "» неизвестная сложность «" + value + "»: ожидается JUNIOR, MIDDLE или SENIOR");
        }
    }

    private boolean differs(Question question, String text, String answer, String notes,
                            Difficulty difficulty, List<String> tags) {
        return !question.text().equals(text)
                || !question.answer().equals(answer)
                || !question.notes().equals(notes)
                || question.difficulty() != difficulty
                || !question.tags().equals(tags);
    }

    private String normalizeText(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private String preview(String text) {
        String clean = trimToEmpty(text);
        return clean.length() <= 60 ? clean : clean.substring(0, 60) + "…";
    }

    private String fileName(Path file) {
        return file.getFileName().toString();
    }

    private static final class ImportCounters {

        private int topicsCreated;
        private int added;
        private int updated;
        private int unchanged;
    }
}
