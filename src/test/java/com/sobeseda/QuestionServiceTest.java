package com.sobeseda;

import com.sobeseda.model.Difficulty;
import com.sobeseda.model.Question;
import com.sobeseda.model.Topic;
import com.sobeseda.service.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionServiceTest {

    private Fixtures fixtures;
    private Topic topic;

    @BeforeEach
    void setUp() {
        fixtures = new Fixtures();
        topic = fixtures.topics.create("Java", "");
    }

    @AfterEach
    void tearDown() {
        fixtures.close();
    }

    @Test
    void createsQuestionWithTagsAndDifficulty() {
        Question question = fixtures.questions.create(topic.id(), "  Что такое JVM?  ", "Виртуальная машина",
                "Спросить про байткод", Difficulty.SENIOR, List.of(" JVM ", "jvm", "байткод"));

        assertEquals("Что такое JVM?", question.text());
        assertEquals(Difficulty.SENIOR, question.difficulty());
        assertEquals(List.of("JVM", "байткод"), question.tags());
        assertEquals(1, fixtures.questions.countAll());
    }

    @Test
    void rejectsBlankText() {
        assertThrows(ValidationException.class,
                () -> fixtures.questions.create(topic.id(), "   ", "", "", Difficulty.JUNIOR, List.of()));
    }

    @Test
    void rejectsDuplicateTextInsideTopic() {
        fixtures.questions.create(topic.id(), "Что такое JVM?", "", "", Difficulty.MIDDLE, List.of());

        ValidationException error = assertThrows(ValidationException.class,
                () -> fixtures.questions.create(topic.id(), "что такое jvm?", "", "", Difficulty.MIDDLE, List.of()));
        assertTrue(error.getMessage().contains("уже есть"));
    }

    @Test
    void allowsSameTextInAnotherTopic() {
        Topic other = fixtures.topics.create("Kotlin", "");

        fixtures.questions.create(topic.id(), "Что такое JVM?", "", "", Difficulty.MIDDLE, List.of());
        Question second = fixtures.questions.create(other.id(), "Что такое JVM?", "", "", Difficulty.MIDDLE,
                List.of());

        assertEquals(other.id(), second.topicId());
    }

    @Test
    void rejectsTooLongTag() {
        String tag = "x".repeat(41);

        assertThrows(ValidationException.class,
                () -> fixtures.questions.create(topic.id(), "Вопрос", "", "", Difficulty.MIDDLE, List.of(tag)));
    }

    @Test
    void splitsCommaSeparatedTagValue() {
        Question question = fixtures.questions.create(topic.id(), "Вопрос", "", "", Difficulty.MIDDLE,
                List.of("коллекции, generics"));

        assertEquals(List.of("коллекции", "generics"), question.tags());
    }

    @Test
    void filtersByDifficultyAndSearchFields() {
        fixtures.questions.create(topic.id(), "Что такое HashMap?", "Хеш-таблица", "Коллизии",
                Difficulty.JUNIOR, List.of("коллекции"));
        fixtures.questions.create(topic.id(), "Что такое happens-before?", "Модель памяти", "JMM",
                Difficulty.SENIOR, List.of("многопоточность"));

        assertEquals(2, fixtures.questions.list(topic.id(), null, null).size());
        assertEquals(1, fixtures.questions.list(topic.id(), null, Difficulty.SENIOR).size());
        assertEquals("Что такое HashMap?", fixtures.questions.list(topic.id(), "коллизии", null).get(0).text());
        assertEquals("Что такое happens-before?", fixtures.questions.list(topic.id(), "многопоточность", null)
                .get(0).text());
        assertTrue(fixtures.questions.list(topic.id(), "несуществующий", null).isEmpty());
    }

    @Test
    void ordersByDifficulty() {
        fixtures.questions.create(topic.id(), "Senior вопрос", "", "", Difficulty.SENIOR, List.of());
        fixtures.questions.create(topic.id(), "Junior вопрос", "", "", Difficulty.JUNIOR, List.of());
        fixtures.questions.create(topic.id(), "Middle вопрос", "", "", Difficulty.MIDDLE, List.of());

        List<Difficulty> order = fixtures.questions.list(topic.id(), null, null).stream()
                .map(Question::difficulty).toList();
        assertEquals(List.of(Difficulty.JUNIOR, Difficulty.MIDDLE, Difficulty.SENIOR), order);
    }

    @Test
    void updatesAndDeletesQuestion() {
        Question question = fixtures.questions.create(topic.id(), "Вопрос", "Ответ", "", Difficulty.JUNIOR,
                List.of("тег"));

        Question updated = fixtures.questions.update(question.id(), "Новый вопрос", "Новый ответ", "Заметка",
                Difficulty.SENIOR, List.of("другой"));

        assertEquals("Новый вопрос", updated.text());
        assertEquals(Difficulty.SENIOR, updated.difficulty());
        assertEquals(List.of("другой"), updated.tags());

        fixtures.questions.delete(question.id());
        assertEquals(0, fixtures.questions.countAll());
        assertThrows(ValidationException.class, () -> fixtures.questions.require(question.id()));
    }
}
