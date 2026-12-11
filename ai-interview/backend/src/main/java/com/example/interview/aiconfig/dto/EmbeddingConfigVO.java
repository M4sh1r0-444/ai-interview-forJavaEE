package com.example.interview.aiconfig.dto;

public record EmbeddingConfigVO(String apiUrl, String model, int dimensions, boolean hasApiKey,
                                String apiKeyMasked, String source, String fingerprint) {
}
