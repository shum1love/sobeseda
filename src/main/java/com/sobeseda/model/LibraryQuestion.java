package com.sobeseda.model;

import java.util.List;

/**
 * Вопрос в файле библиотеки: идентификатор {@code id} — стабильный ключ слияния,
 * он не зависит от идентификаторов SQLite и не должен меняться при правках.
 */
public record LibraryQuestion(
        String id,
        String difficulty,
        List<String> tags,
        String text,
        String answer,
        String notes) {

    public LibraryQuestion {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
