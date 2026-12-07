package com.sobeseda.repository;

import com.sobeseda.db.DataAccessException;
import com.sobeseda.db.Database;
import com.sobeseda.model.Difficulty;
import com.sobeseda.model.Question;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public final class QuestionRepository {

    private static final String SELECT = """
            SELECT id, external_id, topic_id, text, answer, notes, difficulty, tags, library_position,
                   created_at, updated_at
            FROM question
            """;

    private final Database database;

    public QuestionRepository(Database database) {
        this.database = database;
    }

    public List<Question> findByTopic(long topicId) {
        String sql = SELECT + """
                 WHERE topic_id = ?
                 ORDER BY CASE WHEN library_position IS NULL THEN 1 ELSE 0 END,
                          library_position, id
                 """;
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setLong(1, topicId);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<Question> questions = new ArrayList<>();
                while (resultSet.next()) {
                    questions.add(map(resultSet));
                }
                return questions;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось загрузить вопросы темы", e);
        }
    }

    public Optional<Question> findById(long id) {
        String sql = SELECT + " WHERE id = ?";
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(map(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось загрузить вопрос", e);
        }
    }

    public long insert(long topicId, String externalId, String text, String answer, String notes,
                       Difficulty difficulty, List<String> tags, Instant now) {
        String sql = """
                INSERT INTO question(topic_id, external_id, text, answer, notes, difficulty, tags,
                                     created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = database.connection()
                .prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, topicId);
            if (externalId == null) {
                statement.setNull(2, Types.VARCHAR);
            } else {
                statement.setString(2, externalId);
            }
            statement.setString(3, text);
            statement.setString(4, answer);
            statement.setString(5, notes);
            statement.setString(6, difficulty.name());
            statement.setString(7, String.join(", ", tags));
            statement.setString(8, now.toString());
            statement.setString(9, now.toString());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new DataAccessException("База данных не вернула идентификатор вопроса");
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить вопрос", e);
        }
    }

    public void update(long id, String text, String answer, String notes,
                       Difficulty difficulty, List<String> tags, Instant now) {
        String sql = """
                UPDATE question
                SET text = ?, answer = ?, notes = ?, difficulty = ?, tags = ?, updated_at = ?
                WHERE id = ?
                """;
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setString(1, text);
            statement.setString(2, answer);
            statement.setString(3, notes);
            statement.setString(4, difficulty.name());
            statement.setString(5, String.join(", ", tags));
            statement.setString(6, now.toString());
            statement.setLong(7, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось изменить вопрос", e);
        }
    }

    public void delete(long id) {
        try (PreparedStatement statement = database.connection()
                .prepareStatement("DELETE FROM question WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось удалить вопрос", e);
        }
    }

    public void setExternalId(long id, String externalId) {
        try (PreparedStatement statement = database.connection()
                .prepareStatement("UPDATE question SET external_id = ? WHERE id = ?")) {
            statement.setString(1, externalId);
            statement.setLong(2, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить идентификатор вопроса для обмена", e);
        }
    }

    public void setLibraryPosition(long id, int position) {
        try (PreparedStatement statement = database.connection()
                .prepareStatement("UPDATE question SET library_position = ? WHERE id = ?")) {
            statement.setInt(1, position);
            statement.setLong(2, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить порядок вопроса в библиотеке", e);
        }
    }

    public List<Question> findAll() {
        try (Statement statement = database.connection().createStatement();
             ResultSet resultSet = statement.executeQuery(SELECT + """
                     ORDER BY topic_id,
                              CASE WHEN library_position IS NULL THEN 1 ELSE 0 END,
                              library_position, id
                     """)) {
            List<Question> questions = new ArrayList<>();
            while (resultSet.next()) {
                questions.add(map(resultSet));
            }
            return questions;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось загрузить вопросы", e);
        }
    }

    public int countAll() {
        try (Statement statement = database.connection().createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM question")) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось посчитать вопросы", e);
        }
    }

    public boolean existsWithText(long topicId, String text, Long excludeId) {
        String sql = "SELECT id, text FROM question WHERE topic_id = ?";
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setLong(1, topicId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    if (excludeId != null && excludeId == resultSet.getLong("id")) {
                        continue;
                    }
                    if (resultSet.getString("text").trim().equalsIgnoreCase(text.trim())) {
                        return true;
                    }
                }
                return false;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось проверить текст вопроса", e);
        }
    }

    private Question map(ResultSet resultSet) throws SQLException {
        Integer libraryPosition = resultSet.getObject("library_position") == null
                ? null
                : resultSet.getInt("library_position");
        return new Question(
                resultSet.getLong("id"),
                resultSet.getString("external_id"),
                resultSet.getLong("topic_id"),
                resultSet.getString("text"),
                resultSet.getString("answer"),
                resultSet.getString("notes"),
                Difficulty.fromDb(resultSet.getString("difficulty")),
                parseTags(resultSet.getString("tags")),
                libraryPosition,
                Instant.parse(resultSet.getString("created_at")),
                Instant.parse(resultSet.getString("updated_at")));
    }

    private List<String> parseTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .toList();
    }
}
