package com.sobeseda.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;

public final class MigrationRunner {

    private record Migration(int version, String resource) {
    }

    private static final List<Migration> MIGRATIONS = List.of(
            new Migration(1, "/db/migration/V1__init.sql"),
            new Migration(2, "/db/migration/V2__interview_mode.sql"),
            new Migration(3, "/db/migration/V3__question_external_id.sql"),
            new Migration(4, "/db/migration/V4__question_library_position.sql"),
            new Migration(5, "/db/migration/V5__skipped_interview_items.sql")
    );

    public void migrate(Database database) {
        createVersionTable(database);
        int current = currentVersion(database);
        for (Migration migration : MIGRATIONS) {
            if (migration.version() > current) {
                apply(database, migration);
            }
        }
    }

    public int currentVersion(Database database) {
        try (Statement statement = database.connection().createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось прочитать версию схемы", e);
        }
    }

    private void createVersionTable(Database database) {
        try (Statement statement = database.connection().createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS schema_version (
                        version    INTEGER PRIMARY KEY,
                        applied_at TEXT NOT NULL
                    )""");
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось создать таблицу версий схемы", e);
        }
    }

    private void apply(Database database, Migration migration) {
        String script = readResource(migration.resource());
        database.inTransaction(() -> {
            try (Statement statement = database.connection().createStatement()) {
                for (String sql : script.split(";")) {
                    String trimmed = sql.trim();
                    if (!trimmed.isEmpty()) {
                        statement.execute(trimmed);
                    }
                }
            } catch (SQLException e) {
                throw new DataAccessException("Не удалось применить миграцию V" + migration.version(), e);
            }
            try (PreparedStatement insert = database.connection()
                    .prepareStatement("INSERT INTO schema_version(version, applied_at) VALUES (?, ?)")) {
                insert.setInt(1, migration.version());
                insert.setString(2, Instant.now().toString());
                insert.executeUpdate();
            } catch (SQLException e) {
                throw new DataAccessException("Не удалось зафиксировать версию миграции V" + migration.version(), e);
            }
        });
    }

    private String readResource(String resource) {
        try (InputStream stream = MigrationRunner.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalStateException("Не найден ресурс миграции: " + resource);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataAccessException("Не удалось прочитать миграцию " + resource, e);
        }
    }
}
