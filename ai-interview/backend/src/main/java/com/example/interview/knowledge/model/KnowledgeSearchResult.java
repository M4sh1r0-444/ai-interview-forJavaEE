package com.example.interview.knowledge.model;

import java.util.List;

public record KnowledgeSearchResult(List<KnowledgeRetrievalHit> hits, List<String> formattedChunks,
                                    RetrievalType retrievalType, FallbackReason fallbackReason,
                                    long elapsedMs, String indexVersion, int candidateCount,
                                    int qualifiedCount, String fingerprintPrefix) {
    public KnowledgeSearchResult {
        hits = List.copyOf(hits);
        formattedChunks = List.copyOf(formattedChunks);
    }
}
