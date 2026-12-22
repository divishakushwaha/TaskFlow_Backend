package com.taskflow;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    // The description limit matches the database column (varchar 255).
    public record TaskRequest(
            @NotBlank(message = "Title is required")
            @Size(max = 100, message = "Title must be at most 100 characters")
            String title,

            @Size(max = 255, message = "Description must be at most 255 characters")
            String description) {
    }

    private final TaskService service;

    private final SearchService searchService;

    public TaskController(TaskService service, SearchService searchService) {
        this.service = service;
        this.searchService = searchService;
    }

    @GetMapping("/search")
    public SearchService.SearchResponse search(@AuthenticationPrincipal Long userId,
                                               @RequestParam("q") String query) {
        if (query.isBlank() || query.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Search text must be 1 to 200 characters");
        }
        return searchService.search(userId, query.trim());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Task create(@AuthenticationPrincipal Long userId, @Valid @RequestBody TaskRequest request) {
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
                       @Valid @RequestBody TaskRequest request) {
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
