package com.example.interview.knowledge.model;

public record KnowledgeRetrievalHit(long chunkId, long sourceVersion, int segmentNo, String title,
                                    String text, Double score, RetrievalType retrievalType, String indexVersion) {
}
