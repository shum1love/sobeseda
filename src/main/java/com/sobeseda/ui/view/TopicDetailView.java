package com.sobeseda.ui.view;

import com.sobeseda.AppContext;
import com.sobeseda.db.DataAccessException;
import com.sobeseda.model.Difficulty;
import com.sobeseda.model.Question;
import com.sobeseda.model.Topic;
import com.sobeseda.ui.Format;
import com.sobeseda.ui.Navigator;
import com.sobeseda.ui.Ui;
import com.sobeseda.ui.dialog.Dialogs;
import com.sobeseda.ui.dialog.QuestionEditDialog;
import com.sobeseda.ui.dialog.QuestionViewDialog;
import com.sobeseda.ui.dialog.StartInterviewDialog;
import com.sobeseda.ui.dialog.TopicDialog;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TopicDetailView implements Page {

    private final AppContext context;
    private final Navigator navigator;
    private final long topicId;
    private final TextField search = new TextField();
    private final VBox listBox = new VBox(10);
    private final VBox root = new VBox();
    private HBox filterBox;
    private Difficulty difficulty;

    public TopicDetailView(AppContext context, Navigator navigator, long topicId) {
        this.context = context;
        this.navigator = navigator;
        this.topicId = topicId;
        build();
    }

    @Override
    public Node content() {
        return Ui.scroll(root);
    }

    private void build() {
        Topic topic = context.topics().require(topicId);

        Button back = Ui.button("← Библиотека", "btn-ghost");
        back.setOnAction(event -> navigator.library());

        Button edit = Ui.button("Изменить", "btn-ghost");
        edit.setOnAction(event -> TopicDialog.edit(Ui.window(root), context, topicId, saved -> {
            navigator.toast("Тема обновлена");
            navigator.topic(topicId);
        }));

        Button remove = Ui.button("Удалить", "btn-danger");
        remove.setOnAction(event -> deleteTopic(topic));

        Button start = Ui.button("Начать собеседование", "btn-primary");
        start.setOnAction(event -> StartInterviewDialog.open(Ui.window(root), context, topic, navigator::interview));

        HBox header = Ui.pageHeader(topic.name(),
                topic.description().isBlank() ? "Описание не заполнено" : topic.description(),
                edit, remove, start);

        search.setPromptText("Поиск по вопросам, ответам и тегам");
        search.setPrefWidth(320);
        search.textProperty().addListener((observable, old, value) -> refresh());

        Button add = Ui.button("+ Вопрос", "btn-primary");
        add.setOnAction(event -> QuestionEditDialog.create(Ui.window(root), context, topicId, this::refresh));

        HBox toolbar = Ui.row(12, search, difficultyFilter(), Ui.grow(), add);

        root.getStyleClass().add("page");
        root.setSpacing(20);
        root.getChildren().addAll(Ui.row(0, back), header, toolbar, listBox);

        refresh();
    }

    private HBox difficultyFilter() {
        List<Difficulty> options = new ArrayList<>();
        options.add(null);
        Collections.addAll(options, Difficulty.values());
        filterBox = Ui.segmented(options, value -> value == null ? "Все" : value.label(), difficulty, value -> {
            difficulty = value;
            refresh();
        });
        return filterBox;
    }

    private void refresh() {
        List<Question> questions = context.questions().list(topicId, search.getText(), difficulty);
        listBox.getChildren().clear();
        if (questions.isEmpty()) {
            listBox.getChildren().add(emptyState());
            return;
        }
        for (Question question : questions) {
            listBox.getChildren().add(questionCard(question));
        }
    }

    private Node emptyState() {
        boolean filtered = difficulty != null || (search.getText() != null && !search.getText().isBlank());
        if (filtered) {
            Button reset = Ui.button("Сбросить фильтры", "btn-ghost");
            reset.setOnAction(event -> resetFilters());
            return Ui.emptyState("Ничего не найдено",
                    "Измените поисковый запрос или выберите другую сложность.", reset);
        }
        Button add = Ui.button("+ Добавить вопрос", "btn-primary");
        add.setOnAction(event -> QuestionEditDialog.create(Ui.window(root), context, topicId, this::refresh));
        return Ui.emptyState("В теме пока нет вопросов",
                "Добавьте вопросы вручную — они попадут в тематическое собеседование.", add);
    }

    private void resetFilters() {
        search.clear();
        if (filterBox != null) {
            for (Node node : filterBox.getChildren()) {
                if (node instanceof ToggleButton toggle && toggle.getUserData() == null) {
                    toggle.setSelected(true);
                    return;
                }
            }
        }
        difficulty = null;
        refresh();
    }

    private Node questionCard(Question question) {
        HBox chips = new HBox(6, Ui.chip(question.difficulty().label(),
                "chip-" + question.difficulty().cssModifier()));
        for (String tag : question.tags()) {
            chips.getChildren().add(Ui.chip(tag));
        }

        Label text = Ui.wrap(Format.truncate(question.text(), 240));
        text.setMaxWidth(720);

        Label hint = Ui.text(question.answer().isBlank()
                ? "Ответ не заполнен · открыть вопрос"
                : "Открыть ответ и пояснение", "small", "muted");
        hint.setMaxWidth(720);

        VBox card = Ui.card(chips, text, hint);
        card.getStyleClass().add("card-interactive");
        Ui.onCardClick(card, () -> QuestionViewDialog.open(Ui.window(root), context, question.id(), this::refresh));
        return card;
    }

    private void deleteTopic(Topic topic) {
        boolean confirmed = Dialogs.confirm(Ui.window(root), "Удалить тему?",
                "Тема «" + topic.name() + "» и все её вопросы будут удалены. "
                        + "Проведённые собеседования останутся в истории.",
                "Удалить");
        if (!confirmed) {
            return;
        }
        try {
            context.topics().delete(topic.id());
        } catch (DataAccessException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
            return;
        }
        navigator.toast("Тема удалена");
        navigator.library();
    }
}
