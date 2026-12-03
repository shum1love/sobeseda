package com.sobeseda.ui.view;

import com.sobeseda.AppContext;
import com.sobeseda.db.DataAccessException;
import com.sobeseda.model.InterviewStatus;
import com.sobeseda.model.InterviewSummary;
import com.sobeseda.ui.Format;
import com.sobeseda.ui.Navigator;
import com.sobeseda.ui.Ui;
import com.sobeseda.ui.dialog.Dialogs;
import com.sobeseda.util.Times;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.Node;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Function;

public final class HistoryView implements Page {

    private final AppContext context;
    private final Navigator navigator;
    private final VBox root = new VBox();
    private final TableView<InterviewSummary> table = new TableView<>();
    private final TextField search = new TextField();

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

        configureTable();

        root.getStyleClass().add("page");
        root.setSpacing(20);
        root.getChildren().addAll(
                Ui.pageHeader("История собеседований",
                        "Все собеседования с результатами. Двойной клик открывает отчёт", search),
                table);
        VBox.setVgrow(table, Priority.ALWAYS);
        reload();
    }

    private void configureTable() {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(Ui.text("Собеседований пока нет", "muted"));
        table.getColumns().setAll(List.of(
                column("Кандидат", 190, InterviewSummary::candidateName),
                column("Статус", 120, summary -> summary.status().label()),
                column("Тип", 130, summary -> summary.type().label()),
                column("Режим", 130, summary -> summary.mode().label()),
                column("Темы", 230, summary -> Format.truncate(summary.topicsLabel(), 60)),
                column("Дата", 150, summary -> Times.dateTime(summary.startedAt())),
                column("Вопросов", 95, summary -> String.valueOf(summary.total())),
                column("Зачёт", 85, summary -> String.valueOf(summary.pass())),
                column("Незачёт", 85, summary -> String.valueOf(summary.fail())),
                column("%", 70, summary -> Format.percent(summary.successPercent()))));

        table.setRowFactory(view -> {
            TableRow<InterviewSummary> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    open(row.getItem());
                }
            });
            return row;
        });
    }

    private TableColumn<InterviewSummary, String> column(String title, double width,
                                                         Function<InterviewSummary, String> value) {
        TableColumn<InterviewSummary, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        column.setSortable(false);
        column.setReorderable(false);
        return column;
    }

    private void reload() {
        try {
            table.getItems().setAll(context.interviews().history(search.getText()));
        } catch (DataAccessException e) {
            Dialogs.error(Ui.window(root), e.getMessage());
        }
    }

    private void open(InterviewSummary summary) {
        if (summary.status() == InterviewStatus.COMPLETED) {
            navigator.report(summary.id());
        } else {
            navigator.interview(summary.id());
        }
    }
}
