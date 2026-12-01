package com.example.interview.knowledge.model;

import com.example.interview.common.util.JsonUtils;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 共享索引的 Embedding profile（公共契约 §4 fingerprint 规则）。
 *
 * <p>fingerprint 是不含密钥的规范 JSON 的 SHA-256：服务提供方标识、模型名、维度、
 * 查询模板版本、文档模板版本、规范化规则版本、切分规则版本（键按字典序、无空白）。
 * {@code index_version} 是可读发布名，fingerprint 是严格兼容标识：模型或模板变化必须
 * 产生新 fingerprint 并写入新 collection，不能仅因维度相同就混用向量。</p>
 *
 * @param providerId      提供方标识（api-url 的 host，不含路径与查询串，绝不包含 Key）
 * @param batchSize       单次请求条数上限，仅作记录；批大小不改变向量，不参与 fingerprint
 */
public record EmbeddingProfile(String providerId, String model, int dimensions, int batchSize,
                               String queryTemplateVersion, String documentTemplateVersion,
                               String normalizationVersion, String chunkingVersion,
                               String fingerprint) {

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    /** 构造并计算 fingerprint（调用方保证各版本号非空）。 */
    public static EmbeddingProfile of(String providerId, String model, int dimensions, int batchSize,
                                      String queryTemplateVersion, String documentTemplateVersion,
                                      String normalizationVersion, String chunkingVersion) {
        Map<String, Object> canonical = new java.util.TreeMap<>();
        canonical.put("providerId", providerId);
        canonical.put("model", model);
        canonical.put("dimensions", dimensions);
        canonical.put("queryTemplateVersion", queryTemplateVersion);
        canonical.put("documentTemplateVersion", documentTemplateVersion);
        canonical.put("normalizationVersion", normalizationVersion);
        canonical.put("chunkingVersion", chunkingVersion);
        return new EmbeddingProfile(providerId, model, dimensions, batchSize,
                queryTemplateVersion, documentTemplateVersion, normalizationVersion, chunkingVersion,
                sha256Hex(JsonUtils.toJson(canonical)));
    }

    /** 不含凭据的快照，可落库到 knowledge_index_job.embedding_profile_json。 */
    public Map<String, Object> toSnapshot() {
        Map<String, Object> snap = new java.util.TreeMap<>();
        snap.put("providerId", providerId);
        snap.put("model", model);
        snap.put("dimensions", dimensions);
        snap.put("batchSize", batchSize);
        snap.put("queryTemplateVersion", queryTemplateVersion);
        snap.put("documentTemplateVersion", documentTemplateVersion);
        snap.put("normalizationVersion", normalizationVersion);
        snap.put("chunkingVersion", chunkingVersion);
        snap.put("fingerprint", fingerprint);
        return snap;
    }

    /** UUID v5（RFC 4122 name-based，SHA-1）：由命名空间与名称确定，重跑一致。 */
    public static UUID nameBasedUuid(UUID namespace, String name) {
        byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buf = ByteBuffer.allocate(16 + nameBytes.length);
        buf.putLong(namespace.getMostSignificantBits());
        buf.putLong(namespace.getLeastSignificantBits());
        buf.put(nameBytes);
        byte[] bytes = digest("SHA-1", buf.array());
        bytes[6] &= 0x0f;   // version 5
        bytes[6] |= 0x50;
        bytes[8] &= 0x3f;   // IETF 变体
        bytes[8] |= (byte) 0x80;
        ByteBuffer out = ByteBuffer.wrap(bytes);
        return new UUID(out.getLong(), out.getLong());
    }

    private static String sha256Hex(String input) {
        byte[] digest = digest("SHA-256", input.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            sb.append(HEX[(b >> 4) & 0xf]).append(HEX[b & 0xf]);
        }
        return sb.toString();
    }

    private static byte[] digest(String algorithm, byte[] input) {
        try {
            return MessageDigest.getInstance(algorithm).digest(input);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JDK 缺少 " + algorithm, e);
        }
    }
}
