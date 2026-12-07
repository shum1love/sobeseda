package com.sobeseda.ui.view;

import com.sobeseda.AppContext;
import com.sobeseda.db.DataAccessException;
import com.sobeseda.model.Interview;
import com.sobeseda.model.InterviewItem;
import com.sobeseda.model.InterviewMode;
import com.sobeseda.model.InterviewSession;
import com.sobeseda.model.InterviewStatus;
import com.sobeseda.model.Verdict;
import com.sobeseda.service.ValidationException;
import com.sobeseda.ui.Format;
import com.sobeseda.ui.Navigator;
import com.sobeseda.ui.Ui;
import com.sobeseda.ui.dialog.Dialogs;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

public final class InterviewRunView implements Page {

    private final AppContext context;
    private final Navigator navigator;
    private final BorderPane root = new BorderPane();
    private final List<InterviewItem> items = new ArrayList<>();
    private final Interview interview;
    private final boolean editable;

    private final VBox navBox = new VBox(2);
    private final VBox questionPanel = new VBox(14);
    private final VBox answerBox = new VBox(8);
    private final Label topicChip = Ui.chip("");
    private final Label difficultyChip = Ui.chip("");
    private final Label questionText = Ui.wrap("", "question-text");
    private final Label answerText = Ui.wrap("", "muted");
    private final Label positionLabel = Ui.text("", "small", "muted");
    private final Label progressLabel = Ui.text("", "small", "muted");
    private final Label scoreLabel = Ui.text("", "small", "muted");
    private final ProgressBar progressBar = Ui.bar(0);
    private final TextArea commentField = new TextArea();
    private final Button passButton = Ui.button("Зачёт ✓", "btn-pass");
    private final Button failButton = Ui.button("Незачёт ✕", "btn-fail");
    private final Button skipButton = Ui.button("Пропустить →", "btn-skip");
    private final Button answerToggle = Ui.button("Показать ответ", "btn-ghost");
    private final Button prevButton = Ui.button("← Назад");
    private final Button nextButton = Ui.button("Вперёд →", "btn-primary");

    private int index;
    private boolean answerVisible;

    public InterviewRunView(AppContext context, Navigator navigator, long interviewId) {
        this.context = context;
        this.navigator = navigator;
        InterviewSession session = context.interviews().load(interviewId);
        this.interview = session.interview();
        this.items.addAll(session.items());
        this.editable = interview.status() != InterviewStatus.COMPLETED;
        build();
    }

    @Override
    public Node content() {
        return root;
    }

    private void build() {
        root.setTop(header());
        root.setLeft(navigation());
        root.setCenter(body());
        root.setBottom(footer());
        root.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKey);
        render();
    }

    private Node header() {
        Label candidate = Ui.text(interview.candidateName(), "h2");
        HBox tags = new HBox(6,
                Ui.chip(interview.type().label(), "chip-accent"),
                Ui.chip(interview.mode().label(),
                        interview.mode() == InterviewMode.SELF ? "chip-warning" : "chip-pass"));
        Label topics = Ui.text(Format.truncate(interview.topicsLabel(), 74), "small", "muted");
        VBox titles = new VBox(4, candidate, tags, topics);

        VBox progress = new VBox(6, Ui.row(8, positionLabel, progressLabel, Ui.grow(), scoreLabel), progressBar);
        progress.setPrefWidth(320);
        progress.setMinWidth(240);

        Button history = Ui.button("← История", "btn-ghost");
        history.setOnAction(event -> navigator.history());

        Button finish = Ui.button(editable ? "Завершить" : "Открыть отчёт", "btn-primary");
        finish.setOnAction(event -> {
            if (editable) {
                finishInterview();
            } else {
                navigator.report(interview.id());
            }
        });

        HBox header = new HBox(20, titles, Ui.grow(), progress, history, finish);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("interview-header");
        return header;
    }

    private Node navigation() {
        ScrollPane scroll = Ui.scroll(navBox);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        VBox nav = new VBox(10, Ui.text("Вопросы", "nav-section"), scroll);
        nav.getStyleClass().add("interview-nav");
        nav.setPrefWidth(252);
        nav.setMinWidth(252);
        nav.setMaxWidth(252);
        return nav;
    }

    private Node body() {
        questionText.setMaxWidth(760);

        HBox meta = new HBox(6, topicChip, difficultyChip);
        meta.setAlignment(Pos.CENTER_LEFT);

        answerBox.getStyleClass().add("answer-box");
        answerBox.setMaxWidth(760);
        answerBox.getChildren().setAll(Ui.text("Рекомендуемый ответ", "small", "muted"), answerText);
        answerBox.setVisible(false);
        answerBox.setManaged(false);

        answerToggle.setOnAction(event -> toggleAnswer());

        passButton.setOnAction(event -> rate(Verdict.PASS));
        failButton.setOnAction(event -> rate(Verdict.FAIL));
        skipButton.setOnAction(event -> rate(Verdict.SKIP));
        HBox verdicts = new HBox(10, passButton, failButton, skipButton);

        commentField.setPromptText("Комментарий интервьюера к ответу");
        commentField.setWrapText(true);
        commentField.setPrefRowCount(3);
        commentField.setMaxWidth(760);
        commentField.focusedProperty().addListener((observable, was, focused) -> {
            if (!focused) {
                saveComment();
            }
        });

        questionPanel.getStyleClass().add("interview-body");
        questionPanel.getChildren().addAll(meta, questionText, answerToggle, answerBox,
                Ui.text("Оценка ответа", "small", "muted"), verdicts,
                Ui.text("Комментарий", "small", "muted"), commentField);

        return Ui.scroll(questionPanel);
    }

    private Node footer() {
        prevButton.setOnAction(event -> move(-1));
        nextButton.setOnAction(event -> move(1));
        Label hint = Ui.text("← → вопросы · 1 зачёт · 2 незачёт · 3 пропуск · пробел — ответ · отметка сохраняется сразу",
                "small", "muted");
        HBox footer = new HBox(10, prevButton, nextButton, Ui.grow(), hint);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.getStyleClass().add("interview-footer");
        return footer;
    }

    private void handleKey(KeyEvent event) {
        Node target = event.getTarget() instanceof Node node ? node : null;
        if (target instanceof TextInputControl || target instanceof ComboBoxBase<?>) {
            return;
        }
        boolean onButton = target instanceof ButtonBase;
        switch (event.getCode()) {
            case LEFT -> {
                move(-1);
                event.consume();
            }
            case RIGHT -> {
                move(1);
                event.consume();
            }
            case DIGIT1, NUMPAD1 -> {
                rate(Verdict.PASS);
                event.consume();
            }
            case DIGIT2, NUMPAD2 -> {
                rate(Verdict.FAIL);
                event.consume();
            }
            case DIGIT3, NUMPAD3 -> {
                rate(Verdict.SKIP);
                event.consume();
            }
            case SPACE, ENTER -> {
                if (!onButton) {
                    toggleAnswer();
                    event.consume();
                }
            }
            default -> {
            }
        }
    }

    private void toggleAnswer() {
        answerVisible = !answerVisible;
        applyAnswerVisibility();
    }

    private void render() {
        if (items.isEmpty()) {
            return;
        }
        InterviewItem item = items.get(index);
        topicChip.setText(item.topicName());
        Ui.applyDifficulty(difficultyChip, item.difficulty());

        questionText.setText(item.questionText());
        answerText.setText(item.questionAnswer() == null || item.questionAnswer().isBlank()
                ? "Ответ не заполнен"
                : item.questionAnswer());

        answerVisible = interview.mode().showsAnswerImmediately();
        applyAnswerVisibility();

        commentField.setText(item.comment() == null ? "" : item.comment());
        commentField.setEditable(editable);

        positionLabel.setText("Вопрос " + (index + 1) + " из " + items.size());
        prevButton.setDisable(index == 0);
        nextButton.setDisable(index == items.size() - 1);

        updateVerdictButtons();
        updateNavigation();
        updateProgress();
    }

    private void applyAnswerVisibility() {
        answerBox.setVisible(answerVisible);
        answerBox.setManaged(answerVisible);
        answerToggle.setText(answerVisible ? "Скрыть ответ" : "Показать ответ");
    }

    private void updateVerdictButtons() {
        if (items.isEmpty()) {
            return;
        }
        InterviewItem item = items.get(index);
        Ui.setClass(passButton, "selected", item.verdict() == Verdict.PASS);
        Ui.setClass(failButton, "selected", item.verdict() == Verdict.FAIL);
        Ui.setClass(skipButton, "selected", item.verdict() == Verdict.SKIP);
        passButton.setDisable(!editable);
        failButton.setDisable(!editable);
        skipButton.setDisable(!editable);
    }

    private void updateNavigation() {
        navBox.getChildren().clear();
        for (int position = 0; position < items.size(); position++) {
            InterviewItem item = items.get(position);
            Button button = new Button((position + 1) + ". " + Format.truncate(item.topicName(), 16));
            button.getStyleClass().add("q-nav-button");
            button.setMaxWidth(Double.MAX_VALUE);
            button.setAlignment(Pos.CENTER_LEFT);
            if (position == index) {
                Ui.addClass(button, "active");
            }
            if (item.verdict() == Verdict.PASS) {
                Ui.addClass(button, "pass");
            } else if (item.verdict() == Verdict.FAIL) {
                Ui.addClass(button, "fail");
            } else if (item.verdict() == Verdict.SKIP) {
                Ui.addClass(button, "skip");
            }
            int target = position;
            button.setOnAction(event -> goTo(target));
            navBox.getChildren().add(button);
        }
    }

    private void updateProgress() {
        int rated = 0;
        int pass = 0;
        for (InterviewItem item : items) {
            if (item.rated()) {
                rated++;
                if (item.verdict() == Verdict.PASS) {
                    pass++;
                }
            }
        }
        progressBar.setProgress(items.isEmpty() ? 0 : (double) rated / items.size());
        progressLabel.setText("Оценено " + rated + " из " + items.size());
        scoreLabel.setText("Зачёт " + pass + " · " + Format.percent(pass, rated));
    }

    private void rate(Verdict verdict) {
        if (!editable || items.isEmpty()) {
            return;
        }
        saveComment();
        InterviewItem current = items.get(index);
        try {
            items.set(index, context.interviews().setVerdict(current, verdict));
        } catch (DataAccessException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
            return;
        }
        updateVerdictButtons();
        updateNavigation();
        updateProgress();
    }

    private void saveComment() {
        if (items.isEmpty()) {
            return;
        }
        InterviewItem current = items.get(index);
        String comment = commentField.getText() == null ? "" : commentField.getText().trim();
        String existing = current.comment() == null ? "" : current.comment();
        if (comment.equals(existing)) {
            return;
        }
        try {
            items.set(index, context.interviews().setComment(current, comment));
        } catch (DataAccessException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
        }
    }

    private void goTo(int target) {
        if (target < 0 || target >= items.size() || target == index) {
            return;
        }
        saveComment();
        index = target;
        render();
    }

    private void move(int delta) {
        goTo(index + delta);
    }

    private void finishInterview() {
        saveComment();
        int ungraded = (int) items.stream().filter(item -> item.verdict() == null).count();
        if (ungraded > 0) {
            boolean confirmed = Dialogs.confirm(Ui.window(root), "Завершить собеседование?",
                    "Без оценки осталось " + Format.questions(ungraded)
                            + ". Эти вопросы не попадут в итоговый процент. Завершить?",
                    "Завершить");
            if (!confirmed) {
                return;
            }
        }
        try {
            String note = context.interviews().find(interview.id())
                    .map(Interview::note)
                    .orElse("");
            context.interviews().complete(interview.id(), note);
        } catch (ValidationException | DataAccessException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
            return;
        }
        navigator.toast("Собеседование завершено");
        navigator.report(interview.id());
    }
}
