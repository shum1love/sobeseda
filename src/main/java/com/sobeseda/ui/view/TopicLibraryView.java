package com.sobeseda.ui.view;

import com.sobeseda.AppContext;
import com.sobeseda.db.DataAccessException;
import com.sobeseda.model.TopicListItem;
import com.sobeseda.service.LibraryService;
import com.sobeseda.service.ValidationException;
import com.sobeseda.ui.Format;
import com.sobeseda.ui.Navigator;
import com.sobeseda.ui.Ui;
import com.sobeseda.ui.dialog.Dialogs;
import com.sobeseda.ui.dialog.TopicDialog;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class TopicLibraryView implements Page {

    private final AppContext context;
    private final Navigator navigator;
    private final TextField search = new TextField();
    private final VBox listBox = new VBox();
    private final VBox root = new VBox();

    public TopicLibraryView(AppContext context, Navigator navigator) {
        this.context = context;
        this.navigator = navigator;
        build();
    }

    @Override
    public Node content() {
        return Ui.scroll(root);
    }

    private void build() {
        search.setPromptText("Поиск по названию или описанию");
        search.getStyleClass().add("search-field");
        search.textProperty().addListener((observable, old, value) -> refresh());

        Button importButton = Ui.button("Импорт", "btn-ghost");
        importButton.setOnAction(event -> importLibrary());
        Button exportButton = Ui.button("Экспорт", "btn-ghost");
        exportButton.setOnAction(event -> exportLibrary());

        Button create = Ui.button("+ Новая тема", "btn-primary");
        create.setOnAction(event -> openCreateDialog());

        listBox.setSpacing(0);

        root.getStyleClass().add("page");
        root.setSpacing(20);
        root.getChildren().addAll(
                Ui.pageHeader("Библиотека вопросов",
                        "Темы, вопросы и статистика оценивания. Импорт и экспорт обмениваются файлами с репозиторием",
                        search, importButton, exportButton, create),
                listBox);
        refresh();
    }

    private void importLibrary() {
        File directory = chooseDirectory("Импорт библиотеки из папки");
        if (directory == null) {
            return;
        }
        LibraryService.ImportResult result;
        try {
            result = context.library().importDirectory(directory.toPath());
        } catch (ValidationException | DataAccessException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
            return;
        }
        refresh();
        Dialogs.info(Ui.window(root), "Библиотека импортирована",
                "Файлов прочитано: " + result.files()
                        + "\nДобавлено вопросов: " + result.added()
                        + "\nОбновлено: " + result.updated()
                        + "\nБез изменений: " + result.unchanged()
                        + "\nНовых тем: " + result.topicsCreated()
                        + "\n\nЛокальные вопросы, которых нет в файлах, не тронуты.");
        navigator.toast(result.touched() == 0
                ? "Библиотека уже актуальна"
                : "Импортировано вопросов: " + result.touched());
    }

    private void exportLibrary() {
        File directory = chooseDirectory("Экспорт библиотеки в папку");
        if (directory == null) {
            return;
        }
        LibraryService.ExportResult result;
        try {
            result = context.library().exportDirectory(directory.toPath());
        } catch (ValidationException | DataAccessException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
            return;
        }
        if (result.topics() == 0) {
            Dialogs.info(Ui.window(root), "Экспортировать нечего",
                    "В библиотеке пока нет тем — создайте тему и добавьте вопросы.");
            return;
        }
        refresh();
        Dialogs.info(Ui.window(root), "Библиотека экспортирована",
                "Тем: " + result.topics()
                        + "\nВопросов: " + result.questions()
                        + "\nФайлов записано: " + result.files().size()
                        + "\nПапка: " + directory.getAbsolutePath()
                        + "\n\nДобавьте файлы в git, чтобы библиотека стала общей.");
        navigator.toast("Библиотека выгружена: " + result.files().size() + " файл(ов)");
    }

    private File chooseDirectory(String title) {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle(title);
        Path preset = LibraryService.defaultDirectory();
        if (Files.isDirectory(preset)) {
            chooser.setInitialDirectory(preset.toFile());
        }
        return chooser.showDialog(Ui.window(root));
    }

    private void refresh() {
        List<TopicListItem> topics = context.topics().library(search.getText());
        listBox.getChildren().clear();
        if (topics.isEmpty()) {
            if (isSearching()) {
                listBox.getChildren().add(Ui.emptyState("Ничего не найдено",
                        "Поиск идёт по названию и описанию темы. Попробуйте изменить запрос.", clearAction()));
            } else {
                Button create = Ui.button("+ Новая тема", "btn-primary");
                create.setOnAction(event -> openCreateDialog());
                listBox.getChildren().add(Ui.emptyState("Библиотека пуста",
                        "Создайте первую тему — например, «Java Core» или «SQL» — и добавьте в неё вопросы.",
                        create));
            }
            return;
        }

        FlowPane grid = new FlowPane();
        grid.setHgap(16);
        grid.setVgap(16);
        for (TopicListItem topic : topics) {
            grid.getChildren().add(topicCard(topic));
        }
        listBox.getChildren().add(grid);
    }

    private boolean isSearching() {
        return search.getText() != null && !search.getText().isBlank();
    }

    private Button clearAction() {
        Button clear = Ui.button("Сбросить поиск", "btn-ghost");
        clear.setOnAction(event -> search.clear());
        return clear;
    }

    private Node topicCard(TopicListItem topic) {
        Label title = Ui.text(topic.name(), "h2");
        Label description = Ui.wrap(topic.description().isBlank()
                ? "Описание не заполнено"
                : Format.truncate(topic.description(), 120), "muted", "small");
        description.setMaxWidth(286);

        HBox chips = new HBox(6, Ui.chip(Format.questions(topic.questionCount())));
        if (topic.ratedCount() > 0) {
            chips.getChildren().addAll(
                    Ui.chip("Зачёт " + Format.percent(topic.passCount(), topic.ratedCount()), "chip-pass"),
                    Ui.chip("Незачёт " + Format.percent(topic.failCount(), topic.ratedCount()), "chip-fail"));
        } else {
            chips.getChildren().add(Ui.chip("Пока нет оценок"));
        }

        ProgressBar bar = Ui.bar(topic.ratedCount() == 0 ? 0 : (double) topic.passCount() / topic.ratedCount());

        Button edit = Ui.button("Изменить", "btn-ghost");
        edit.setOnAction(event -> openEditDialog(topic));
        Button remove = Ui.button("Удалить", "btn-ghost");
        remove.setOnAction(event -> deleteTopic(topic));
        HBox actions = new HBox(6, Ui.grow(), edit, remove);

        VBox card = Ui.card(title, description, chips, bar, Ui.grow(), actions);
        card.getStyleClass().add("card-interactive");
        card.setPrefWidth(326);
        card.setMinHeight(206);
        card.setMaxWidth(326);
        Ui.onCardClick(card, () -> navigator.topic(topic.id()));
        return card;
    }

    private void openCreateDialog() {
        TopicDialog.create(Ui.window(root), context, topic -> {
            navigator.toast("Тема «" + topic.name() + "» создана");
            refresh();
        });
    }

    private void openEditDialog(TopicListItem topic) {
        TopicDialog.edit(Ui.window(root), context, topic.id(), saved -> {
            navigator.toast("Тема обновлена");
            refresh();
        });
    }

    private void deleteTopic(TopicListItem topic) {
        boolean confirmed = Dialogs.confirm(Ui.window(root), "Удалить тему?",
                "Тема «" + topic.name() + "» и все её вопросы (" + Format.questions(topic.questionCount())
                        + ") будут удалены. Проведённые собеседования останутся в истории.",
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
        refresh();
    }
}
