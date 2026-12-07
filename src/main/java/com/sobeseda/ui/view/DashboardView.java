package com.sobeseda.ui.view;

import com.sobeseda.AppContext;
import com.sobeseda.model.DashboardStats;
import com.sobeseda.model.InterviewStatus;
import com.sobeseda.model.InterviewSummary;
import com.sobeseda.ui.Format;
import com.sobeseda.ui.Navigator;
import com.sobeseda.ui.Ui;
import com.sobeseda.util.Times;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public final class DashboardView implements Page {

    private final AppContext context;
    private final Navigator navigator;
    private final VBox root = new VBox();

    public DashboardView(AppContext context, Navigator navigator) {
        this.context = context;
        this.navigator = navigator;
        build();
    }

    @Override
    public Node content() {
        return Ui.scroll(root);
    }

    private void build() {
        DashboardStats stats = context.statistics().dashboard();

        Button start = Ui.button("Начать собеседование", "btn-primary");
        start.setOnAction(event -> navigator.newFullInterview());

        root.getStyleClass().add("page");
        root.setSpacing(20);
        root.getChildren().add(Ui.pageHeader("Обзор", "Состояние базы вопросов и последние собеседования", start));

        HBox cards = new HBox(16,
                statCard("Темы", String.valueOf(stats.topicCount()),
                        "Разделов в библиотеке", navigator::library),
                statCard("Вопросы", String.valueOf(stats.questionCount()),
                        "Всего сохранённых вопросов", navigator::library),
                statCard("Собеседования", String.valueOf(stats.interviewCount()),
                        "Завершённых за всё время", navigator::history),
                statCard("Успешных ответов", stats.ratedCount() == 0 ? "—" : Format.percent(stats.successPercent()),
                        stats.ratedCount() == 0
                                ? "Пока нет оценённых ответов"
                                : Format.plural(stats.ratedCount(), "оценённый ответ", "оценённых ответа", "оценённых ответов"),
                        navigator::history));
        root.getChildren().add(cards);

        if (stats.questionCount() == 0) {
            root.getChildren().add(emptyLibraryBanner());
        }

        root.getChildren().add(recentCard(stats));
    }

    private VBox statCard(String caption, String value, String hint, Runnable action) {
        VBox card = Ui.card(Ui.text(value, "stat-value"), Ui.text(caption, "stat-label"));
        if (hint != null && !hint.isBlank()) {
            card.getChildren().add(Ui.text(hint, "small", "muted"));
        }
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        card.getStyleClass().add("card-interactive");
        Ui.onCardClick(card, action);
        return card;
    }

    private Node emptyLibraryBanner() {
        Label title = Ui.text("Библиотека пока пуста", "h3");
        Label hint = Ui.wrap("Создайте тему и добавьте вопросы — после этого можно будет провести "
                + "тематическое или полное мок-собеседование.", "muted", "small");
        hint.setMaxWidth(520);
        Button open = Ui.button("Перейти в библиотеку", "btn-primary");
        open.setOnAction(event -> navigator.library());
        VBox texts = new VBox(4, title, hint);
        HBox row = new HBox(16, texts, Ui.grow(), open);
        row.setAlignment(Pos.CENTER_LEFT);
        VBox card = Ui.card(row);
        return card;
    }

    private VBox recentCard(DashboardStats stats) {
        VBox card = Ui.card(Ui.text("Последние собеседования", "h2"));
        if (stats.recent().isEmpty()) {
            Button start = Ui.button("Начать собеседование", "btn-primary");
            start.setOnAction(event -> navigator.newFullInterview());
            card.getChildren().add(Ui.emptyState("Собеседований пока нет",
                    "Проведите первое собеседование — результаты появятся здесь и в истории.", start));
            return card;
        }

        VBox rows = new VBox(2);
        for (InterviewSummary summary : stats.recent()) {
            rows.getChildren().add(recentRow(summary));
        }
        card.getChildren().add(rows);

        Button all = Ui.button("Вся история", "btn-ghost");
        all.setOnAction(event -> navigator.history());
        card.getChildren().add(Ui.row(0, Ui.grow(), all));
        return card;
    }

    private Node recentRow(InterviewSummary summary) {
        Label name = Ui.text(summary.candidateName(), "h3");
        Label meta = Ui.text(Times.dateTime(summary.startedAt()) + " · " + summary.type().label(),
                "small", "muted");
        Label topics = Ui.text(Format.truncate(summary.topicsLabel(), 52), "small", "muted");
        VBox left = new VBox(3, name, meta, topics);

        HBox chips = new HBox(6,
                Ui.chip(Format.questions(summary.total())),
                Ui.chip(summary.mode().label()),
                Ui.chip("Зачёт " + summary.pass(), "chip-pass"),
                Ui.chip("Незачёт " + summary.fail(), "chip-fail"));
        if (summary.skipped() > 0) {
            chips.getChildren().add(Ui.chip("Пропущено " + summary.skipped(), "chip-warning"));
        }
        if (summary.status() == InterviewStatus.IN_PROGRESS) {
            chips.getChildren().add(Ui.chip("Не завершено", "chip-warning"));
        }
        chips.setAlignment(Pos.CENTER_LEFT);

        Label percent = Ui.text(Format.percent(summary.successPercent()), "h3");

        HBox row = new HBox(12, left, Ui.grow(), chips, percent);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("row-hover");
        Ui.onCardClick(row, () -> {
            if (summary.status() == InterviewStatus.COMPLETED) {
                navigator.report(summary.id());
            } else {
                navigator.interview(summary.id());
            }
        });
        return row;
    }
}
