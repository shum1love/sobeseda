package com.sobeseda.ui.view;

import com.sobeseda.AppContext;
import com.sobeseda.db.DataAccessException;
import com.sobeseda.model.InterviewStatus;
import com.sobeseda.model.InterviewSummary;
import com.sobeseda.service.ValidationException;
import com.sobeseda.ui.Format;
import com.sobeseda.ui.Navigator;
import com.sobeseda.ui.Ui;
import com.sobeseda.ui.dialog.Dialogs;
import com.sobeseda.util.Times;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.Instant;
import java.util.Comparator;
import java.util.function.Function;
import java.util.function.ToIntFunction;

public final class HistoryView implements Page {

    private final AppContext context;
    private final Navigator navigator;
    private final VBox root = new VBox();
    private final TableView<InterviewSummary> table = new TableView<>();
    private final TextField search = new TextField();
    private final Button deleteButton = Ui.button("Удалить", "btn-danger");
    private final Button clearButton = Ui.button("Очистить историю", "btn-ghost");

    public HistoryView(AppContext context, Navigator navigator) {
        this.context = context;
        this.navigator = navigator;
        build();
    }

    @Override
    public Node content() {
        return root;
    }

    private void build() {
        search.setPromptText("Поиск по кандидату или темам");
        search.getStyleClass().add("search-field");
        search.textProperty().addListener((observable, old, value) -> reload());

        deleteButton.setDisable(true);
        deleteButton.setOnAction(event -> deleteSelected());
        clearButton.setOnAction(event -> clearHistory());

        configureTable();

        root.getStyleClass().add("page");
        root.setSpacing(20);
        root.getChildren().addAll(
                Ui.pageHeader("История собеседований",
                        "Двойной клик или Enter открывает отчёт. Удаление убирает собеседование вместе с оценками",
                        search, deleteButton, clearButton),
                table);
        VBox.setVgrow(table, Priority.ALWAYS);
        reload();
    }

    private void configureTable() {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(Ui.text("Собеседований пока нет", "muted"));
        table.getColumns().add(textColumn("Кандидат", 190, InterviewSummary::candidateName));
        table.getColumns().add(textColumn("Статус", 120, summary -> summary.status().label()));
        table.getColumns().add(textColumn("Тип", 130, summary -> summary.type().label()));
        table.getColumns().add(textColumn("Режим", 130, summary -> summary.mode().label()));
        table.getColumns().add(textColumn("Темы", 220, summary -> Format.truncate(summary.topicsLabel(), 60)));
        table.getColumns().add(dateColumn("Дата", 150, InterviewSummary::startedAt));
        table.getColumns().add(numberColumn("Вопросов", 95, InterviewSummary::total));
        table.getColumns().add(numberColumn("Зачёт", 85, InterviewSummary::pass));
        table.getColumns().add(numberColumn("Незачёт", 85, InterviewSummary::fail));
        table.getColumns().add(numberColumn("Пропущено", 95, InterviewSummary::skipped));
        table.getColumns().add(numberColumn("%", 70, InterviewSummary::successPercent));

        table.setRowFactory(view -> {
            TableRow<InterviewSummary> row = new TableRow<>();
            ContextMenu menu = rowMenu(row);
            row.itemProperty().addListener((observable, old, item) ->
                    row.setContextMenu(item == null ? null : menu));
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    open(row.getItem());
                }
            });
            return row;
        });

        table.getSelectionModel().selectedItemProperty().addListener((observable, old, selected) ->
                deleteButton.setDisable(selected == null));
        table.setOnKeyPressed(event -> {
            switch (event.getCode()) {
                case DELETE -> {
                    deleteSelected();
                    event.consume();
                }
                case ENTER -> {
                    openSelected();
                    event.consume();
                }
                default -> {
                }
            }
        });
    }

    private ContextMenu rowMenu(TableRow<InterviewSummary> row) {
        MenuItem open = new MenuItem("Открыть");
        open.setOnAction(event -> {
            if (!row.isEmpty()) {
                open(row.getItem());
            }
        });
        MenuItem delete = new MenuItem("Удалить собеседование");
        delete.setOnAction(event -> {
            if (!row.isEmpty()) {
                delete(row.getItem());
            }
        });
        return new ContextMenu(open, delete);
    }

    private TableColumn<InterviewSummary, String> textColumn(String title, double width,
                                                            Function<InterviewSummary, String> value) {
        TableColumn<InterviewSummary, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setComparator(String.CASE_INSENSITIVE_ORDER);
        return size(column, width);
    }

    private TableColumn<InterviewSummary, Integer> numberColumn(String title, double width,
                                                               ToIntFunction<InterviewSummary> value) {
        TableColumn<InterviewSummary, Integer> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyIntegerWrapper(value.applyAsInt(cell.getValue())).asObject());
        column.setComparator(Comparator.naturalOrder());
        return size(column, width);
    }

    private TableColumn<InterviewSummary, Instant> dateColumn(String title, double width,
                                                             Function<InterviewSummary, Instant> value) {
        TableColumn<InterviewSummary, Instant> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setComparator(Comparator.naturalOrder());
        column.setCellFactory(cell -> new TableCell<>() {
            @Override
            protected void updateItem(Instant instant, boolean empty) {
                super.updateItem(instant, empty);
                setText(empty || instant == null ? null : Times.dateTime(instant));
            }
        });
        return size(column, width);
    }

    private <T> TableColumn<InterviewSummary, T> size(TableColumn<InterviewSummary, T> column, double width) {
        column.setPrefWidth(width);
        column.setReorderable(false);
        return column;
    }

    private void reload() {
        try {
            table.getItems().setAll(context.interviews().history(search.getText()));
            clearButton.setDisable(context.interviews().count() == 0);
        } catch (DataAccessException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
        }
        deleteButton.setDisable(table.getSelectionModel().getSelectedItem() == null);
    }

    private void openSelected() {
        InterviewSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected != null) {
            open(selected);
        }
    }

    private void open(InterviewSummary summary) {
        if (summary.status() == InterviewStatus.COMPLETED) {
            navigator.report(summary.id());
        } else {
            navigator.interview(summary.id());
        }
    }

    private void deleteSelected() {
        InterviewSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected != null) {
            delete(selected);
        }
    }

    private void delete(InterviewSummary summary) {
        boolean confirmed = Dialogs.confirm(Ui.window(root), "Удалить собеседование?",
                "Собеседование с «" + summary.candidateName() + "» от "
                        + Times.dateTime(summary.startedAt())
                        + " будет удалено вместе с оценками и комментариями. "
                        + "Вопросы и темы останутся в библиотеке.",
                "Удалить");
        if (!confirmed) {
            return;
        }
        try {
            context.interviews().delete(summary.id());
        } catch (ValidationException | DataAccessException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
            return;
        }
        navigator.toast("Собеседование удалено");
        reload();
    }

    private void clearHistory() {
        int total = context.interviews().count();
        if (total == 0) {
            return;
        }
        boolean confirmed = Dialogs.confirm(Ui.window(root), "Очистить историю?",
                "Будут удалены все собеседования (" + Format.interviews(total)
                        + ") вместе с оценками, комментариями и заметками. "
                        + "Вопросы и темы останутся в библиотеке. Действие необратимо.",
                "Очистить");
        if (!confirmed) {
            return;
        }
        try {
            context.interviews().deleteAllHistory();
        } catch (DataAccessException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
            return;
        }
        navigator.toast("История очищена");
        reload();
    }
}
