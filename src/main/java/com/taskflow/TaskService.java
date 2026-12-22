package com.taskflow;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TaskService {

    private final TaskRepository repository;

    private final EmbeddingWorker embeddingWorker;
    private final EmbeddingStore embeddingStore;

    public TaskService(TaskRepository repository, EmbeddingWorker embeddingWorker,
                       EmbeddingStore embeddingStore) {
        this.repository = repository;
        this.embeddingWorker = embeddingWorker;
        this.embeddingStore = embeddingStore;
    }

    public Task create(Long userId, String title, String description) {
        Task saved = repository.save(new Task(title, description, userId));
        embeddingWorker.embedLater(saved.getId()); // the task is already safe at this point
        return saved;
    }

    public List<Task> findAll(Long userId) {
        return repository.findByUserIdOrderByIdAsc(userId);
    }

    // The ownership rule lives here: a task that exists but belongs to someone else
    // is reported as "not found", so we never reveal that it exists.
    public Task findById(Long userId, Long id) {
        return repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    public Task update(Long userId, Long id, String title, String description) {
        Task task = findById(userId, id);
        task.setTitle(title);
        task.setDescription(description);
        Task saved = repository.save(task);
        embeddingStore.delete(id); // the old embedding describes the old text
        embeddingWorker.embedLater(id);
        return saved;
    }

    public Task complete(Long userId, Long id) {
        Task task = findById(userId, id);
        task.setCompleted(true);
        return repository.save(task);
    }

    public void delete(Long userId, Long id) {
        Task task = findById(userId, id);
        repository.delete(task);
    }
}
