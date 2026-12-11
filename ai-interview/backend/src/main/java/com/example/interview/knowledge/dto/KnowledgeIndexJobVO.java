package com.example.interview.knowledge.dto;

import java.util.List;

public record KnowledgeIndexJobVO(long jobId, String jobType, String status, boolean scanCompleted,
        long total, long pending, long running, long retryWait, long succeeded, long failed, long skipped,
        String targetCollection, String indexVersion, String errorCode, String errorSummary,
        int manualRetryCount, List<SkippedSource> skippedSources) {
    public record SkippedSource(long chunkId, long sourceVersion, String reason) {}
}
