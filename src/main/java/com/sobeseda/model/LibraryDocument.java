package com.sobeseda.model;

import java.util.List;

public record LibraryDocument(
        int version,
        String topic,
        String description,
        List<LibraryQuestion> questions) {

    public LibraryDocument {
        questions = questions == null ? List.of() : List.copyOf(questions);
    }
}
