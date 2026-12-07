package com.sobeseda.ui.view;

import com.sobeseda.AppContext;
import com.sobeseda.db.DataAccessException;
import com.sobeseda.model.Interview;
import com.sobeseda.model.InterviewItem;
import com.sobeseda.model.InterviewReport;
import com.sobeseda.model.InterviewStatus;
import com.sobeseda.model.TopicResult;
import com.sobeseda.model.Verdict;
import com.sobeseda.service.PdfReportExporter;
import com.sobeseda.ui.Format;
import com.sobeseda.ui.Navigator;
import com.sobeseda.ui.Ui;
import com.sobeseda.ui.dialog.Dialogs;
import com.sobeseda.util.Times;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ReportView implements Page {

    private static final Pattern NOT_NAME = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern EDGE_DASHES = Pattern.compile("(^-+)|(-+$)");

    private final AppContext context;
    private final Navigator navigator;
    private final long interviewId;
    private final VBox root = new VBox();
    private final TextArea noteField = new TextArea();

    public ReportView(AppContext context, Navigator navigator, long interviewId) {
        this.context = context;
        this.navigator = navigator;
        this.interviewId = interviewId;
        build();
    }

    @Override
    public Node content() {
        return Ui.scroll(root);
    }

    private void build() {
        InterviewReport report = context.reports().build(interviewId);
        Interview interview = report.interview();

        Button back = Ui.button("← История", "btn-ghost");
        back.setOnAction(event -> navigator.history());

        HBox actions = new HBox(10, back, Ui.grow());
        if (interview.status() == InterviewStatus.IN_PROGRESS) {
            Button resume = Ui.button("Продолжить собеседование");
            resume.setOnAction(event -> navigator.interview(interviewId));
            actions.getChildren().add(resume);
        }
        Button delete = Ui.button("Удалить", "btn-danger");
        delete.setOnAction(event -> deleteInterview());
        actions.getChildren().add(delete);
        Button export = Ui.button("Экспорт в PDF", "btn-primary");
        export.setOnAction(event -> export());
        actions.getChildren().add(export);

        root.getStyleClass().add("page");
        root.setSpacing(20);
        root.getChildren().add(actions);
        root.getChildren().add(Ui.pageHeader("Отчёт о собеседовании",
                interview.candidateName() + " · " + interview.type().label() + " · "
                        + Times.dateTime(interview.startedAt())));

        if (interview.status() == InterviewStatus.IN_PROGRESS) {
            Label warning = Ui.wrap("Собеседование ещё не завершено. Показаны текущие результаты — "
                    + "их можно дополнить, вернувшись к вопросам.", "muted", "small");
            warning.setMaxWidth(620);
            VBox warningCard = Ui.card(Ui.text("Собеседование в процессе", "h3"), warning);
            root.getChildren().add(warningCard);
        }

        root.getChildren().add(summaryCard(report));
        root.getChildren().add(topicsCard(report));
        root.getChildren().add(failedCard(report));
        root.getChildren().add(skippedCard(report));
        root.getChildren().add(noteCard(report));
    }

    private VBox summaryCard(InterviewReport report) {
        Interview interview = report.interview();

        HBox headline = new HBox(20,
                Ui.text(Format.percent(report.successPercent()), "report-percent"),
                Ui.grow(),
                metric("Всего вопросов", String.valueOf(report.total())),
                metric("Зачёт", String.valueOf(report.pass())),
                metric("Незачёт", String.valueOf(report.fail())),
                metric("Пропущено", String.valueOf(report.skipped())),
                metric("Без оценки", String.valueOf(report.ungraded())));
        headline.setAlignment(Pos.CENTER_LEFT);

        HBox chips = new HBox(6,
                Ui.chip(interview.status().label()),
                Ui.chip(interview.type().label(), "chip-accent"),
                Ui.chip(interview.mode().label()),
                Ui.chip(Format.questions(report.total())));
        for (String topic : interview.topicsLabel().split(",\\s*")) {
            if (!topic.isBlank()) {
                chips.getChildren().add(Ui.chip(topic));
            }
        }
        if (interview.finishedAt() != null) {
            chips.getChildren().add(Ui.chip("Завершено " + Times.dateTime(interview.finishedAt())));
        }

        return Ui.card(headline, Ui.bar(report.successPercent() / 100.0), chips);
    }

    private VBox metric(String caption, String value) {
        return new VBox(2, Ui.text(value, "h2"), Ui.text(caption, "stat-label"));
    }

    private VBox topicsCard(InterviewReport report) {
        VBox card = Ui.card(Ui.text("Результаты по темам", "h2"));
        if (report.topics().isEmpty()) {
            card.getChildren().add(Ui.text("В собеседовании нет вопросов", "muted"));
            return card;
        }
        for (TopicResult result : report.topics()) {
            Label name = Ui.text(result.topicName(), "h3");
            Label counts = Ui.text("Зачёт " + result.pass() + " · Незачёт " + result.fail()
                    + (result.skipped() > 0 ? " · Пропущено " + result.skipped() : "")
                    + (result.ungraded() > 0 ? " · Без оценки " + result.ungraded() : ""), "small", "muted");
            Label percent = Ui.text(Format.percent(result.successPercent()), "h3");
            HBox row = new HBox(12, name, Ui.grow(), counts, percent);
            row.setAlignment(Pos.CENTER_LEFT);
            VBox block = new VBox(6, row,
                    Ui.bar(result.successPercent() / 100.0, result.successPercent() >= 60 ? "pass" : "fail"));
            card.getChildren().add(block);
        }
        return card;
    }

    private VBox failedCard(InterviewReport report) {
        VBox card = Ui.card(Ui.text("Вопросы без зачёта", "h2"));
        if (report.failedItems().isEmpty()) {
            card.getChildren().add(Ui.text("Все оценённые ответы зачтены — замечаний нет.", "muted"));
            return card;
        }
        for (InterviewItem item : report.failedItems()) {
            Label topic = Ui.text(item.topicName() + " · " + item.difficulty().label(), "small", "muted");
            Label question = Ui.wrap(item.questionText());
            question.setMaxWidth(760);
            Label comment = Ui.wrap(item.comment() == null || item.comment().isBlank()
                    ? "Комментарий не оставлен"
                    : "Комментарий: " + item.comment(), "small", "muted");
            comment.setMaxWidth(760);
            VBox block = new VBox(6, topic, question, comment);
            block.getStyleClass().add("fail-block");
            card.getChildren().add(block);
        }
        return card;
    }

    private VBox skippedCard(InterviewReport report) {
        VBox card = Ui.card(Ui.text("Пропущенные вопросы", "h2"));
        var skippedItems = report.items().stream()
                .filter(item -> item.verdict() == Verdict.SKIP)
                .toList();
        if (skippedItems.isEmpty()) {
            card.getChildren().add(Ui.text("Пропущенных вопросов нет.", "muted"));
            return card;
        }
        for (InterviewItem item : skippedItems) {
            Label topic = Ui.text(item.topicName() + " · " + item.difficulty().label(), "small", "muted");
            Label question = Ui.wrap(item.questionText());
            question.setMaxWidth(760);
            VBox block = new VBox(6, topic, question);
            block.getStyleClass().add("skip-block");
            card.getChildren().add(block);
        }
        return card;
    }

    private VBox noteCard(InterviewReport report) {
        noteField.setText(report.note() == null ? "" : report.note());
        noteField.setPromptText("Сильные стороны, зоны роста, рекомендации по кандидату");
        noteField.setWrapText(true);
        noteField.setPrefRowCount(4);

        Button save = Ui.button("Сохранить заметку", "btn-primary");
        save.setOnAction(event -> {
            try {
                context.interviews().saveNote(interviewId, noteField.getText());
            } catch (DataAccessException e) {
                Dialogs.error(Ui.window(root), e.getMessage());
                return;
            }
            navigator.toast("Заметка сохранена");
        });

        HBox actions = new HBox(10, Ui.grow(), save);
        actions.setAlignment(Pos.CENTER_RIGHT);
        return Ui.card(Ui.text("Общая заметка о кандидате", "h2"), noteField, actions);
    }

    private void deleteInterview() {
        Interview interview = context.reports().build(interviewId).interview();
        boolean confirmed = Dialogs.confirm(Ui.window(root), "Удалить собеседование?",
                "Собеседование с «" + interview.candidateName() + "» от "
                        + Times.dateTime(interview.startedAt())
                        + " будет удалено вместе с оценками, комментариями и заметкой. "
                        + "Вопросы и темы останутся в библиотеке.",
                "Удалить");
        if (!confirmed) {
            return;
        }
        try {
            context.interviews().delete(interviewId);
        } catch (RuntimeException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
            return;
        }
        navigator.toast("Собеседование удалено");
        navigator.history();
    }

    private void export() {
        InterviewReport report = context.reports().build(interviewId);
        Interview interview = report.interview();

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Сохранить отчёт в PDF");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        chooser.setInitialFileName("sobesedovanie-" + safeName(interview.candidateName()) + "-"
                + Times.fileStamp(interview.startedAt()) + ".pdf");
        File file = chooser.showSaveDialog(Ui.window(root));
        if (file == null) {
            return;
        }
        try {
            new PdfReportExporter().export(report, file.toPath());
        } catch (IllegalStateException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
            return;
        }
        Dialogs.info(Ui.window(root), "PDF сохранён", "Файл сохранён:\n" + file.getAbsolutePath());
    }

    private String safeName(String candidate) {
        String clean = candidate == null ? "" : EDGE_DASHES.matcher(
                NOT_NAME.matcher(candidate.toLowerCase(Locale.ROOT)).replaceAll("-")).replaceAll("");
        return clean.isBlank() ? "kandidat" : clean;
    }
}
