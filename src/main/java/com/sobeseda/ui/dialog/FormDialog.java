package com.sobeseda.ui.dialog;

import com.sobeseda.db.DataAccessException;
import com.sobeseda.service.ValidationException;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Каркас диалога-формы: кнопка сохранения, кнопка отмены, встроенное сообщение об ошибке
 * и закрытие только после успешного действия.
 */
public final class FormDialog {

    private FormDialog() {
    }

    public static <T> void open(Window owner, String title, String header, VBox content,
                                String saveLabel, Node focus, Function<ActionEvent, T> action,
                                Consumer<T> onSaved) {
        open(owner, title, header, content, saveLabel, focus, false, action, onSaved);
    }

    /**
     * @param saveDisabled начальное состояние кнопки сохранения, если форма заведомо неприменима
     * @param action       действие по нажатию; если оно погасило событие, диалог остаётся открытым
     */
    public static <T> void open(Window owner, String title, String header, VBox content,
                                String saveLabel, Node focus, boolean saveDisabled,
                                Function<ActionEvent, T> action, Consumer<T> onSaved) {
        Label error = Dialogs.inlineError();
        content.getChildren().add(error);

        Dialog<ButtonType> dialog = new Dialog<>();
        Dialogs.prepare(dialog, owner, title, header, content);

        ButtonType saveType = new ButtonType(saveLabel, ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(saveType, ButtonType.CANCEL);
        Dialogs.styleButtons(dialog, saveType);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Отмена");

        AtomicReference<T> saved = new AtomicReference<>();
        Button save = (Button) dialog.getDialogPane().lookupButton(saveType);
        save.setDisable(saveDisabled);
        save.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                T value = action.apply(event);
                if (event.isConsumed()) {
                    return;
                }
                saved.set(value);
                Dialogs.inlineError(error, null);
            } catch (ValidationException | DataAccessException e) {
                event.consume();
                Dialogs.inlineError(error, e.getMessage());
            }
        });

        Dialogs.focusLater(focus);
        dialog.showAndWait().filter(saveType::equals)
                .ifPresent(type -> onSaved.accept(saved.get()));
    }
}
