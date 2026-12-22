package com.taskflow;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SearchService {

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);
    private static final int LIMIT = 5;

    public record Hit(Task task, Double score) {
    }

    public record SearchResponse(String mode, List<Hit> results) {
    }

    private final TaskRepository tasks;
    private final EmbeddingClient client;
    private final EmbeddingStore store;

    public SearchService(TaskRepository tasks, EmbeddingClient client, EmbeddingStore store) {
        this.tasks = tasks;
        this.client = client;
        this.store = store;
    }

    public SearchResponse search(Long userId, String query) {
        List<Task> keywordMatches = tasks.searchByKeyword(userId, query);

        float[] queryVector;
        try {
            queryVector = client.embed(query, true);
        } catch (RuntimeException e) {
            log.warn("Falling back to keyword search: {}", e.getMessage());
            return new SearchResponse("keyword",
                    keywordMatches.stream().map(t -> new Hit(t, null)).toList());
        }

        List<Hit> hits = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (EmbeddingStore.Match match : store.findClosest(userId, queryVector, LIMIT)) {
            tasks.findByIdAndUserId(match.taskId(), userId).ifPresent(task -> {
                hits.add(new Hit(task, match.score()));
                seen.add(task.getId());
            });
        }
        // Tasks still waiting for an embedding can still be found by their words.
        for (Task task : keywordMatches) {
            if (seen.add(task.getId())) {
                hits.add(new Hit(task, null));
            }
        }
        return new SearchResponse("semantic", hits);
    }
}
