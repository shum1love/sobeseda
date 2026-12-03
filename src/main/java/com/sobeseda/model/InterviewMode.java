package com.sobeseda.model;

/**
 * Кто проходит собеседование: интервьюер задаёт вопросы кандидату или пользователь проверяет себя.
 * От режима зависит только показ эталонного ответа — данные и отчёт одинаковые.
 */
public enum InterviewMode {

    REVIEWER("Я спрашиваю", "Ответы видны сразу"),
    SELF("Проверяю себя", "Ответы скрыты до нажатия");

    private final String label;
    private final String hint;

    InterviewMode(String label, String hint) {
        this.label = label;
        this.hint = hint;
    }

    public String label() {
        return label;
    }

    public String hint() {
        return hint;
    }

    public boolean showsAnswerImmediately() {
        return this == REVIEWER;
    }

    public static InterviewMode fromDb(String value) {
        return value == null ? REVIEWER : valueOf(value);
    }
}
