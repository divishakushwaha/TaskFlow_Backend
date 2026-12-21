package com.taskflow;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskApiTest extends ApiTestBase {

    @Test
    void createTask_returns201_withOwnerHiddenFromTheResponse() throws Exception {
        String token = registerAndLogin("a@test.com");

        mockMvc.perform(post("/api/tasks")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Learn Spring", "description", "controllers"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Learn Spring"))
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.userId").doesNotExist());
    }

    @Test
    void createTask_blankTitle_returns400_withFieldError() throws Exception {
        String token = registerAndLogin("a@test.com");

        mockMvc.perform(post("/api/tasks")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "   ", "description", "x"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("Title is required"));
    }

    @Test
    void createTask_missingTitle_returns400() throws Exception {
        String token = registerAndLogin("a@test.com");

        mockMvc.perform(post("/api/tasks")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("description", "no title here"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTask_malformedJson_returns400() throws Exception {
        String token = registerAndLogin("a@test.com");

        mockMvc.perform(post("/api/tasks")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{this is not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listTasks_returnsOnlyTheCallersTasks() throws Exception {
        String tokenA = registerAndLogin("a@test.com");
        String tokenB = registerAndLogin("b@test.com");
        createTask(tokenA, "A's task");
        createTask(tokenB, "B's task");

        mockMvc.perform(get("/api/tasks").header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("A's task"));
    }

    @Test
    void getTask_ownedBySomeoneElse_returns404() throws Exception {
        String tokenA = registerAndLogin("a@test.com");
        String tokenB = registerAndLogin("b@test.com");
        long taskId = createTask(tokenA, "A's private task");

        mockMvc.perform(get("/api/tasks/" + taskId).header("Authorization", bearer(tokenB)))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateTask_ownedBySomeoneElse_returns404_andLeavesItUnchanged() throws Exception {
        String tokenA = registerAndLogin("a@test.com");
        String tokenB = registerAndLogin("b@test.com");
        long taskId = createTask(tokenA, "Original title");

        mockMvc.perform(put("/api/tasks/" + taskId)
                        .header("Authorization", bearer(tokenB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Hijacked", "description", "x"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/tasks/" + taskId).header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Original title"));
    }

    @Test
    void deleteTask_ownedBySomeoneElse_returns404_andTheTaskSurvives() throws Exception {
        String tokenA = registerAndLogin("a@test.com");
        String tokenB = registerAndLogin("b@test.com");
        long taskId = createTask(tokenA, "Keep me");

        mockMvc.perform(delete("/api/tasks/" + taskId).header("Authorization", bearer(tokenB)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/tasks/" + taskId).header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk());
    }

    @Test
    void completeTask_marksItCompleted() throws Exception {
        String token = registerAndLogin("a@test.com");
        long taskId = createTask(token, "Finish me");

        mockMvc.perform(patch("/api/tasks/" + taskId + "/complete").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));
    }

    @Test
    void deleteTask_returns204_thenGetReturns404() throws Exception {
        String token = registerAndLogin("a@test.com");
        long taskId = createTask(token, "Delete me");

        mockMvc.perform(delete("/api/tasks/" + taskId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + taskId).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void getTask_unknownId_returns404_withMessage() throws Exception {
        String token = registerAndLogin("a@test.com");

        mockMvc.perform(get("/api/tasks/99999").header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Task 99999 not found"));
    }
}
