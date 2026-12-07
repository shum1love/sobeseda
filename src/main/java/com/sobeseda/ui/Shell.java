package com.sobeseda.ui;

import com.sobeseda.AppContext;
import com.sobeseda.ui.dialog.Dialogs;
import com.sobeseda.ui.dialog.NewInterviewDialog;
import com.sobeseda.ui.view.DashboardView;
import com.sobeseda.ui.view.HistoryView;
import com.sobeseda.ui.view.InterviewRunView;
import com.sobeseda.ui.view.Page;
import com.sobeseda.ui.view.ReportView;
import com.sobeseda.ui.view.TopicDetailView;
import com.sobeseda.ui.view.TopicLibraryView;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.function.Supplier;

public final class Shell extends StackPane implements Navigator {

    private enum Section {
        DASHBOARD, LIBRARY, HISTORY
    }

    private final AppContext context;
    private final StackPane content = new StackPane();
    private final VBox toasts = new VBox(8);
    private final Button dashboardButton;
    private final Button libraryButton;
    private final Button historyButton;
    private Section section;

    public Shell(AppContext context) {
        this.context = context;
        getStyleClass().add("app-shell");

        dashboardButton = navButton("Обзор", Section.DASHBOARD);
        libraryButton = navButton("Библиотека", Section.LIBRARY);
        historyButton = navButton("История", Section.HISTORY);

        content.getStyleClass().add("content-area");

        BorderPane layout = new BorderPane();
        layout.setLeft(sidebar());
        layout.setCenter(content);

        toasts.setAlignment(Pos.BOTTOM_RIGHT);
        toasts.setPadding(new Insets(0, 24, 24, 0));
        toasts.setMouseTransparent(true);
        toasts.setPickOnBounds(false);
        toasts.setMaxWidth(Region.USE_PREF_SIZE);
        toasts.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(toasts, Pos.BOTTOM_RIGHT);

        getChildren().addAll(layout, toasts);
    }

    private VBox sidebar() {
        VBox brand = new VBox(2, Ui.text("Sobeseda", "brand-name"), Ui.text("Технические собеседования", "brand-sub"));

        VBox nav = new VBox(2, dashboardButton, libraryButton, historyButton);

        Button start = Ui.button("Начать собеседование", "btn-primary");
        start.setMaxWidth(Double.MAX_VALUE);
        start.setOnAction(event -> newFullInterview());

        VBox footer = new VBox(2, Ui.text("Данные хранятся локально", "small", "muted"),
                Ui.text("Sobeseda 1.0", "small", "muted"));

        VBox sidebar = new VBox(10, brand, Ui.text("РАЗДЕЛЫ", "nav-section"), nav, Ui.grow(), start, footer);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(236);
        sidebar.setMinWidth(236);
        sidebar.setMaxWidth(236);
        VBox.setVgrow(nav, Priority.NEVER);
        return sidebar;
    }

    private Button navButton(String label, Section target) {
        Button button = new Button(label);
        button.getStyleClass().add("nav-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setOnAction(event -> open(target));
        return button;
    }

    private void open(Section target) {
        switch (target) {
            case DASHBOARD -> show(() -> new DashboardView(context, this), target);
            case LIBRARY -> show(() -> new TopicLibraryView(context, this), target);
            case HISTORY -> show(() -> new HistoryView(context, this), target);
        }
    }

    private void show(Supplier<Page> page, Section target) {
        Node node;
        try {
            node = page.get().content();
        } catch (RuntimeException e) {
            Dialogs.error(window(), message(e));
            return;
        }
        content.getChildren().setAll(node);
        if (target != null) {
            section = target;
            setActive();
        }
        FadeTransition fade = new FadeTransition(Duration.millis(170), node);
        fade.setFromValue(0.35);
        fade.setToValue(1);
        fade.play();
    }

    private void setActive() {
        Ui.setClass(dashboardButton, "active", section == Section.DASHBOARD);
        Ui.setClass(libraryButton, "active", section == Section.LIBRARY);
        Ui.setClass(historyButton, "active", section == Section.HISTORY);
    }

    private String message(RuntimeException e) {
        return e.getMessage() == null ? "Не удалось открыть раздел" : e.getMessage();
    }

    private Window window() {
        return Ui.window(this);
    }

    @Override
    public void dashboard() {
        show(() -> new DashboardView(context, this), Section.DASHBOARD);
    }

    @Override
    public void library() {
        show(() -> new TopicLibraryView(context, this), Section.LIBRARY);
    }

    @Override
    public void topic(long topicId) {
        show(() -> new TopicDetailView(context, this, topicId), null);
    }

    @Override
    public void interview(long interviewId) {
        show(() -> new InterviewRunView(context, this, interviewId), null);
    }

    @Override
    public void history() {
        show(() -> new HistoryView(context, this), Section.HISTORY);
    }

    @Override
    public void report(long interviewId) {
        show(() -> new ReportView(context, this, interviewId), null);
    }

    @Override
    public void newFullInterview() {
        NewInterviewDialog.open(window(), context, this::interview);
    }

    @Override
    public void toast(String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        Label toast = new Label(message);
        toast.getStyleClass().add("toast");
        toast.setOpacity(0);
        toasts.getChildren().add(toast);
        while (toasts.getChildren().size() > 3) {
            toasts.getChildren().remove(0);
        }

        FadeTransition in = new FadeTransition(Duration.millis(160), toast);
        in.setToValue(1);
        PauseTransition pause = new PauseTransition(Duration.millis(2400));
        FadeTransition out = new FadeTransition(Duration.millis(260), toast);
        out.setToValue(0);
        out.setOnFinished(event -> toasts.getChildren().remove(toast));
        new SequentialTransition(in, pause, out).play();
    }
}
