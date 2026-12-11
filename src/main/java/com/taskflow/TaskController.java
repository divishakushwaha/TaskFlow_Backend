package com.taskflow;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    public record TaskRequest(String title, String description) {
    }

    private final TaskService service;

    public TaskController(TaskService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Task create(@AuthenticationPrincipal Long userId, @RequestBody TaskRequest request) {
        return service.create(userId, request.title(), request.description());
    }

    @GetMapping
    public List<Task> list(@AuthenticationPrincipal Long userId) {
        return service.findAll(userId);
    }

    @GetMapping("/{id}")
    public Task get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.findById(userId, id);
    }

    @PutMapping("/{id}")
    public Task update(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                       @RequestBody TaskRequest request) {
        return service.update(userId, id, request.title(), request.description());
    }

    @PatchMapping("/{id}/complete")
    public Task complete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.complete(userId, id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        service.delete(userId, id);
    }
}
