package com.sobeseda.ui.dialog;

import com.sobeseda.AppContext;
import com.sobeseda.model.Question;
import com.sobeseda.ui.Format;
import com.sobeseda.ui.Ui;
import com.sobeseda.util.Times;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Optional;

public final class QuestionViewDialog {

    private QuestionViewDialog() {
    }

    public static void open(Window owner, AppContext context, long questionId, Runnable onChanged) {
        boolean repeat = true;
        while (repeat) {
            repeat = false;
            Question question = context.questions().require(questionId);

            Dialog<ButtonType> dialog = new Dialog<>();
            ButtonType deleteType = new ButtonType("Удалить", ButtonBar.ButtonData.LEFT);
            ButtonType closeType = new ButtonType("Закрыть", ButtonBar.ButtonData.CANCEL_CLOSE);
            ButtonType editType = new ButtonType("Редактировать", ButtonBar.ButtonData.OK_DONE);

            HBox chips = new HBox(6, Ui.chip(question.difficulty().label(),
                    "chip-" + question.difficulty().cssModifier()));
            for (String tag : question.tags()) {
                chips.getChildren().add(Ui.chip(tag));
            }

            Label text = Ui.wrap(question.text(), "question-text");
            text.setMaxWidth(600);

            VBox answerBox = new VBox(8,
                    Ui.text("Рекомендуемый ответ", "small", "muted"),
                    Ui.wrap(question.answer().isBlank() ? "Ответ не заполнен" : question.answer()));
            answerBox.getStyleClass().add("answer-box");
            answerBox.setMaxWidth(600);

            VBox body = new VBox(14, chips, text, answerBox);
            body.setPrefWidth(620);
            if (!question.notes().isBlank()) {
                body.getChildren().add(new VBox(6,
                        Ui.text("Пояснение для интервьюера", "small", "muted"),
                        Ui.wrap(question.notes())));
            }
            body.getChildren().add(Ui.text("Изменён: " + Times.dateTime(question.updatedAt()), "small", "muted"));

            ScrollPane scroll = Ui.scroll(body);
            scroll.setPrefViewportHeight(440);

            Dialogs.prepare(dialog, owner, "Вопрос", Format.truncate(question.text(), 70), scroll);
            dialog.getDialogPane().setPrefWidth(680);
            dialog.getDialogPane().getButtonTypes().setAll(deleteType, closeType, editType);
            Dialogs.styleButtons(dialog, editType);
            Button deleteButton = (Button) dialog.getDialogPane().lookupButton(deleteType);
            deleteButton.getStyleClass().add("btn-danger");

            Optional<ButtonType> result = dialog.showAndWait();
            if (result.isEmpty() || result.get() == closeType) {
                return;
            }
            if (result.get() == deleteType) {
                boolean confirmed = Dialogs.confirm(owner, "Удалить вопрос?",
                        "Вопрос исчезнет из темы. В уже проведённых собеседованиях он останется в истории.",
                        "Удалить");
                if (confirmed) {
                    context.questions().delete(questionId);
                    onChanged.run();
                }
                return;
            }
            QuestionEditDialog.edit(owner, context, questionId, onChanged);
            repeat = true;
        }
    }
}
