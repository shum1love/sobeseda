package com.sobeseda.ui.dialog;

import com.sobeseda.AppContext;
import com.sobeseda.model.Topic;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.function.LongConsumer;

public final class StartInterviewDialog {

    private StartInterviewDialog() {
    }

    public static void open(Window owner, AppContext context, Topic topic, LongConsumer onStarted) {
        TextField candidate = new TextField();
        candidate.setPromptText("Имя и фамилия кандидата");
        ModePicker modePicker = new ModePicker();

        VBox content = new VBox(14, Dialogs.field("Кандидат", candidate), modePicker.node());
        content.setPrefWidth(420);

        FormDialog.open(owner, "Тематическое собеседование", "Тема: " + topic.name(), content,
                "Начать", candidate,
                event -> context.interviews().startTopicInterview(candidate.getText(), topic.id(), modePicker.mode()),
                session -> onStarted.accept(session.interview().id()));
    }
}
