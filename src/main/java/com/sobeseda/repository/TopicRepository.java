package com.sobeseda.repository;

import com.sobeseda.db.DataAccessException;
import com.sobeseda.db.Database;
import com.sobeseda.model.Topic;
import com.sobeseda.model.TopicListItem;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class TopicRepository {

    private static final String LIBRARY_SQL = """
            SELECT t.id, t.name, t.description,
                   (SELECT COUNT(*) FROM question q WHERE q.topic_id = t.id) AS question_count,
                   (SELECT COUNT(*) FROM interview_item ii
                     WHERE ii.topic_id = t.id AND ii.verdict = 'PASS') AS pass_count,
                   (SELECT COUNT(*) FROM interview_item ii
                     WHERE ii.topic_id = t.id AND ii.verdict = 'FAIL') AS fail_count
            FROM topic t
            """;

    private final Database database;

    public TopicRepository(Database database) {
        this.database = database;
    }

    public List<TopicListItem> findAllWithStats() {
        try (Statement statement = database.connection().createStatement();
             ResultSet resultSet = statement.executeQuery(LIBRARY_SQL)) {
            List<TopicListItem> topics = new ArrayList<>();
            while (resultSet.next()) {
                topics.add(mapListItem(resultSet));
            }
            return topics;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось загрузить темы", e);
        }
    }

    public Optional<TopicListItem> findListItem(long id) {
        String sql = LIBRARY_SQL + " WHERE t.id = ?";
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapListItem(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось загрузить тему", e);
        }
    }

    public Optional<Topic> findById(long id) {
        String sql = "SELECT id, name, description, created_at, updated_at FROM topic WHERE id = ?";
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapTopic(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось загрузить тему", e);
        }
    }

    public long insert(String name, String description, Instant now) {
        String sql = "INSERT INTO topic(name, description, created_at, updated_at) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = database.connection()
                .prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, description);
            statement.setString(3, now.toString());
            statement.setString(4, now.toString());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new DataAccessException("База данных не вернула идентификатор темы");
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить тему", e);
        }
    }

    public void update(long id, String name, String description, Instant now) {
        String sql = "UPDATE topic SET name = ?, description = ?, updated_at = ? WHERE id = ?";
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, description);
            statement.setString(3, now.toString());
            statement.setLong(4, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось изменить тему", e);
        }
    }

    public void delete(long id) {
        try (PreparedStatement statement = database.connection().prepareStatement("DELETE FROM topic WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось удалить тему", e);
        }
    }

    public boolean existsWithName(String name, Long excludeId) {
        String sql = "SELECT id, name FROM topic";
        try (Statement statement = database.connection().createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                long id = resultSet.getLong("id");
                if (excludeId != null && excludeId == id) {
                    continue;
                }
                if (resultSet.getString("name").equalsIgnoreCase(name)) {
                    return true;
                }
            }
            return false;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось проверить название темы", e);
        }
    }

    public int count() {
        try (Statement statement = database.connection().createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM topic")) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось посчитать темы", e);
        }
    }

    private TopicListItem mapListItem(ResultSet resultSet) throws SQLException {
        return new TopicListItem(
                resultSet.getLong("id"),
                resultSet.getString("name"),
                resultSet.getString("description"),
                resultSet.getInt("question_count"),
                resultSet.getInt("pass_count"),
                resultSet.getInt("fail_count"));
    }

    private Topic mapTopic(ResultSet resultSet) throws SQLException {
        return new Topic(
                resultSet.getLong("id"),
                resultSet.getString("name"),
                resultSet.getString("description"),
                Instant.parse(resultSet.getString("created_at")),
                Instant.parse(resultSet.getString("updated_at")));
    }
}
