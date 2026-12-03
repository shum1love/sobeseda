package com.sobeseda.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Единственное соединение с SQLite на всё приложение: локальная база не требует пула,
 * а одна транзакция за раз упрощает согласованность оценок.
 */
public final class Database implements AutoCloseable {

    private final Connection connection;

    private Database(Connection connection) {
        this.connection = connection;
    }

    public static Database open(Path file) {
        Path absolute = file.toAbsolutePath();
        try {
            Path parent = absolute.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            throw new DataAccessException("Не удалось создать каталог для базы данных: " + absolute, e);
        }
        return connect("jdbc:sqlite:" + absolute, true);
    }

    public static Database openInMemory() {
        return connect("jdbc:sqlite::memory:", false);
    }

    private static Database connect(String url, boolean file) {
        try {
            Connection connection = DriverManager.getConnection(url);
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                if (file) {
                    statement.execute("PRAGMA journal_mode = WAL");
                }
            }
            return new Database(connection);
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось открыть базу данных", e);
        }
    }

    public Connection connection() {
        return connection;
    }

    public void inTransaction(Runnable work) {
        synchronized (connection) {
            boolean previousAutoCommit;
            try {
                previousAutoCommit = connection.getAutoCommit();
                connection.setAutoCommit(false);
            } catch (SQLException e) {
                throw new DataAccessException("Не удалось начать транзакцию", e);
            }
            try {
                work.run();
                connection.commit();
            } catch (SQLException e) {
                rollbackQuietly();
                throw new DataAccessException("Не удалось зафиксировать транзакцию", e);
            } catch (RuntimeException e) {
                rollbackQuietly();
                throw e;
            } finally {
                try {
                    connection.setAutoCommit(previousAutoCommit);
                } catch (SQLException ignored) {
                    // соединение уже непригодно: следующая операция сообщит об этом явно
                }
            }
        }
    }

    public <T> T inTransaction(Supplier<T> work) {
        AtomicReference<T> result = new AtomicReference<>();
        inTransaction(() -> result.set(work.get()));
        return result.get();
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // откат невозможен только вместе с уже потерянным соединением
        }
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось закрыть базу данных", e);
        }
    }
}
