package com.sobeseda;

import com.sobeseda.model.Difficulty;
import com.sobeseda.model.Question;
import com.sobeseda.model.Topic;
import com.sobeseda.model.TopicListItem;
import com.sobeseda.service.LibraryService;
import com.sobeseda.service.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LibraryServiceTest {

    @TempDir
    Path directory;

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
    void exchangesLibraryBetweenInstalls() throws IOException {
        Topic topic = fixtures.topicWithQuestions("Java", 2);
        Path library = directory.resolve("library");

        LibraryService.ExportResult exported = fixtures.library.exportDirectory(library);
        assertEquals(1, exported.topics());
        assertEquals(2, exported.questions());
        assertEquals(1, exported.files().size());
        assertEquals("java.json", exported.files().get(0).getFileName().toString());

        try (Fixtures other = new Fixtures()) {
            LibraryService.ImportResult imported = other.library.importDirectory(library);

            assertEquals(1, imported.files());
            assertEquals(1, imported.topicsCreated());
            assertEquals(2, imported.added());
            assertEquals(0, imported.updated());
            assertEquals(0, imported.unchanged());

            assertEquals(1, other.topics.library("").size());
            assertEquals(2, other.questions.countAll());

            List<Question> questions = other.questions.list(other.topics.library("").get(0).id(), "", null);
            assertEquals(2, questions.size());
            assertTrue(questions.stream().allMatch(question -> question.externalId() != null));
            assertTrue(questions.stream().anyMatch(question -> question.text().equals("Java: вопрос 1")));
            assertTrue(questions.stream().anyMatch(question -> question.answer().equals("Эталонный ответ 1")));
        }

        assertEquals("Java", fixtures.topics.require(topic.id()).name());
    }

    @Test
    void updatesExistingQuestionByExternalId() throws IOException {
        fixtures.topicWithQuestions("Java", 2);
        Path library = directory.resolve("library");
        fixtures.library.exportDirectory(library);

        Path file = library.resolve("java.json");
        String json = Files.readString(file, StandardCharsets.UTF_8)
                .replace("Java: вопрос 1", "Java: вопрос 1 (уточнён)")
                .replace("Эталонный ответ 1", "Обновлённый эталонный ответ");
        Files.writeString(file, json, StandardCharsets.UTF_8);

        LibraryService.ImportResult result = fixtures.library.importDirectory(library);

        assertEquals(0, result.added());
        assertEquals(1, result.updated());
        assertEquals(1, result.unchanged());
        assertEquals(2, fixtures.questions.countAll());

        List<Question> questions = fixtures.questions.list(
                fixtures.topics.library("").get(0).id(), "", null);
        assertTrue(questions.stream().anyMatch(question ->
                question.text().equals("Java: вопрос 1 (уточнён)")
                        && question.answer().equals("Обновлённый эталонный ответ")));
    }

    @Test
    void keepsLocalQuestionsMissingFromFile() throws IOException {
        Topic topic = fixtures.topicWithQuestions("Java", 2);
        Path library = directory.resolve("library");
        fixtures.library.exportDirectory(library);

        fixtures.questions.create(topic.id(), "Только локальный вопрос", "Локальный ответ",
                "", Difficulty.SENIOR, List.of("локальный"));

        LibraryService.ImportResult result = fixtures.library.importDirectory(library);

        assertEquals(0, result.added());
        assertEquals(3, fixtures.questions.countAll());
        assertTrue(fixtures.questions.list(topic.id(), "локальный", null).stream()
                .anyMatch(question -> question.text().equals("Только локальный вопрос")));
    }

    @Test
    void adoptsManuallyCreatedQuestionByText() throws IOException {
        Topic topic = fixtures.topics.create("Java", "Описание темы");
        fixtures.questions.create(topic.id(), "Что такое JIT?", "Компилятор в рантайме",
                "", Difficulty.MIDDLE, List.of());
        writeFile("java.json", """
                {
                  "version": 1,
                  "topic": "Java",
                  "description": "Описание темы",
                  "questions": [
                    {
                      "id": "jit",
                      "difficulty": "MIDDLE",
                      "tags": [],
                      "text": "Что такое JIT?",
                      "answer": "Компилятор в рантайме",
                      "notes": ""
                    }
                  ]
                }
                """);

        LibraryService.ImportResult result = fixtures.library.importDirectory(directory);

        assertEquals(0, result.added());
        assertEquals(1, fixtures.questions.countAll());
        assertEquals("jit", fixtures.questions.list(topic.id(), "", null).get(0).externalId());
    }

    @Test
    void createsTopicFromFileWithDescription() throws IOException {
        writeFile("sql.json", """
                {
                  "version": 1,
                  "topic": "SQL",
                  "description": "Запросы и индексы",
                  "questions": [
                    {
                      "id": "index-basics",
                      "difficulty": "JUNIOR",
                      "tags": ["индексы", "оптимизация"],
                      "text": "Зачем нужен индекс?",
                      "answer": "Ускоряет поиск строк по ключу",
                      "notes": "Приём: спросить про цену индексов на запись"
                    }
                  ]
                }
                """);

        LibraryService.ImportResult result = fixtures.library.importDirectory(directory);

        assertEquals(1, result.topicsCreated());
        assertEquals(1, result.added());
        Topic topic = fixtures.topics.require(fixtures.topics.library("").get(0).id());
        assertEquals("Запросы и индексы", topic.description());

        Question question = fixtures.questions.list(topic.id(), "", null).get(0);
        assertEquals(Difficulty.JUNIOR, question.difficulty());
        assertEquals(List.of("индексы", "оптимизация"), question.tags());
        assertEquals("Ускоряет поиск строк по ключу", question.answer());
        assertEquals("Приём: спросить про цену индексов на запись", question.notes());
        assertEquals("index-basics", question.externalId());
    }

    @Test
    void rejectsQuestionWithoutId() throws IOException {
        writeFile("java.json", """
                {
                  "topic": "Java",
                  "questions": [
                    { "text": "Вопрос без id", "answer": "Ответ" }
                  ]
                }
                """);

        ValidationException error = assertThrows(ValidationException.class,
                () -> fixtures.library.importDirectory(directory));
        assertTrue(error.getMessage().contains("без id"));
        assertEquals(0, fixtures.questions.countAll());
    }

    @Test
    void rejectsDuplicateIdInsideFile() throws IOException {
        writeFile("java.json", """
                {
                  "topic": "Java",
                  "questions": [
                    { "id": "same", "text": "Первый", "answer": "Ответ" },
                    { "id": "same", "text": "Второй", "answer": "Ответ" }
                  ]
                }
                """);

        ValidationException error = assertThrows(ValidationException.class,
                () -> fixtures.library.importDirectory(directory));
        assertTrue(error.getMessage().contains("повторяется id"));
    }

    @Test
    void rejectsUnknownDifficulty() throws IOException {
        writeFile("java.json", """
                {
                  "topic": "Java",
                  "questions": [
                    { "id": "q1", "difficulty": "EXPERT", "text": "Вопрос", "answer": "Ответ" }
                  ]
                }
                """);

        ValidationException error = assertThrows(ValidationException.class,
                () -> fixtures.library.importDirectory(directory));
        assertTrue(error.getMessage().contains("EXPERT"));
    }

    @Test
    void rejectsBrokenJsonAndMissingDirectory() throws IOException {
        writeFile("broken.json", "{ \"topic\": \"Java\", \"questions\": [ ");
        ValidationException broken = assertThrows(ValidationException.class,
                () -> fixtures.library.importDirectory(directory));
        assertTrue(broken.getMessage().contains("broken.json"));

        Path missing = directory.resolve("нет такой папки");
        assertThrows(ValidationException.class, () -> fixtures.library.importDirectory(missing));
    }

    @Test
    void preservesJsonQuestionOrderOnImportAndExport() throws IOException {
        writeFile("java.json", """
                {
                  "version": 1,
                  "topic": "Java",
                  "questions": [
                    { "id": "q-third-id", "text": "Первый по порядку", "answer": "Ответ 1" },
                    { "id": "q-first-id", "text": "Второй по порядку", "answer": "Ответ 2" },
                    { "id": "q-second-id", "text": "Третий по порядку", "answer": "Ответ 3" }
                  ]
                }
                """);

        fixtures.library.importDirectory(directory);
        TopicListItem topic = fixtures.topics.library("").get(0);

        assertEquals(List.of("Первый по порядку", "Второй по порядку", "Третий по порядку"),
                fixtures.questions.listInLibraryOrder(topic.id()).stream()
                        .map(Question::text)
                        .toList());

        Path exported = directory.resolve("export");
        fixtures.library.exportDirectory(exported);
        String json = Files.readString(exported.resolve("java.json"), StandardCharsets.UTF_8);
        assertTrue(json.indexOf("Первый по порядку") < json.indexOf("Второй по порядку"));
        assertTrue(json.indexOf("Второй по порядку") < json.indexOf("Третий по порядку"));
    }

    @Test
    void keepsSlugsStableAcrossRepeatedExports() throws IOException {
        fixtures.topicWithQuestions("Java Core", 1);
        Path library = directory.resolve("library");

        fixtures.library.exportDirectory(library);
        String first = Files.readString(library.resolve("java-core.json"), StandardCharsets.UTF_8);
        fixtures.library.exportDirectory(library);
        String second = Files.readString(library.resolve("java-core.json"), StandardCharsets.UTF_8);

        assertEquals(first, second);
        assertTrue(first.contains("\"id\" : \"java-core-вопрос-1\""));
    }

    @Test
    void refusesDirectoryWithoutJsonFiles() {
        assertThrows(ValidationException.class, () -> fixtures.library.importDirectory(directory));
    }

    @Test
    void keepsLibraryUntouchedWhenAnyFileFails() throws IOException {
        writeFile("a-valid.json", """
                {
                  "version": 1,
                  "topic": "Java",
                  "questions": [
                    { "id": "jvm", "text": "Что такое JVM?", "answer": "Виртуальная машина" }
                  ]
                }
                """);
        writeFile("b-broken.json", "{ \"topic\": \"SQL\", \"questions\": [ ");

        ValidationException error = assertThrows(ValidationException.class,
                () -> fixtures.library.importDirectory(directory));

        assertTrue(error.getMessage().contains("b-broken.json"));
        assertTrue(fixtures.topics.library("").isEmpty());
        assertEquals(0, fixtures.questions.countAll());
    }

    @Test
    void disambiguatesIdenticalSlugs() throws IOException {
        Topic topic = fixtures.topics.create("JVM", "");
        fixtures.questions.create(topic.id(), "JVM?", "Ответ", "", Difficulty.MIDDLE, List.of());
        fixtures.questions.create(topic.id(), "JVM!", "Ответ", "", Difficulty.MIDDLE, List.of());
        Path library = directory.resolve("library");

        fixtures.library.exportDirectory(library);

        String json = Files.readString(library.resolve("jvm.json"), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"id\" : \"jvm\""));
        assertTrue(json.contains("\"id\" : \"jvm-2\""));
    }

    private void writeFile(String name, String json) throws IOException {
        Path file = directory.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, json, StandardCharsets.UTF_8);
    }
}
