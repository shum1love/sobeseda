package com.sobeseda.ui.dialog;

import com.sobeseda.AppContext;
import com.sobeseda.model.Topic;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.function.Consumer;

public final class TopicDialog {

    private TopicDialog() {
    }

    public static void create(Window owner, AppContext context, Consumer<Topic> onSaved) {
        show(owner, context, null, onSaved);
    }

    public static void edit(Window owner, AppContext context, long topicId, Consumer<Topic> onSaved) {
        Topic existing = context.topics().require(topicId);
        show(owner, context, existing, onSaved);
    }

    private static void show(Window owner, AppContext context, Topic existing, Consumer<Topic> onSaved) {
        TextField name = new TextField(existing == null ? "" : existing.name());
        name.setPromptText("Например: Java Core");
        TextArea description = new TextArea(existing == null ? "" : existing.description());
        description.setPromptText("О чём эта тема и что важно проверить");
        description.setWrapText(true);
        description.setPrefRowCount(4);

        VBox content = new VBox(14,
                Dialogs.field("Название", name),
                Dialogs.field("Описание", description));
        content.setPrefWidth(470);

        FormDialog.open(owner, "Тема",
                existing == null ? "Новая тема" : "Редактирование темы",
                content, existing == null ? "Создать" : "Сохранить", name,
                event -> existing == null
                        ? context.topics().create(name.getText(), description.getText())
                        : context.topics().update(existing.id(), name.getText(), description.getText()),
                onSaved);
    }
}
