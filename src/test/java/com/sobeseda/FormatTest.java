package com.sobeseda;

import com.sobeseda.ui.Format;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormatTest {

    @Test
    void declinesRussianNouns() {
        assertEquals("1 вопрос", Format.questions(1));
        assertEquals("2 вопроса", Format.questions(2));
        assertEquals("4 вопроса", Format.questions(4));
        assertEquals("5 вопросов", Format.questions(5));
        assertEquals("11 вопросов", Format.questions(11));
        assertEquals("21 вопрос", Format.questions(21));
        assertEquals("1 тема", Format.topics(1));
        assertEquals("3 темы", Format.topics(3));
        assertEquals("0 собеседований", Format.interviews(0));
        assertEquals("2 собеседования", Format.interviews(2));
    }

    @Test
    void formatsPercentages() {
        assertEquals("—", Format.percent(0, 0));
        assertEquals("0%", Format.percent(0));
        assertEquals("100%", Format.percent(4, 4));
        assertEquals("33%", Format.percent(1, 3));
        assertEquals("67%", Format.percent(2, 3));
    }

    @Test
    void truncatesLongText() {
        assertEquals("abc…", Format.truncate("abcdef", 4));
        assertEquals("a b", Format.truncate("  a   b  ", 10));
        assertEquals("", Format.truncate(null, 5));
        assertEquals("короткий", Format.truncate("короткий", 20));
    }
}
