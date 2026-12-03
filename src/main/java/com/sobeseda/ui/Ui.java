package com.sobeseda.ui;

import com.sobeseda.model.Difficulty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

public final class Ui {

    private Ui() {
    }

    public static Label text(String value, String... classes) {
        Label label = new Label(value);
        label.getStyleClass().addAll(classes);
        return label;
    }

    public static Label wrap(String value, String... classes) {
        Label label = text(value, classes);
        label.setWrapText(true);
        return label;
    }

    public static Button button(String value, String... classes) {
        Button button = new Button(value);
        button.getStyleClass().add("btn");
        button.getStyleClass().addAll(classes);
        return button;
    }

    public static VBox card(Node... children) {
        VBox box = new VBox(12, children);
        box.getStyleClass().add("card");
        return box;
    }

    public static HBox row(double spacing, Node... nodes) {
        HBox box = new HBox(spacing, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    public static Region grow() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        VBox.setVgrow(region, Priority.ALWAYS);
        return region;
    }

    public static ScrollPane scroll(Node content) {
        ScrollPane pane = new ScrollPane(content);
        pane.setFitToWidth(true);
        pane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        pane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        pane.getStyleClass().add("page-scroll");
        return pane;
    }

    public static Label chip(String value, String... modifiers) {
        Label chip = text(value, "chip");
        chip.getStyleClass().addAll(modifiers);
        return chip;
    }

    public static Label difficultyChip(Difficulty difficulty) {
        Label chip = chip(difficulty.label());
        applyDifficulty(chip, difficulty);
        return chip;
    }

    /** Перекрашивает существующий чип под сложность, не создавая новый узел. */
    public static void applyDifficulty(Label chip, Difficulty difficulty) {
        chip.setText(difficulty.label());
        chip.getStyleClass().removeAll("chip-junior", "chip-middle", "chip-senior");
        chip.getStyleClass().add("chip-" + difficulty.cssModifier());
    }

    public static ProgressBar bar(double ratio, String... modifiers) {
        ProgressBar bar = new ProgressBar(Math.max(0, Math.min(1, ratio)));
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.getStyleClass().addAll(modifiers);
        return bar;
    }

    /**
     * Сегментированный переключатель: активен ровно один вариант, повторный клик по активному
     * выбор не снимает. Значение {@code null} в списке допустимо (например, «Все»).
     */
    @SuppressWarnings("unchecked")
    public static <T> HBox segmented(List<T> values, Function<T, String> label, T selected,
                                     Consumer<T> onSelect) {
        HBox box = new HBox(2);
        box.getStyleClass().add("segmented");
        box.setAlignment(Pos.CENTER_LEFT);

        ToggleGroup group = new ToggleGroup();
        for (T value : values) {
            ToggleButton toggle = new ToggleButton(label.apply(value));
            toggle.setUserData(value);
            toggle.setToggleGroup(group);
            toggle.setSelected(Objects.equals(value, selected));
            box.getChildren().add(toggle);
        }
        group.selectedToggleProperty().addListener((observable, previous, current) -> {
            if (current == null) {
                if (previous != null) {
                    previous.setSelected(true);
                }
                return;
            }
            onSelect.accept((T) current.getUserData());
        });
        return box;
    }

    public static Node emptyState(String title, String hint, Node action) {
        Label hintLabel = wrap(hint, "muted");
        hintLabel.setMaxWidth(430);
        hintLabel.setAlignment(Pos.CENTER);
        hintLabel.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        VBox box = new VBox(10, text(title, "h3"), hintLabel);
        if (action != null) {
            box.getChildren().add(action);
        }
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("empty-state");
        return box;
    }

    public static HBox pageHeader(String title, String subtitle, Node... actions) {
        VBox titles = new VBox(4, text(title, "h1"));
        if (subtitle != null && !subtitle.isBlank()) {
            titles.getChildren().add(text(subtitle, "muted"));
        }
        HBox header = new HBox(12, titles, grow());
        header.setAlignment(Pos.CENTER_LEFT);
        if (actions.length > 0) {
            header.getChildren().addAll(actions);
        }
        return header;
    }

    public static void addClass(Node node, String cssClass) {
        if (!node.getStyleClass().contains(cssClass)) {
            node.getStyleClass().add(cssClass);
        }
    }

    public static void setClass(Node node, String cssClass, boolean enabled) {
        if (enabled) {
            addClass(node, cssClass);
        } else {
            node.getStyleClass().remove(cssClass);
        }
    }

    public static Window window(Node node) {
        return node.getScene() == null ? null : node.getScene().getWindow();
    }

    public static void onCardClick(Node card, Runnable action) {
        card.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
            Node node = event.getTarget() instanceof Node target ? target : null;
            while (node != null) {
                if (node instanceof Button) {
                    return;
                }
                node = node.getParent();
            }
            action.run();
        });
    }
}
