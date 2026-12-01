package com.example.interview.knowledge.model;

/**
 * 物理 collection 的配置清单：维度、距离与 point 数。
 * 写入前用它校验既有 collection 是否与当前 Embedding profile 兼容（维度 = 模型维度、距离 = Cosine），
 * 不兼容时拒绝继续混写，不自动删除再建。
 */
public record IndexManifest(String collection, int dimensions, String distance, long points) {

    public static final String DISTANCE_COSINE = "Cosine";

    public boolean isCompatibleWith(int expectedDimensions) {
        return dimensions == expectedDimensions && DISTANCE_COSINE.equalsIgnoreCase(distance);
    }
}
