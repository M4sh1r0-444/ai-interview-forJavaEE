package com.example.interview.knowledge.model;

import java.util.UUID;
/**
 * 向量库返回的原始命中（公共契约 §5.4 payload 字段）。调用方必须用 chunkId 回查 MySQL
 * 校验岗位、状态、源版本及源 hash，不能直接信任 payload 中的启用状态。
 *
 * @param score Qdrant Cosine 相似度；全文检索结果不得伪造为 cosine
 */
public record VectorSearchHit(UUID pointId, long chunkId, long sourceVersion, String sourceHash,
                              int segmentNo, String title, String text, long positionId,
                              double score, String indexVersion, String embeddingFingerprint) {
}
