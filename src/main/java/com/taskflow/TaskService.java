package com.taskflow;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TaskService {

    private final TaskRepository repository;

    public TaskService(TaskRepository repository) {
        this.repository = repository;
    }

    public Task create(Long userId, String title, String description) {
        return repository.save(new Task(title, description, userId));
    }

    public List<Task> findAll(Long userId) {
        return repository.findByUserIdOrderByIdAsc(userId);
    }

    public Task findById(Long userId, Long id) {
        return repository.findByIdAndUserId(id,userId) //change
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    public Task update(Long userId, Long id, String title, String description) {
        Task task = findById(userId, id);
        task.setTitle(title);
        task.setDescription(description);
        return repository.save(task);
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
