package com.taskflow;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SearchApiTest extends ApiTestBase {

    @Autowired
    private EmbeddingWorker worker;

    @Autowired
    private JdbcTemplate jdbc;

    private void breakEmbeddings() {
        doThrow(new EmbeddingUnavailableException("down"))
                .when(embeddingClient).embed(anyString(), anyBoolean());
    }

    private int embeddingCount() {
        return jdbc.queryForObject("SELECT count(*) FROM task_embeddings", Integer.class);
    }

    @Test
    void search_ranksByMeaning_notSharedWords() throws Exception {
        String token = registerAndLogin("a@test.com");
        createTask(token, "Call mom");
        createTask(token, "Revise graphs");

        mockMvc.perform(get("/api/tasks/search").param("q", "exam prep")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("semantic"))
                .andExpect(jsonPath("$.results[0].task.title").value("Revise graphs"));
    }

    @Test
    void search_neverReturnsAnotherUsersTasks() throws Exception {
        String tokenA = registerAndLogin("a@test.com");
        String tokenB = registerAndLogin("b@test.com");
        createTask(tokenA, "Revise graphs");

        mockMvc.perform(get("/api/tasks/search").param("q", "exam prep")
                        .header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results.length()").value(0));
    }

    @Test
    void whenEmbeddingFails_taskStillSaves_andSearchFallsBackToKeywords() throws Exception {
        String token = registerAndLogin("a@test.com");
        breakEmbeddings();
        createTask(token, "Revise graphs"); // createTask expects 201

        mockMvc.perform(get("/api/tasks/search").param("q", "graphs")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("keyword"))
                .andExpect(jsonPath("$.results[0].task.title").value("Revise graphs"));
    }

    @Test
    void retryJob_embedsTasksThatWereMissed() throws Exception {
        String token = registerAndLogin("a@test.com");
        breakEmbeddings();
        createTask(token, "Revise graphs");
        assertEquals(0, embeddingCount());

        useFakeEmbeddings();
        worker.retryPending();

        assertEquals(1, embeddingCount());
    }

    @Test
    void editingATask_replacesItsEmbedding() throws Exception {
        String token = registerAndLogin("a@test.com");
        long id = createTask(token, "Revise graphs");
        createTask(token, "Water plants");

        mockMvc.perform(put("/api/tasks/" + id)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Call mom", "description", "tonight"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks/search").param("q", "family")
                        .header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.results[0].task.title").value("Call mom"));
        assertEquals(2, embeddingCount());
    }

    @Test
    void blankQuery_returns400() throws Exception {
        String token = registerAndLogin("a@test.com");

        mockMvc.perform(get("/api/tasks/search").param("q", "  ")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void searchWithoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/tasks/search").param("q", "exam"))
                .andExpect(status().isUnauthorized());
    }
}
