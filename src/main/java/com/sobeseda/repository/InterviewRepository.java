package com.sobeseda.repository;

import com.sobeseda.db.DataAccessException;
import com.sobeseda.db.Database;
import com.sobeseda.model.Difficulty;
import com.sobeseda.model.Interview;
import com.sobeseda.model.InterviewItem;
import com.sobeseda.model.InterviewMode;
import com.sobeseda.model.InterviewStatus;
import com.sobeseda.model.InterviewSummary;
import com.sobeseda.model.InterviewType;
import com.sobeseda.model.Verdict;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class InterviewRepository {

    private static final String SUMMARIES_SQL = """
            SELECT i.id, i.candidate_name, i.type, i.status, i.mode, i.topics_label, i.started_at, i.finished_at,
                   COUNT(ii.id) AS total,
                   COALESCE(SUM(CASE WHEN ii.verdict = 'PASS' THEN 1 ELSE 0 END), 0) AS pass_count,
                   COALESCE(SUM(CASE WHEN ii.verdict = 'FAIL' THEN 1 ELSE 0 END), 0) AS fail_count,
                   COALESCE(SUM(CASE WHEN ii.verdict = 'SKIP' THEN 1 ELSE 0 END), 0) AS skipped_count
            FROM interview i
            LEFT JOIN interview_item ii ON ii.interview_id = i.id
            GROUP BY i.id
            ORDER BY i.started_at DESC, i.id DESC
            """;

    private final Database database;

    public InterviewRepository(Database database) {
        this.database = database;
    }

    public long insertInterview(String candidateName, InterviewType type, InterviewStatus status,
                                InterviewMode mode, Long topicId, String topicsLabel, String note,
                                Instant startedAt) {
        String sql = """
                INSERT INTO interview(candidate_name, type, status, mode, topic_id, topics_label, note, started_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = database.connection()
                .prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, candidateName);
            statement.setString(2, type.name());
            statement.setString(3, status.name());
            statement.setString(4, mode.name());
            if (topicId == null) {
                statement.setNull(5, Types.INTEGER);
            } else {
                statement.setLong(5, topicId);
            }
            statement.setString(6, topicsLabel);
            statement.setString(7, note);
            statement.setString(8, startedAt.toString());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new DataAccessException("База данных не вернула идентификатор собеседования");
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось создать собеседование", e);
        }
    }

    public void insertInterviewTopic(long interviewId, Long topicId, String topicName,
                                     int requestedCount, int questionCount) {
        String sql = """
                INSERT INTO interview_topic(interview_id, topic_id, topic_name, requested_count, question_count)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setLong(1, interviewId);
            if (topicId == null) {
                statement.setNull(2, Types.INTEGER);
            } else {
                statement.setLong(2, topicId);
            }
            statement.setString(3, topicName);
            statement.setInt(4, requestedCount);
            statement.setInt(5, questionCount);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить состав тем собеседования", e);
        }
    }

    public long insertItem(long interviewId, Long questionId, Long topicId, int position, String topicName,
                           String questionText, String questionAnswer, Difficulty difficulty) {
        String sql = """
                INSERT INTO interview_item(interview_id, question_id, topic_id, position, topic_name,
                                           question_text, question_answer, difficulty)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = database.connection()
                .prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, interviewId);
            if (questionId == null) {
                statement.setNull(2, Types.INTEGER);
            } else {
                statement.setLong(2, questionId);
            }
            if (topicId == null) {
                statement.setNull(3, Types.INTEGER);
            } else {
                statement.setLong(3, topicId);
            }
            statement.setInt(4, position);
            statement.setString(5, topicName);
            statement.setString(6, questionText);
            statement.setString(7, questionAnswer);
            statement.setString(8, difficulty.name());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new DataAccessException("База данных не вернула идентификатор вопроса собеседования");
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить вопрос собеседования", e);
        }
    }

    public Optional<Interview> findById(long id) {
        String sql = """
                SELECT id, candidate_name, type, status, mode, topic_id, topics_label, note, started_at, finished_at
                FROM interview WHERE id = ?
                """;
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(map(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось загрузить собеседование", e);
        }
    }

    public List<InterviewItem> findItems(long interviewId) {
        String sql = """
                SELECT id, interview_id, question_id, topic_id, position, topic_name, question_text,
                       question_answer, difficulty, verdict, comment, answered_at
                FROM interview_item WHERE interview_id = ? ORDER BY position
                """;
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setLong(1, interviewId);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<InterviewItem> items = new ArrayList<>();
                while (resultSet.next()) {
                    items.add(mapItem(resultSet));
                }
                return items;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось загрузить вопросы собеседования", e);
        }
    }

    public void updateVerdict(long itemId, Verdict verdict, Instant answeredAt) {
        String sql = "UPDATE interview_item SET verdict = ?, answered_at = ? WHERE id = ?";
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setString(1, verdict.name());
            statement.setString(2, answeredAt.toString());
            statement.setLong(3, itemId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить оценку", e);
        }
    }

    public void updateComment(long itemId, String comment) {
        try (PreparedStatement statement = database.connection()
                .prepareStatement("UPDATE interview_item SET comment = ? WHERE id = ?")) {
            statement.setString(1, comment);
            statement.setLong(2, itemId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить комментарий", e);
        }
    }

    public void updateNote(long interviewId, String note) {
        try (PreparedStatement statement = database.connection()
                .prepareStatement("UPDATE interview SET note = ? WHERE id = ?")) {
            statement.setString(1, note);
            statement.setLong(2, interviewId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить заметку", e);
        }
    }

    public void complete(long interviewId, String note, Instant finishedAt) {
        String sql = "UPDATE interview SET status = ?, note = ?, finished_at = ? WHERE id = ?";
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setString(1, InterviewStatus.COMPLETED.name());
            statement.setString(2, note);
            statement.setString(3, finishedAt.toString());
            statement.setLong(4, interviewId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось завершить собеседование", e);
        }
    }

    public List<InterviewSummary> findSummaries() {
        try (Statement statement = database.connection().createStatement();
             ResultSet resultSet = statement.executeQuery(SUMMARIES_SQL)) {
            return readSummaries(resultSet);
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось загрузить историю собеседований", e);
        }
    }

    public List<InterviewSummary> findRecent(int limit) {
        String sql = SUMMARIES_SQL + " LIMIT ?";
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet resultSet = statement.executeQuery()) {
                return readSummaries(resultSet);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось загрузить последние собеседования", e);
        }
    }

    private List<InterviewSummary> readSummaries(ResultSet resultSet) throws SQLException {
        List<InterviewSummary> summaries = new ArrayList<>();
        while (resultSet.next()) {
            summaries.add(mapSummary(resultSet));
        }
        return summaries;
    }

    private InterviewSummary mapSummary(ResultSet resultSet) throws SQLException {
        return new InterviewSummary(
                resultSet.getLong("id"),
                resultSet.getString("candidate_name"),
                InterviewType.fromDb(resultSet.getString("type")),
                InterviewStatus.fromDb(resultSet.getString("status")),
                InterviewMode.fromDb(resultSet.getString("mode")),
                resultSet.getString("topics_label"),
                Instant.parse(resultSet.getString("started_at")),
                parseInstant(resultSet.getString("finished_at")),
                resultSet.getInt("total"),
                resultSet.getInt("pass_count"),
                resultSet.getInt("fail_count"),
                resultSet.getInt("skipped_count"));
    }

    public int countByStatus(InterviewStatus status) {
        try (PreparedStatement statement = database.connection()
                .prepareStatement("SELECT COUNT(*) FROM interview WHERE status = ?")) {
            statement.setString(1, status.name());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось посчитать собеседования", e);
        }
    }

    public int countByVerdict(Verdict verdict) {
        try (PreparedStatement statement = database.connection()
                .prepareStatement("SELECT COUNT(*) FROM interview_item WHERE verdict = ?")) {
            statement.setString(1, verdict.name());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось посчитать оценки", e);
        }
    }

    public void delete(long interviewId) {
        try (PreparedStatement statement = database.connection()
                .prepareStatement("DELETE FROM interview WHERE id = ?")) {
            statement.setLong(1, interviewId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось удалить собеседование", e);
        }
    }

    public int deleteAll() {
        int total = countAll();
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("DELETE FROM interview");
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось очистить историю собеседований", e);
        }
        return total;
    }

    public int countAll() {
        try (Statement statement = database.connection().createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM interview")) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось посчитать собеседования", e);
        }
    }

    private Interview map(ResultSet resultSet) throws SQLException {
        return new Interview(
                resultSet.getLong("id"),
                resultSet.getString("candidate_name"),
                InterviewType.fromDb(resultSet.getString("type")),
                InterviewStatus.fromDb(resultSet.getString("status")),
                InterviewMode.fromDb(resultSet.getString("mode")),
                nullableLong(resultSet, "topic_id"),
                resultSet.getString("topics_label"),
                resultSet.getString("note"),
                Instant.parse(resultSet.getString("started_at")),
                parseInstant(resultSet.getString("finished_at")));
    }

    private InterviewItem mapItem(ResultSet resultSet) throws SQLException {
        return new InterviewItem(
                resultSet.getLong("id"),
                resultSet.getLong("interview_id"),
                nullableLong(resultSet, "question_id"),
                nullableLong(resultSet, "topic_id"),
                resultSet.getInt("position"),
                resultSet.getString("topic_name"),
                resultSet.getString("question_text"),
                resultSet.getString("question_answer"),
                Difficulty.fromDb(resultSet.getString("difficulty")),
                Verdict.fromDb(resultSet.getString("verdict")),
                resultSet.getString("comment"),
                parseInstant(resultSet.getString("answered_at")));
    }

    private Long nullableLong(ResultSet resultSet, String column) throws SQLException {
        long value = resultSet.getLong(column);
        return resultSet.wasNull() ? null : value;
    }

    private Instant parseInstant(String value) {
        return value == null ? null : Instant.parse(value);
    }
}
