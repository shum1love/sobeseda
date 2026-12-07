package com.sobeseda.ui.dialog;

import com.sobeseda.AppContext;
import com.sobeseda.model.InterviewSession;
import com.sobeseda.model.TopicListItem;
import com.sobeseda.model.TopicPlan;
import com.sobeseda.model.TopicShortage;
import com.sobeseda.service.ValidationException;
import com.sobeseda.ui.Format;
import com.sobeseda.ui.Ui;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Control;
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
        TextField candidate = new TextField();
        candidate.setPromptText("Имя и фамилия кандидата");

        ModePicker modePicker = new ModePicker();
        CheckBox randomOrder = new CheckBox("В случайном порядке");

        List<TopicListItem> topics = context.topics().library("");
        List<Row> rows = new ArrayList<>();
        VBox rowsBox = new VBox(2);
        for (TopicListItem topic : topics) {
            Row row = new Row(topic);
            rows.add(row);
            rowsBox.getChildren().add(row.root());
        }

        VBox content = new VBox(14,
                Dialogs.field("Кандидат", candidate),
                modePicker.node(),
                randomOrder);
        if (topics.isEmpty()) {
            content.getChildren().add(Ui.emptyState("Библиотека пуста",
                    "Сначала создайте темы и добавьте в них вопросы — тогда можно будет собрать собеседование.",
                    null));
        } else {
            ScrollPane list = Ui.scroll(rowsBox);
            list.setPrefViewportHeight(280);
            content.getChildren().add(new VBox(8, Ui.text("Темы и количество вопросов", "small", "muted"), list));
            content.getChildren().add(Ui.text("По умолчанию " + DEFAULT_COUNT
                    + " вопросов на каждую выбранную тему. Вопросы берутся без повторов.", "small", "muted"));
        }
        content.setPrefWidth(560);

        FormDialog.open(owner, "Новое собеседование", "Полное мок-собеседование", content,
                "Начать", candidate, topics.isEmpty(),
                event -> {
                    List<TopicPlan> plans = rows.stream()
                            .filter(Row::selected)
                            .map(row -> new TopicPlan(row.topic().id(), row.topic().name(), row.count()))
                            .collect(Collectors.toList());
                    if (candidate.getText() == null || candidate.getText().isBlank()) {
                        event.consume();
                        throw new ValidationException("Укажите имя кандидата");
                    }
                    if (plans.isEmpty()) {
                        event.consume();
                        throw new ValidationException("Выберите хотя бы одну тему");
                    }
                    if (!confirmShortages(owner, context, plans)) {
                        event.consume();
                        return null;
                    }
                    return context.interviews().startFullInterview(candidate.getText(), plans,
                            modePicker.mode(), randomOrder.isSelected());
                },
                session -> onStarted.accept(session.interview().id()));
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
