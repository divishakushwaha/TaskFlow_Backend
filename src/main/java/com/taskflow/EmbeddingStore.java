package com.taskflow;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;

@Repository
public class EmbeddingStore {

    public record Match(Long taskId, double score) {
    }

    private final JdbcTemplate jdbc;

    public EmbeddingStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Saves only if the task still exists with the same text, so a slow reply
    // for old text cannot overwrite a newer edit.
    public void save(Task task, float[] vector) {
        jdbc.update("""
                INSERT INTO task_embeddings (task_id, embedding)
                SELECT id, CAST(? AS vector) FROM tasks
                WHERE id = ? AND title = ? AND description IS NOT DISTINCT FROM CAST(? AS varchar)
                ON CONFLICT (task_id) DO UPDATE SET embedding = EXCLUDED.embedding
                """, Arrays.toString(vector), task.getId(), task.getTitle(), task.getDescription());
    }

    public void delete(Long taskId) {
        jdbc.update("DELETE FROM task_embeddings WHERE task_id = ?", taskId);
    }

    public List<Long> findPendingTaskIds(int limit) {
        return jdbc.queryForList("""
                SELECT t.id FROM tasks t
                LEFT JOIN task_embeddings e ON e.task_id = t.id
                WHERE e.task_id IS NULL
                ORDER BY t.id DESC
                LIMIT ?
                """, Long.class, limit);
    }

    // <=> is pgvector's cosine distance: smaller means closer in meaning.
    public List<Match> findClosest(Long userId, float[] queryVector, int limit) {
        String vector = Arrays.toString(queryVector);
        return jdbc.query("""
                SELECT t.id, 1 - (e.embedding <=> CAST(? AS vector)) AS score
                FROM tasks t
                JOIN task_embeddings e ON e.task_id = t.id
                WHERE t.user_id = ?
                ORDER BY e.embedding <=> CAST(? AS vector)
                LIMIT ?
                """,
                (rs, rowNum) -> new Match(rs.getLong("id"), rs.getDouble("score")),
                vector, userId, vector, limit);
    }
}
