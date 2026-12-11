package com.example.interview.knowledge.model;

import java.util.*;
import java.util.function.Supplier;

/** CLI opt-in diagnostics; never contains query text, credentials or vectors. One instance per call. */
public final class RetrievalDiagnostics {
    private final Map<String, Double> timings = new LinkedHashMap<>();
    private List<VectorSearchHit> candidates = List.of();
    private List<KnowledgeRetrievalHit> vectorHits = List.of();

    public <T> T measure(String phase, Supplier<T> action) {
        long start = System.nanoTime();
        try { return action.get(); }
        finally { timings.merge(phase, (System.nanoTime() - start) / 1_000_000.0, Double::sum); }
    }
    public void candidates(List<VectorSearchHit> value) { candidates = List.copyOf(value); }
    public void vectorHits(List<KnowledgeRetrievalHit> value) { vectorHits = List.copyOf(value); }
    public List<VectorSearchHit> candidates() { return candidates; }
    public List<KnowledgeRetrievalHit> vectorHits() { return vectorHits; }
    public Map<String, Double> timings() { return Map.copyOf(timings); }
}
