package com.example.interview.knowledge.embedding;

import com.example.interview.aiconfig.service.EmbeddingConfigService;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.EmbeddingProfile;
import com.example.interview.knowledge.config.RagSqlDeadline;
import lombok.RequiredArgsConstructor;

import java.util.List;

/** Resolves the persisted platform configuration at operation boundaries. */
@RequiredArgsConstructor
public class ConfiguredEmbeddingProvider implements EmbeddingProvider {
    private final EmbeddingConfigService configuration;

    public static EmbeddingProvider snapshot(EmbeddingProvider provider) {
        return provider instanceof ConfiguredEmbeddingProvider configured
                ? configured.configuration.snapshot() : provider;
    }

    public static EmbeddingProvider snapshot(EmbeddingProvider provider, Deadline deadline) {
        return provider instanceof ConfiguredEmbeddingProvider configured
                ? RagSqlDeadline.call(deadline, configured.configuration::snapshot) : provider;
    }

    @Override public float[] embedQuery(String text, Deadline deadline) {
        return configuration.snapshot().embedQuery(text, deadline);
    }
    @Override public List<float[]> embedDocuments(List<String> texts, Deadline deadline) {
        return configuration.snapshot().embedDocuments(texts, deadline);
    }
    @Override public EmbeddingProfile profile() { return configuration.snapshot().profile(); }
    @Override public boolean configured() { return configuration.snapshot().configured(); }
}
