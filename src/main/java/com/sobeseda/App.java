package com.sobeseda;

import com.sobeseda.db.Database;
import com.sobeseda.db.MigrationRunner;
import com.sobeseda.ui.Shell;
import com.sobeseda.ui.dialog.Dialogs;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.util.Objects;

public final class App extends Application {

    private Database database;

    @Override
    public void start(Stage stage) {
        try {
            database = Database.open(databasePath());
            new MigrationRunner().migrate(database);
        } catch (RuntimeException e) {
            Dialogs.error(null, e.getMessage() == null ? "Не удалось открыть базу данных" : e.getMessage());
            Platform.exit();
            return;
        }

        AppContext context = AppContext.create(database);
        Shell shell = new Shell(context);
        context.attachNavigator(shell);

        Scene scene = new Scene(shell, 1400, 880);
        scene.getStylesheets().add(Objects.requireNonNull(App.class.getResource("/ui/app.css")).toExternalForm());

        stage.setTitle("Sobeseda — менеджер технических собеседований");
        stage.setMinWidth(1180);
        stage.setMinHeight(760);
        stage.setScene(scene);
        stage.show();

        shell.dashboard();
    }

    private Path databasePath() {
        String override = System.getProperty("sobeseda.db");
        if (override == null) {
            override = System.getenv("SOBESEDA_DB");
        }
        if (override != null && !override.isBlank()) {
            return Path.of(override.trim());
        }
        return Path.of(System.getProperty("user.home"), ".sobeseda", "sobeseda.db");
    }

    @Override
    public void stop() {
        if (database != null) {
            database.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
