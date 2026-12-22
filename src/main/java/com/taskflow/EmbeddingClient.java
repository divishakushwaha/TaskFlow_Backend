package com.taskflow;

// Turns text into a list of numbers. An interface, so tests can use a fake one.
public interface EmbeddingClient {
    float[] embed(String text, boolean isSearchQuery);
}
