package com.sobeseda.ui.dialog;

import com.sobeseda.AppContext;
import com.sobeseda.db.DataAccessException;
import com.sobeseda.model.InterviewMode;
import com.sobeseda.model.InterviewSession;
import com.sobeseda.model.TopicListItem;
import com.sobeseda.model.TopicPlan;
import com.sobeseda.model.TopicShortage;
import com.sobeseda.service.ValidationException;
import com.sobeseda.ui.Format;
import com.sobeseda.ui.Ui;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Control;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;
import java.util.stream.Collectors;

public final class NewInterviewDialog {

    private static final int DEFAULT_COUNT = 10;
    private static final int MAX_COUNT = 500;

    private NewInterviewDialog() {
    }

    public static void open(Window owner, AppContext context, LongConsumer onStarted) {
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

        List<TopicListItem> topics = context.topics().library("");
        List<Row> rows = new ArrayList<>();
        VBox rowsBox = new VBox(2);
        for (TopicListItem topic : topics) {
            Row row = new Row(topic);
            rows.add(row);
            rowsBox.getChildren().add(row.root());
        }

        Label error = Dialogs.inlineError();

        VBox content = new VBox(14,
                Dialogs.field("Кандидат", candidate),
                new VBox(8, Ui.text("Режим", "small", "muted"), modes, modeHint));
        if (topics.isEmpty()) {
            content.getChildren().add(Ui.emptyState("Библиотека пуста",
                    "Сначала создайте темы и добавьте в них вопросы — тогда можно будет собрать собеседование.",
                    null));
        } else {
            ScrollPane list = Ui.scroll(rowsBox);
            list.setPrefViewportHeight(280);
            content.getChildren().add(new VBox(8, Ui.text("Темы и количество вопросов", "small", "muted"), list));
            content.getChildren().add(Ui.text("По умолчанию " + DEFAULT_COUNT
                    + " вопросов на каждую выбранную тему. Вопросы берутся случайно, без повторов.", "small", "muted"));
        }
        content.getChildren().add(error);
        content.setPrefWidth(560);

        Dialogs.prepare(dialog, owner, "Новое собеседование", "Полное мок-собеседование", content);

        ButtonType startType = new ButtonType("Начать", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(startType, ButtonType.CANCEL);
        Dialogs.styleButtons(dialog, startType);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Отмена");

        long[] startedId = new long[1];
        Button ok = (Button) dialog.getDialogPane().lookupButton(startType);
        ok.setDisable(topics.isEmpty());
        ok.addEventFilter(ActionEvent.ACTION, event -> {
            List<TopicPlan> plans = rows.stream()
                    .filter(Row::selected)
                    .map(row -> new TopicPlan(row.topic().id(), row.topic().name(), row.count()))
                    .collect(Collectors.toList());
            if (candidate.getText() == null || candidate.getText().isBlank()) {
                event.consume();
                Dialogs.inlineError(error, "Укажите имя кандидата");
                candidate.requestFocus();
                return;
            }
            if (plans.isEmpty()) {
                event.consume();
                Dialogs.inlineError(error, "Выберите хотя бы одну тему");
                return;
            }
            if (!confirmShortages(owner, context, plans)) {
                event.consume();
                return;
            }
            try {
                InterviewSession session = context.interviews()
                        .startFullInterview(candidate.getText(), plans, mode[0]);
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

    private static boolean confirmShortages(Window owner, AppContext context, List<TopicPlan> plans) {
        List<TopicShortage> shortages = context.interviews().findShortages(plans);
        if (shortages.isEmpty()) {
            return true;
        }
        String details = shortages.stream()
                .map(shortage -> "«" + shortage.topicName() + "» — запрошено "
                        + shortage.requested() + ", доступно " + shortage.available())
                .collect(Collectors.joining("\n"));
        return Dialogs.confirm(owner, "Недостаточно вопросов",
                "В некоторых темах меньше вопросов, чем запрошено:\n\n" + details
                        + "\n\nВзять все доступные вопросы?", "Взять все");
    }

    private static boolean insideControl(Node node) {
        Node current = node;
        while (current != null) {
            if (current instanceof Control) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }

    private static int readCount(Spinner<Integer> spinner) {
        String text = spinner.getEditor().getText();
        try {
            int value = Integer.parseInt(text == null ? "" : text.trim());
            return Math.max(1, Math.min(MAX_COUNT, value));
        } catch (NumberFormatException e) {
            return spinner.getValue() == null ? DEFAULT_COUNT : spinner.getValue();
        }
    }

    private static final class Row {

        private final TopicListItem topic;
        private final CheckBox check;
        private final Spinner<Integer> spinner;
        private final HBox root;

        private Row(TopicListItem topic) {
            this.topic = topic;
            this.check = new CheckBox(topic.name());
            this.check.setMinWidth(240);
            this.spinner = new Spinner<>(1, MAX_COUNT, DEFAULT_COUNT);
            this.spinner.setEditable(true);
            this.spinner.setPrefWidth(92);
            this.spinner.setDisable(true);

            Label available = Ui.text(Format.questions(topic.questionCount()), "small", "muted");
            root = new HBox(10, check, Ui.grow(), available, spinner);
            root.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            root.getStyleClass().add("row-hover");
            HBox.setHgrow(check, Priority.ALWAYS);

            check.selectedProperty().addListener((observable, old, selected) -> spinner.setDisable(!selected));
            root.setOnMouseClicked(event -> {
                if (insideControl(event.getTarget() instanceof Node node ? node : null)) {
                    return;
                }
                check.setSelected(!check.isSelected());
            });
        }

        private TopicListItem topic() {
            return topic;
        }

        private boolean selected() {
            return check.isSelected();
        }

        private int count() {
            return readCount(spinner);
        }

        private HBox root() {
            return root;
        }
    }
}
