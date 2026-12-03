package com.sobeseda.ui.dialog;

import com.sobeseda.AppContext;
import com.sobeseda.db.DataAccessException;
import com.sobeseda.model.Topic;
import com.sobeseda.service.ValidationException;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.concurrent.atomic.AtomicReference;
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
        Dialog<ButtonType> dialog = new Dialog<>();

        TextField name = new TextField(existing == null ? "" : existing.name());
        name.setPromptText("Например: Java Core");
        TextArea description = new TextArea(existing == null ? "" : existing.description());
        description.setPromptText("О чём эта тема и что важно проверить");
        description.setWrapText(true);
        description.setPrefRowCount(4);

        Label error = Dialogs.inlineError();

        VBox content = new VBox(14,
                Dialogs.field("Название", name),
                Dialogs.field("Описание", description),
                error);
        content.setPrefWidth(470);

        Dialogs.prepare(dialog, owner, "Тема",
                existing == null ? "Новая тема" : "Редактирование темы", content);

        ButtonType saveType = new ButtonType(existing == null ? "Создать" : "Сохранить",
                ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(saveType, ButtonType.CANCEL);
        Dialogs.styleButtons(dialog, saveType);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Отмена");

        AtomicReference<Topic> saved = new AtomicReference<>();
        Button ok = (Button) dialog.getDialogPane().lookupButton(saveType);
        ok.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                Topic result = existing == null
                        ? context.topics().create(name.getText(), description.getText())
                        : context.topics().update(existing.id(), name.getText(), description.getText());
                saved.set(result);
                Dialogs.inlineError(error, null);
            } catch (ValidationException | DataAccessException e) {
                event.consume();
                Dialogs.inlineError(error, e.getMessage());
            }
        });

        Dialogs.focusLater(name);
        dialog.showAndWait().filter(saveType::equals)
                .ifPresent(type -> onSaved.accept(saved.get()));
    }
}
