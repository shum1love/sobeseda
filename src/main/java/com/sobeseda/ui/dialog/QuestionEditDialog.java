package com.sobeseda.ui.dialog;

import com.sobeseda.AppContext;
import com.sobeseda.model.Difficulty;
import com.sobeseda.model.Question;
import com.sobeseda.ui.Format;
import javafx.collections.FXCollections;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.util.Arrays;
import java.util.List;

public final class QuestionEditDialog {

    private QuestionEditDialog() {
    }

    public static void create(Window owner, AppContext context, long topicId, Runnable onSaved) {
        show(owner, context, topicId, null, onSaved);
    }

    public static void edit(Window owner, AppContext context, long questionId, Runnable onSaved) {
        Question existing = context.questions().require(questionId);
        show(owner, context, existing.topicId(), existing, onSaved);
    }

    private static void show(Window owner, AppContext context, long topicId, Question existing, Runnable onSaved) {
        TextArea text = new TextArea(existing == null ? "" : existing.text());
        text.setPromptText("Сформулируйте вопрос так, как зададите его кандидату");
        text.setWrapText(true);
        text.setPrefRowCount(3);

        TextArea answer = new TextArea(existing == null ? "" : existing.answer());
        answer.setPromptText("Эталонный ответ, на который ориентируется интервьюер");
        answer.setWrapText(true);
        answer.setPrefRowCount(6);

        TextArea notes = new TextArea(existing == null ? "" : existing.notes());
        notes.setPromptText("На что обратить внимание, какие уточнения задать");
        notes.setWrapText(true);
        notes.setPrefRowCount(3);

        ComboBox<Difficulty> difficulty = new ComboBox<>(FXCollections.observableArrayList(Difficulty.values()));
        difficulty.setConverter(new StringConverter<>() {
            @Override
            public String toString(Difficulty value) {
                return value == null ? "" : value.label();
            }

            @Override
            public Difficulty fromString(String value) {
                return Difficulty.MIDDLE;
            }
        });
        difficulty.setValue(existing == null ? Difficulty.MIDDLE : existing.difficulty());
        difficulty.setMaxWidth(Double.MAX_VALUE);

        TextField tags = new TextField(existing == null ? "" : String.join(", ", existing.tags()));
        tags.setPromptText("Например: коллекции, generics, stream");

        VBox content = new VBox(14,
                Dialogs.field("Текст вопроса", text),
                Dialogs.field("Рекомендуемый ответ", answer),
                Dialogs.field("Пояснение для интервьюера", notes),
                Dialogs.field("Сложность", difficulty),
                Dialogs.field("Теги (через запятую)", tags));
        content.setPrefWidth(620);

        FormDialog.open(owner, "Вопрос",
                existing == null ? "Новый вопрос" : Format.truncate(existing.text(), 70),
                content, existing == null ? "Добавить" : "Сохранить", text,
                event -> {
                    if (existing == null) {
                        return context.questions().create(topicId, text.getText(), answer.getText(),
                                notes.getText(), difficulty.getValue(), parseTags(tags.getText()));
                    }
                    return context.questions().update(existing.id(), text.getText(), answer.getText(),
                            notes.getText(), difficulty.getValue(), parseTags(tags.getText()));
                },
                question -> onSaved.run());
    }

    private static List<String> parseTags(String raw) {
        if (raw == null) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .toList();
    }
}
