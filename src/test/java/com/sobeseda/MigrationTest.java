package com.sobeseda;

import com.sobeseda.db.Database;
import com.sobeseda.db.MigrationRunner;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationTest {

    private static final int LATEST_VERSION = 5;

    @Test
    void appliesSchemaOnceAndStaysIdempotent() throws SQLException {
        try (Database database = Database.openInMemory()) {
            MigrationRunner runner = new MigrationRunner();
            runner.migrate(database);
            assertEquals(LATEST_VERSION, runner.currentVersion(database));

            runner.migrate(database);
            assertEquals(LATEST_VERSION, runner.currentVersion(database));

            for (String table : List.of("topic", "question", "interview", "interview_topic", "interview_item")) {
                assertTrue(tableExists(database, table), "нет таблицы " + table);
            }
        }
    }

    @Test
    void enablesForeignKeys() throws SQLException {
        try (Database database = Database.openInMemory()) {
            new MigrationRunner().migrate(database);
            try (Statement statement = database.connection().createStatement();
                 ResultSet resultSet = statement.executeQuery("PRAGMA foreign_keys")) {
                assertTrue(resultSet.next());
                assertEquals(1, resultSet.getInt(1));
            }
        }
    }

    @Test
    void addsInterviewModeColumnWithReviewerDefault() throws SQLException {
        try (Database database = Database.openInMemory()) {
            new MigrationRunner().migrate(database);
            try (Statement statement = database.connection().createStatement();
                 ResultSet resultSet = statement.executeQuery("PRAGMA table_info(interview)")) {
                boolean found = false;
                while (resultSet.next()) {
                    if ("mode".equals(resultSet.getString("name"))) {
                        found = true;
                        assertEquals("'REVIEWER'", resultSet.getString("dflt_value"));
                    }
                }
                assertTrue(found, "в таблице interview нет колонки mode");
            }
        }
    }

    @Test
    void addsQuestionExternalIdForLibraryExchange() throws SQLException {
        try (Database database = Database.openInMemory()) {
            new MigrationRunner().migrate(database);
            assertTrue(columnExists(database, "question", "external_id"),
                    "в таблице question нет колонки external_id");
            try (Statement statement = database.connection().createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'idx_question_external'")) {
                assertTrue(resultSet.next(), "нет уникального индекса idx_question_external");
            }
        }
    }

    @Test
    void addsQuestionLibraryPositionColumn() throws SQLException {
        try (Database database = Database.openInMemory()) {
            new MigrationRunner().migrate(database);
            assertTrue(columnExists(database, "question", "library_position"),
                    "в таблице question нет колонки library_position");
        }
    }

    @Test
    void upgradesExistingVersionOneDatabase() throws SQLException, IOException {
        try (Database database = Database.openInMemory()) {
            applyVersionOne(database);
            seedInterviewItem(database);

            MigrationRunner runner = new MigrationRunner();
            runner.migrate(database);

            assertEquals(LATEST_VERSION, runner.currentVersion(database));
            try (Statement statement = database.connection().createStatement();
                 ResultSet resultSet = statement.executeQuery("PRAGMA table_info(interview)")) {
                boolean found = false;
                while (resultSet.next()) {
                    if ("mode".equals(resultSet.getString("name"))) {
                        found = true;
                    }
                }
                assertTrue(found, "миграция V2 не добавила колонку mode");
            }
            assertTrue(columnExists(database, "question", "external_id"),
                    "миграция V3 не добавила колонку external_id");
            assertTrue(columnExists(database, "question", "library_position"),
                    "миграция V4 не добавила колонку library_position");
            try (Statement statement = database.connection().createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT verdict, comment FROM interview_item WHERE id = 1")) {
                assertTrue(resultSet.next(), "миграция V5 не сохранила вопрос");
                assertEquals("PASS", resultSet.getString("verdict"));
                assertEquals("сохранённый комментарий", resultSet.getString("comment"));
            }
            try (Statement statement = database.connection().createStatement()) {
                statement.execute("""
                        UPDATE interview_item SET verdict = 'SKIP' WHERE id = 1
                        """);
            }
        }
    }

    @Test
    void rollsBackFailedTransaction() {
        try (Database database = Database.openInMemory()) {
            new MigrationRunner().migrate(database);
            IllegalStateException failure = assertThrows(IllegalStateException.class,
                    () -> database.inTransaction(() -> {
                        throw new IllegalStateException("сбой");
                    }));
            assertEquals("сбой", failure.getMessage());
        }
    }

    private void applyVersionOne(Database database) throws SQLException, IOException {
        String script;
        try (InputStream stream = MigrationTest.class.getResourceAsStream("/db/migration/V1__init.sql")) {
            assertTrue(stream != null, "не найден ресурс V1__init.sql");
            script = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (Statement statement = database.connection().createStatement()) {
            for (String sql : script.split(";")) {
                if (!sql.isBlank()) {
                    statement.execute(sql.trim());
                }
            }
            statement.execute("CREATE TABLE schema_version (version INTEGER PRIMARY KEY, applied_at TEXT NOT NULL)");
            statement.execute("INSERT INTO schema_version(version, applied_at) VALUES (1, '2026-01-01T00:00:00Z')");
        }
    }

    private void seedInterviewItem(Database database) throws SQLException {
        try (Statement statement = database.connection().createStatement()) {
            statement.execute("""
                    INSERT INTO interview(candidate_name, type, status, topics_label, started_at)
                    VALUES ('Кандидат', 'TOPIC', 'IN_PROGRESS', 'Java', '2026-01-01T00:00:00Z')
                    """);
            statement.execute("""
                    INSERT INTO interview_item(interview_id, position, topic_name, question_text, difficulty,
                                               verdict, comment)
                    SELECT id, 1, 'Java', 'Вопрос', 'MIDDLE', 'PASS', 'сохранённый комментарий'
                    FROM interview WHERE candidate_name = 'Кандидат'
                    """);
        }
    }

    private boolean columnExists(Database database, String table, String column) throws SQLException {
        try (Statement statement = database.connection().createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (resultSet.next()) {
                if (column.equals(resultSet.getString("name"))) {
                    return true;
                }
            }
            return false;
        }
    }

    private boolean tableExists(Database database, String name) throws SQLException {
        try (Statement statement = database.connection().createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "SELECT name FROM sqlite_master WHERE type = 'table' AND name = '" + name + "'")) {
            return resultSet.next();
        }
    }
}
