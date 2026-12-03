package com.sobeseda.ui.dialog;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

public final class Dialogs {

    private Dialogs() {
    }

    public static void style(DialogPane pane) {
        if (!pane.getStyleClass().contains("app-dialog")) {
            pane.getStyleClass().add("app-dialog");
        }
        String css = Dialogs.class.getResource("/ui/app.css") == null
                ? null
                : Dialogs.class.getResource("/ui/app.css").toExternalForm();
        if (css != null && !pane.getStylesheets().contains(css)) {
            pane.getStylesheets().add(css);
        }
    }

    public static void styleButtons(Dialog<?> dialog, ButtonType... primary) {
        DialogPane pane = dialog.getDialogPane();
        for (ButtonType type : pane.getButtonTypes()) {
            Node node = pane.lookupButton(type);
            if (node == null) {
                continue;
            }
            if (!node.getStyleClass().contains("btn")) {
                node.getStyleClass().add("btn");
            }
            boolean highlighted = type.getButtonData() == ButtonBar.ButtonData.OK_DONE
                    || type.getButtonData() == ButtonBar.ButtonData.YES;
            for (ButtonType candidate : primary) {
                if (candidate.equals(type)) {
                    highlighted = true;
                }
            }
            if (highlighted) {
                node.getStyleClass().remove("btn-ghost");
                if (!node.getStyleClass().contains("btn-primary")) {
                    node.getStyleClass().add("btn-primary");
                }
            } else {
                node.getStyleClass().remove("btn-primary");
                if (!node.getStyleClass().contains("btn-ghost")) {
                    node.getStyleClass().add("btn-ghost");
                }
            }
        }
    }

    public static VBox field(String caption, Node input) {
        Label label = new Label(caption);
        label.getStyleClass().addAll("small", "muted");
        return new VBox(6, label, input);
    }

    public static Label inlineError() {
        Label error = new Label();
        error.getStyleClass().add("form-error");
        error.setWrapText(true);
        error.setVisible(false);
        error.setManaged(false);
        return error;
    }

    public static void inlineError(Label error, String message) {
        boolean visible = message != null && !message.isBlank();
        error.setText(visible ? message : "");
        error.setVisible(visible);
        error.setManaged(visible);
    }

    public static void prepare(Dialog<?> dialog, Window owner, String title, String header, Node content) {
        DialogPane pane = dialog.getDialogPane();
        style(pane);
        dialog.setTitle(title);
        if (header != null) {
            pane.setHeaderText(header);
        }
        pane.setContent(content);
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setResizable(true);
    }

    public static void error(Window owner, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText("Не удалось выполнить действие");
        alert.setContentText(message == null || message.isBlank() ? "Неизвестная ошибка" : message);
        if (owner != null) {
            alert.initOwner(owner);
        }
        style(alert.getDialogPane());
        styleButtons(alert);
        alert.showAndWait();
    }

    public static void info(Window owner, String title, String message) {
        ButtonType close = new ButtonType("Понятно", ButtonBar.ButtonData.OK_DONE);
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.getButtonTypes().setAll(close);
        if (owner != null) {
            alert.initOwner(owner);
        }
        style(alert.getDialogPane());
        styleButtons(alert, close);
        alert.showAndWait();
    }

    public static boolean confirm(Window owner, String title, String message, String confirmText) {
        ButtonType confirm = new ButtonType(confirmText, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
        Dialog<ButtonType> dialog = new Dialog<>();
        Label text = new Label(message);
        text.setWrapText(true);
        text.setMaxWidth(470);
        prepare(dialog, owner, title, null, text);
        dialog.getDialogPane().getButtonTypes().setAll(cancel, confirm);
        styleButtons(dialog, confirm);
        return dialog.showAndWait().filter(confirm::equals).isPresent();
    }

    public static void focusLater(Node node) {
        Platform.runLater(node::requestFocus);
    }
}
