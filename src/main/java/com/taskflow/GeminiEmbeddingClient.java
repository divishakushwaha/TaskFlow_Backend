package com.taskflow;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
public class GeminiEmbeddingClient implements EmbeddingClient {

    static final int DIMENSIONS = 768;
    private static final String MODEL = "gemini-embedding-001";

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Vector(float[] values) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record EmbedResponse(Vector embedding) {
    }

    private final RestClient restClient;
    private final String apiKey;
    private final int dailyLimit;

    private LocalDate day = LocalDate.now();
    private int callsToday = 0;

    public GeminiEmbeddingClient(RestClient.Builder builder,
                                 @Value("${app.embedding.api-key:}") String apiKey,
                                 @Value("${app.embedding.daily-limit:500}") int dailyLimit) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        this.restClient = builder
                .baseUrl("https://generativelanguage.googleapis.com/v1beta")
                .requestFactory(factory)
                .build();
        this.apiKey = apiKey;
        this.dailyLimit = dailyLimit;
    }

    @Override
    public float[] embed(String text, boolean isSearchQuery) {
        if (apiKey.isBlank()) {
            throw new EmbeddingUnavailableException("GEMINI_API_KEY is not set");
        }
        countCall();

        Map<String, Object> body = Map.of(
                "model", "models/" + MODEL,
                "content", Map.of("parts", List.of(Map.of("text", text))),
                "taskType", isSearchQuery ? "RETRIEVAL_QUERY" : "RETRIEVAL_DOCUMENT",
                "outputDimensionality", DIMENSIONS);

        EmbedResponse response = restClient.post()
                .uri("/models/" + MODEL + ":embedContent")
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(EmbedResponse.class);

        if (response == null || response.embedding() == null
                || response.embedding().values() == null
                || response.embedding().values().length != DIMENSIONS) {
            throw new EmbeddingUnavailableException("Unexpected response from the embedding API");
        }
        return response.embedding().values();
    }

    // Protects the free quota: after the limit, search falls back to keywords until tomorrow.
    private synchronized void countCall() {
        LocalDate today = LocalDate.now();
        if (!today.equals(day)) {
            day = today;
            callsToday = 0;
        }
        if (callsToday >= dailyLimit) {
            throw new EmbeddingUnavailableException("Daily embedding limit reached");
        }
        callsToday++;
    }
}
