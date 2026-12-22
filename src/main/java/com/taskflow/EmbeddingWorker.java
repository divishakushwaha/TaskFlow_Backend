package com.taskflow;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class EmbeddingWorker {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingWorker.class);

    private final TaskRepository tasks;
    private final EmbeddingClient client;
    private final EmbeddingStore store;
    private final boolean async;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public EmbeddingWorker(TaskRepository tasks, EmbeddingClient client, EmbeddingStore store,
                           @Value("${app.embedding.async:true}") boolean async) {
        this.tasks = tasks;
        this.client = client;
        this.store = store;
        this.async = async;
    }

    public void embedLater(Long taskId) {
        if (async) {
            executor.execute(() -> embed(taskId));
        } else {
            embed(taskId);
        }
    }

    @Scheduled(initialDelayString = "${app.embedding.initial-delay-ms:30000}",
               fixedDelayString = "${app.embedding.retry-ms:600000}")
    public void retryPending() {
        for (Long taskId : store.findPendingTaskIds(10)) {
            if (!embed(taskId)) {
                break; // the API is probably down or out of quota: try again next round
            }
        }
    }

    // Never throws: a failed embedding must not affect the task itself.
    private boolean embed(Long taskId) {
        try {
            Task task = tasks.findById(taskId).orElse(null);
            if (task != null) {
                String text = task.getDescription() == null
                        ? task.getTitle()
                        : task.getTitle() + "\n" + task.getDescription();
                store.save(task, client.embed(text, false));
            }
            return true;
        } catch (RuntimeException e) {
            log.warn("Could not embed task {}: {}", taskId, e.getMessage());
            return false;
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
