package com.example.interview.knowledge.model;

import java.util.UUID;

/**
 * 对账时从 Qdrant 读回的 point 元数据（scroll，不含向量）。
 * payload 缺失关键字段的 point 一律视为过期，不能当作有效索引。
 */
public record PointMeta(UUID id, long chunkId, long sourceVersion, String sourceHash, int segmentNo,
                        String indexVersion, String embeddingFingerprint, Long positionId, String status, String segmentText) {

    public boolean isComplete() {
        return sourceHash != null && indexVersion != null && embeddingFingerprint != null
                && positionId != null && status != null && segmentText != null;
    }
}
