package com.example.interview.knowledge.model;

import java.util.Map;
import java.util.UUID;

/**
 * 待写入向量库的一个 point（公共契约 §5.4）。
 *
 * @param id      稳定 UUID：由 indexVersion|chunkId|sourceVersion|sourceHash|segmentNo 确定
 * @param vector  与 Embedding profile 维度一致的向量
 * @param payload chunk_id / source_version / source_hash / segment_no / segment_text / title /
 *                position_id / skill_tags / status / index_version / embedding_fingerprint
 */
public record VectorPoint(UUID id, float[] vector, Map<String, Object> payload) {

    public VectorPoint {
        payload = Map.copyOf(payload);
    }
}
