package com.sobeseda;

import com.sobeseda.model.Topic;
import com.sobeseda.model.TopicListItem;
import com.sobeseda.service.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TopicServiceTest {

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
    void createsTopicWithTrimmedName() {
        Topic topic = fixtures.topics.create("  Java Core  ", "  Коллекции и generics  ");

        assertEquals("Java Core", topic.name());
        assertEquals("Коллекции и generics", topic.description());
        assertEquals(1, fixtures.topics.library("").size());
    }

    @Test
    void rejectsBlankName() {
        assertThrows(ValidationException.class, () -> fixtures.topics.create("   ", ""));
    }

    @Test
    void rejectsDuplicateNameIgnoringCase() {
        fixtures.topics.create("SQL", "");

        ValidationException error = assertThrows(ValidationException.class,
                () -> fixtures.topics.create("sql", ""));
        assertTrue(error.getMessage().contains("уже существует"));
    }

    @Test
    void allowsSameNameWhenEditingItself() {
        Topic topic = fixtures.topics.create("SQL", "");

        Topic updated = fixtures.topics.update(topic.id(), "SQL", "Запросы и индексы");

        assertEquals("Запросы и индексы", updated.description());
    }

    @Test
    void filtersByDescriptionAndSortsInRussian() {
        fixtures.topics.create("Ява", "основы языка");
        fixtures.topics.create("Алгоритмы", "сортировки и графы");
        fixtures.topics.create("SQL", "джойны");

        List<TopicListItem> all = fixtures.topics.library("");
        assertEquals(List.of("SQL", "Алгоритмы", "Ява"), all.stream().map(TopicListItem::name).toList());

        List<TopicListItem> filtered = fixtures.topics.library("ДЖОЙН");
        assertEquals(1, filtered.size());
        assertEquals("SQL", filtered.get(0).name());
    }

    @Test
    void reportsQuestionStatsForLibrary() {
        Topic topic = fixtures.topicWithQuestions("Java", 2);

        TopicListItem item = fixtures.topics.requireListItem(topic.id());
        assertEquals(2, item.questionCount());
        assertEquals(0, item.ratedCount());
    }

    @Test
    void deletesTopic() {
        Topic topic = fixtures.topics.create("Временная", "");

        fixtures.topics.delete(topic.id());

        assertTrue(fixtures.topics.library("").isEmpty());
        assertThrows(ValidationException.class, () -> fixtures.topics.require(topic.id()));
    }
}
