package com.taskflow;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

// Runs once at startup, after Hibernate has created the tasks table.
@Component
public class EmbeddingSchema implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    public EmbeddingSchema(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("CREATE EXTENSION IF NOT EXISTS vector");
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS task_embeddings (
                    task_id   BIGINT PRIMARY KEY REFERENCES tasks(id) ON DELETE CASCADE,
                    embedding vector(768) NOT NULL
                )
                """);
    }
}
