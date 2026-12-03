package com.sobeseda.ui.dialog;

import com.sobeseda.model.InterviewMode;
import com.sobeseda.ui.Ui;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/** Выбор режима собеседования с пояснением под переключателем. */
final class ModePicker {

    private final HBox modes;
    private final Label hint;
    private InterviewMode mode = InterviewMode.REVIEWER;

    ModePicker() {
        hint = Ui.text(mode.hint(), "small", "muted");
        modes = Ui.segmented(List.of(InterviewMode.values()), InterviewMode::label, mode, value -> {
            mode = value;
            hint.setText(value.hint());
        });
    }

    InterviewMode mode() {
        return mode;
    }

    VBox node() {
        return new VBox(8, Ui.text("Режим", "small", "muted"), modes, hint);
    }
}
