package com.sobeseda.ui.dialog;

import com.sobeseda.AppContext;
import com.sobeseda.db.DataAccessException;
import com.sobeseda.model.InterviewMode;
import com.sobeseda.model.InterviewSession;
import com.sobeseda.model.Topic;
import com.sobeseda.service.ValidationException;
import com.sobeseda.ui.Ui;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.List;
import java.util.function.LongConsumer;

public final class StartInterviewDialog {

    private StartInterviewDialog() {
    }

    public static void open(Window owner, AppContext context, Topic topic, LongConsumer onStarted) {
        Dialog<ButtonType> dialog = new Dialog<>();

        TextField candidate = new TextField();
        candidate.setPromptText("Имя и фамилия кандидата");

        InterviewMode[] mode = {InterviewMode.REVIEWER};
        Label modeHint = Ui.text(InterviewMode.REVIEWER.hint(), "small", "muted");
        HBox modes = Ui.segmented(List.of(InterviewMode.values()), InterviewMode::label, InterviewMode.REVIEWER,
                value -> {
                    mode[0] = value;
                    modeHint.setText(value.hint());
                });
        VBox modeBox = new VBox(8, Ui.text("Режим", "small", "muted"), modes, modeHint);

        Label error = Dialogs.inlineError();

        VBox content = new VBox(14, Dialogs.field("Кандидат", candidate), modeBox, error);
        content.setPrefWidth(420);

        Dialogs.prepare(dialog, owner, "Тематическое собеседование", "Тема: " + topic.name(), content);

        ButtonType startType = new ButtonType("Начать", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(startType, ButtonType.CANCEL);
        Dialogs.styleButtons(dialog, startType);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Отмена");

        long[] startedId = new long[1];
        Button ok = (Button) dialog.getDialogPane().lookupButton(startType);
        ok.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                InterviewSession session = context.interviews()
                        .startTopicInterview(candidate.getText(), topic.id(), mode[0]);
                startedId[0] = session.interview().id();
                Dialogs.inlineError(error, null);
            } catch (ValidationException | DataAccessException e) {
                event.consume();
                Dialogs.inlineError(error, e.getMessage());
            }
        });

        Dialogs.focusLater(candidate);
        dialog.showAndWait().filter(startType::equals).ifPresent(type -> onStarted.accept(startedId[0]));
    }
}
