package com.example.interview.knowledge.vector;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.IndexManifest;
import com.example.interview.knowledge.model.PointMeta;
import com.example.interview.knowledge.model.VectorPoint;
import com.example.interview.knowledge.model.VectorSearchHit;
import com.fasterxml.jackson.databind.JsonNode;
import io.netty.handler.timeout.ReadTimeoutException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

/**
 * Qdrant REST 适配（公共契约 P1-05，官方发布 v1.20.2，API 文档同版本）。
 *
 * <p>collection：创建后、导入前为 position_id(integer)、status(keyword)、chunk_id(integer)、
 * source_version(integer)、embedding_fingerprint(keyword) 建立 payload 索引；向量 size 必须
 * 等于模型维度、距离为 Cosine。既有 collection 维度 / 距离 / fingerprint 不兼容时拒绝继续混写，
 * 不自动删除再建。</p>
 *
 * <p>写入：显式物理 collection 分批 upsert，{@code wait=true} 且结果必须是 completed，
 * 收到 acknowledged 不算完成。删除：按来源读回全部 point，只删「版本或 hash 与保留值不同」的
 * 旧 point，绝不按来源整体删除而误伤更高版本。</p>
 *
 * <p>查询：Query API 固定带岗位、ENABLED 与 fingerprint 过滤，默认不返回 vectors；
 * 缺少岗位参数直接返回空列表。别名只用于在线读路径；写入路径从不解析别名。</p>
 */
@Slf4j
public class QdrantVectorStore implements VectorStore {

    /** 单次 upsert / scroll 的批大小 */
    static final int BATCH_SIZE = 256;
    private static final int CONNECT_TIMEOUT_MS = 2000;
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_-]{1,200}");
    private static final String STATUS_ENABLED = "ENABLED";
    private static final List<String> META_FIELDS = List.of(
            "chunk_id", "source_version", "source_hash", "segment_no",
            "index_version", "embedding_fingerprint", "position_id", "status", "segment_text");

    /** collection 创建后、导入前必须建立的 payload 索引（字段 → 类型，顺序即创建顺序） */
    private static final Map<String, String> PAYLOAD_INDEXES = new LinkedHashMap<>();

    static {
        PAYLOAD_INDEXES.put("position_id", "integer");
        PAYLOAD_INDEXES.put("status", "keyword");
        PAYLOAD_INDEXES.put("chunk_id", "integer");
        PAYLOAD_INDEXES.put("source_version", "integer");
        PAYLOAD_INDEXES.put("embedding_fingerprint", "keyword");
    }

    private final RagProperties props;
    private final WebClient webClient;
    private final String baseUrl;
    private final String apiKey;

    public QdrantVectorStore(RagProperties props, WebClient webClient) {
        this.props = props;
        this.webClient = webClient;
        String url = props.getQdrant().getUrl();
        this.baseUrl = url == null ? "" : url.trim().replaceAll("/+$", "");
        this.apiKey = props.getQdrant().getApiKey() == null || props.getQdrant().getApiKey().isBlank()
                ? null : props.getQdrant().getApiKey();
    }

    // ==================== collection ====================

    @Override
    public IndexManifest ensureCollection(String collection, int dimensions, String indexVersion,
                                          String embeddingFingerprint, Deadline deadline) {
        validateName(collection);
        Duration timeout = background(deadline);
        JsonNode info;
        try {
            info = collectionInfo(collection, timeout);
        } catch (VectorStoreException e) {
            if (e.getError() != VectorStoreError.NOT_FOUND) {
                throw e;
            }
            Map<String, Object> vectors = new LinkedHashMap<>();
            vectors.put("size", dimensions);
            vectors.put("distance", IndexManifest.DISTANCE_COSINE);
            try {
                exchange(HttpMethod.PUT, "/collections/" + collection + "?wait=true",
                        Map.of("vectors", vectors), timeout, "create collection");
            } catch (VectorStoreException created) {
                // PUT 对已存在的 collection 返回 400（实测非幂等）：并发创建时按已存在处理，交给下方校验
                if (!isAlreadyExists(created)) {
                    throw created;
                }
            }
            info = collectionInfo(collection, timeout);
        }
        IndexManifest manifest = toManifest(collection, info);
        if (!manifest.isCompatibleWith(dimensions)) {
            // 不自动删除再建：模型或维度变化必须使用新 collection
            throw new VectorStoreException(VectorStoreError.INCOMPATIBLE,
                    "collection " + collection + " 维度/距离(" + manifest.dimensions() + "," + manifest.distance()
                            + ")与当前 profile(" + dimensions + ",Cosine)不兼容，请使用新的物理 collection");
        }
        if (manifest.points() > 0) {
            PointMeta sample = firstPoint(collection, timeout);
            if (sample != null && (!embeddingFingerprint.equals(sample.embeddingFingerprint())
                    || !indexVersion.equals(sample.indexVersion()))) {
                throw new VectorStoreException(VectorStoreError.FINGERPRINT_MISMATCH,
                        "collection " + collection + " 已有其它 embedding profile 的 point（fingerprint/index_version 不同），拒绝混写");
            }
        }
        ensurePayloadIndexes(collection, info.path("payload_schema"), timeout);
        return manifest;
    }

    @Override
    public IndexManifest describeCollection(String collection, Deadline deadline) {
        validateName(collection);
        return toManifest(collection, collectionInfo(collection, background(deadline)));
    }

    private void ensurePayloadIndexes(String collection, JsonNode payloadSchema, Duration timeout) {
        for (Map.Entry<String, String> index : PAYLOAD_INDEXES.entrySet()) {
            if (payloadSchema.has(index.getKey())) {
                continue;
            }
            exchange(HttpMethod.PUT, "/collections/" + collection + "/index?wait=true",
                    Map.of("field_name", index.getKey(), "field_schema", index.getValue()),
                    timeout, "create payload index " + index.getKey());
        }
    }

    private JsonNode collectionInfo(String collection, Duration timeout) {
        return exchange(HttpMethod.GET, "/collections/" + collection, null, timeout, "describe collection");
    }

    private static IndexManifest toManifest(String collection, JsonNode info) {
        JsonNode vectors = info.path("config").path("params").path("vectors");
        if (!vectors.has("size") || !vectors.has("distance")) {
            throw new VectorStoreException(VectorStoreError.BAD_RESPONSE,
                    "collection " + collection + " 的响应缺少向量配置");
        }
        return new IndexManifest(collection, vectors.get("size").asInt(),
                vectors.get("distance").asText(), info.path("points_count").asLong());
    }

    // ==================== point 写入 / 删除 ====================

    @Override
    public void upsertPoints(String collection, List<VectorPoint> points, Deadline deadline) {
        validateName(collection);
        if (points.isEmpty()) {
            return;
        }
        Duration timeout = background(deadline);
        for (int from = 0; from < points.size(); from += BATCH_SIZE) {
            List<VectorPoint> batch = points.subList(from, Math.min(from + BATCH_SIZE, points.size()));
            List<Map<String, Object>> bodies = new ArrayList<>(batch.size());
            for (VectorPoint point : batch) {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("id", point.id().toString());
                body.put("vector", point.vector());
                body.put("payload", point.payload());
                bodies.add(body);
            }
            JsonNode result = exchange(HttpMethod.PUT, "/collections/" + collection + "/points?wait=true",
                    Map.of("points", bodies, "wait", true), timeout, "upsert");
            requireCompleted(result, "upsert");
        }
        log.debug("Qdrant upsert collection={} points={}", collection, points.size());
    }

    @Override
    public void deleteStaleVersions(String collection, long chunkId, long keepVersion, String keepHash, Deadline deadline) {
        validateName(collection);
        List<String> stale = new ArrayList<>();
        for (PointMeta meta : scrollByChunk(collection, chunkId, background(deadline))) {
            // 旧 point = 版本更低，或版本相同但 hash 不同；更高版本（并发写入）一律保留，不按来源整体删除
            boolean older = meta.sourceVersion() < keepVersion;
            boolean sameVersionDifferentHash = meta.sourceVersion() == keepVersion && !keepHash.equals(meta.sourceHash());
            if (older || sameVersionDifferentHash) {
                stale.add(meta.id().toString());
            }
        }
        if (!stale.isEmpty()) {
            deletePoints(collection, stale, background(deadline));
            log.debug("Qdrant 删除旧版本 points collection={} chunkId={} count={}", collection, chunkId, stale.size());
        }
    }

    @Override
    public void deleteSource(String collection, long chunkId, Deadline deadline) {
        validateName(collection);
        Duration timeout = background(deadline);
        JsonNode result = exchange(HttpMethod.POST, "/collections/" + collection + "/points/delete?wait=true",
                Map.of("filter", chunkFilter(chunkId)), timeout, "delete source");
        requireCompleted(result, "delete source");
    }

    @Override
    public void deleteSourceThroughVersion(String collection, long chunkId, long version, String hash, Deadline deadline) {
        List<java.util.UUID> ids = scrollByChunk(collection, chunkId, background(deadline)).stream()
            .filter(p -> p.sourceVersion() < version || (p.sourceVersion() == version && hash.equals(p.sourceHash())))
            .map(PointMeta::id).toList();
        deletePointIds(collection, ids, deadline);
    }

    @Override
    public void deletePointIds(String collection, List<java.util.UUID> ids, Deadline deadline) {
        validateName(collection);
        for (int from=0; from<ids.size(); from+=BATCH_SIZE) {
            deletePoints(collection, ids.subList(from,Math.min(from+BATCH_SIZE,ids.size())).stream()
                .map(java.util.UUID::toString).toList(), background(deadline));
        }
    }

    private void deletePoints(String collection, List<String> ids, Duration timeout) {
        JsonNode result = exchange(HttpMethod.POST, "/collections/" + collection + "/points/delete?wait=true",
                Map.of("points", ids), timeout, "delete points");
        requireCompleted(result, "delete points");
    }

    @Override
    public long count(String collection, Deadline deadline) {
        validateName(collection);
        JsonNode result = exchange(HttpMethod.POST, "/collections/" + collection + "/points/count",
                Map.of("exact", true), online(deadline), "count");
        if (!result.has("count")) {
            throw new VectorStoreException(VectorStoreError.BAD_RESPONSE, "count 响应缺少 count 字段");
        }
        return result.get("count").asLong();
    }

    // ==================== 查询 / 对账 ====================

    @Override
    public List<VectorSearchHit> query(String collectionOrAlias, float[] queryVector, int limit,
                                       Long positionId, String embeddingFingerprint, Double minScore,
                                       Deadline deadline) {
        validateName(collectionOrAlias);
        if (positionId == null) {
            return List.of();   // 禁止无过滤查询
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", queryVector);
        body.put("limit", limit);
        body.put("filter", Map.of("must", List.of(
                match("position_id", positionId),
                match("status", STATUS_ENABLED),
                match("embedding_fingerprint", embeddingFingerprint))));
        body.put("with_payload", true);
        body.put("with_vector", false);
        if (minScore != null) {
            body.put("score_threshold", minScore);
        }
        JsonNode points = exchange(HttpMethod.POST, "/collections/" + collectionOrAlias + "/points/query",
                body, online(deadline), "query").path("points");
        List<VectorSearchHit> hits = new ArrayList<>();
        for (JsonNode point : points) {
            JsonNode payload = point.path("payload");
            hits.add(new VectorSearchHit(UUID.fromString(point.get("id").asText()),
                    payload.path("chunk_id").asLong(),
                    payload.path("source_version").asLong(),
                    payload.path("source_hash").asText(null),
                    payload.path("segment_no").asInt(),
                    payload.path("title").asText(null),
                    payload.path("segment_text").asText(null),
                    payload.path("position_id").asLong(),
                    point.path("score").asDouble(),
                    payload.path("index_version").asText(null),
                    payload.path("embedding_fingerprint").asText(null)));
        }
        return hits;
    }

    @Override
    public List<PointMeta> scrollAll(String collection, Deadline deadline) {
        validateName(collection);
        List<PointMeta> metas = new ArrayList<>();
        Duration timeout = background(deadline);
        JsonNode offset = null;
        String previousOffset = null;
        while (true) {
            Map<String, Object> body = new HashMap<>();
            body.put("limit", BATCH_SIZE);
            body.put("with_payload", META_FIELDS);
            body.put("with_vector", false);
            if (offset != null) {
                body.put("offset", offset);
            }
            JsonNode result = exchange(HttpMethod.POST, "/collections/" + collection + "/points/scroll",
                    body, timeout, "scroll");
            for (JsonNode point : result.path("points")) {
                metas.add(toMeta(point));
            }
            offset = result.get("next_page_offset");
            if (offset == null || offset.isNull()) {
                return metas;
            }
            // 防御：服务端返回重复 offset 时中止，避免死循环
            String marker = offset.toString();
            if (marker.equals(previousOffset)) {
                throw new VectorStoreException(VectorStoreError.BAD_RESPONSE, "scroll 返回重复的 next_page_offset");
            }
            previousOffset = marker;
        }
    }

    private List<PointMeta> scrollByChunk(String collection, long chunkId, Duration timeout) {
        validateName(collection);
        List<PointMeta> metas = new ArrayList<>();
        JsonNode offset = null;
        String previousOffset = null;
        while (true) {
            Map<String, Object> body = new HashMap<>();
            body.put("limit", BATCH_SIZE);
            body.put("with_payload", META_FIELDS);
            body.put("with_vector", false);
            body.put("filter", chunkFilter(chunkId));
            if (offset != null) {
                body.put("offset", offset);
            }
            JsonNode result = exchange(HttpMethod.POST, "/collections/" + collection + "/points/scroll",
                    body, timeout, "scroll by chunk");
            for (JsonNode point : result.path("points")) {
                metas.add(toMeta(point));
            }
            offset = result.get("next_page_offset");
            if (offset == null || offset.isNull()) {
                return metas;
            }
            String marker = offset.toString();
            if (marker.equals(previousOffset)) {
                throw new VectorStoreException(VectorStoreError.BAD_RESPONSE, "scroll 返回重复的 next_page_offset");
            }
            previousOffset = marker;
        }
    }

    private PointMeta firstPoint(String collection, Duration timeout) {
        Map<String, Object> body = Map.of("limit", 1, "with_payload", META_FIELDS, "with_vector", false);
        JsonNode points = exchange(HttpMethod.POST, "/collections/" + collection + "/points/scroll",
                body, timeout, "scroll").path("points");
        return points.isEmpty() ? null : toMeta(points.get(0));
    }

    private static PointMeta toMeta(JsonNode point) {
        JsonNode payload = point.path("payload");
        return new PointMeta(UUID.fromString(point.get("id").asText()),
                payload.path("chunk_id").asLong(),
                payload.path("source_version").asLong(),
                payload.path("source_hash").isTextual() ? payload.path("source_hash").asText() : null,
                payload.path("segment_no").asInt(),
                payload.path("index_version").isTextual() ? payload.path("index_version").asText() : null,
                payload.path("embedding_fingerprint").isTextual() ? payload.path("embedding_fingerprint").asText() : null,
                payload.path("position_id").isIntegralNumber() ? payload.path("position_id").asLong() : null,
                payload.path("status").isTextual() ? payload.path("status").asText() : null,
                payload.path("segment_text").isTextual() ? payload.path("segment_text").asText() : null);
    }

    // ==================== 别名 ====================

    @Override
    public String resolveAlias(String alias, Deadline deadline) {
        validateName(alias);
        for (JsonNode item : exchange(HttpMethod.GET, "/aliases", null, online(deadline), "list aliases").path("aliases")) {
            if (alias.equals(item.path("alias_name").asText())) {
                return item.path("collection_name").asText();
            }
        }
        return null;
    }

    @Override
    public void switchAlias(String alias, String targetCollection, Deadline deadline) {
        validateName(alias);
        validateName(targetCollection);
        Map<String, Object> body = Map.of("actions", List.of(
                Map.of("delete_alias", Map.of("alias_name", alias)),
                Map.of("create_alias", Map.of("alias_name", alias, "collection_name", targetCollection))));
        exchange(HttpMethod.POST, "/collections/aliases", body, background(deadline), "switch alias");
    }

    @Override
    public void deleteCollection(String collection, Deadline deadline) {
        validateName(collection);
        exchange(HttpMethod.DELETE, "/collections/" + collection, null, background(deadline), "delete collection");
    }

    // ==================== HTTP 基础 ====================

    private JsonNode exchange(HttpMethod method, String path, Object body, Duration timeout, String what) {
        if (baseUrl.isEmpty()) {
            throw new VectorStoreException(VectorStoreError.CONNECT, "Qdrant 未配置（rag.qdrant.url 为空）");
        }
        if (timeout.isZero() || timeout.isNegative()) {
            throw new VectorStoreException(VectorStoreError.TIMEOUT, "Qdrant 调用前预算已耗尽：" + what);
        }
        long started = System.nanoTime();
        String raw;
        try {
            WebClient.RequestBodySpec spec = webClient.method(method)
                    .uri(URI.create(baseUrl + path))
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON);
            if (apiKey != null) {
                spec = spec.header("api-key", apiKey);
            }
            WebClient.RequestHeadersSpec<?> sent = body == null ? spec : spec.bodyValue(body);
            raw = sent
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                            .defaultIfEmpty("")
                            .map(b -> new WebClientResponseException(response.statusCode().value(),
                                    "Qdrant HTTP " + response.statusCode().value(), response.headers().asHttpHeaders(),
                                    b.getBytes(java.nio.charset.StandardCharsets.UTF_8), null)))
                    .bodyToMono(String.class)
                    .timeout(timeout)
                    .block();
            JsonNode root = raw == null ? null : JsonUtils.mapper().readTree(raw);
            if (root == null || !"ok".equals(root.path("status").asText())) {
                throw new VectorStoreException(VectorStoreError.BAD_RESPONSE,
                        "Qdrant " + what + " 响应异常：" + brief(raw));
            }
            return root.path("result");
        } catch (Exception e) {
            VectorStoreException classified = classify(e, timeout, what);
            log.warn("Qdrant {} 失败 kind={} ms={}", what, classified.getError(), elapsedMs(started));
            throw classified;
        }
    }

    /** wait=true 时结果必须是 completed；acknowledged 不代表写入已可见。 */
    private static void requireCompleted(JsonNode result, String what) {
        String status = result.path("status").asText();
        if (!"completed".equals(status)) {
            throw new VectorStoreException(VectorStoreError.BAD_RESPONSE,
                    "Qdrant " + what + " 未确认完成（status=" + (status.isEmpty() ? "缺失" : status) + "）");
        }
    }

    private VectorStoreException classify(Throwable thrown, Duration timeout, String what) {
        for (Throwable t = thrown; t != null; t = t.getCause()) {
            if (t instanceof VectorStoreException v) {
                return v;
            }
            if (t instanceof WebClientResponseException w) {
                int status = w.getStatusCode().value();
                String detail = "（HTTP " + status + "）" + errorText(w.getResponseBodyAsString());
                if (status == 404) {
                    return new VectorStoreException(VectorStoreError.NOT_FOUND, "Qdrant " + what + " 目标不存在 " + detail);
                }
                if (status == 401 || status == 403) {
                    return new VectorStoreException(VectorStoreError.AUTH, "Qdrant 鉴权失败 " + detail);
                }
                return new VectorStoreException(status == 429 ? VectorStoreError.RATE_LIMITED :
                        status >= 500 ? VectorStoreError.SERVER_ERROR : VectorStoreError.BAD_REQUEST,
                        "Qdrant " + what + " 被拒绝 " + detail)
                        .withRetryAfter(com.example.interview.knowledge.service.KnowledgeIndexRetryPolicy.retryAfter(
                            w.getHeaders() == null ? null : w.getHeaders().getFirst("Retry-After"), java.time.Instant.now()));
            }
            if (t instanceof TimeoutException || t instanceof ReadTimeoutException) {
                return new VectorStoreException(VectorStoreError.TIMEOUT,
                        "Qdrant " + what + " 超时（" + timeout.toMillis() + "ms）");
            }
            if (t instanceof WebClientRequestException w) {
                return new VectorStoreException(VectorStoreError.CONNECT, "Qdrant 不可达：" + w.getMessage(), w);
            }
            if ("PrematureCloseException".equals(t.getClass().getSimpleName())) {
                return new VectorStoreException(VectorStoreError.CONNECT, "Qdrant 连接被提前关闭：" + what);
            }
        }
        return new VectorStoreException(VectorStoreError.BAD_RESPONSE, "Qdrant " + what + " 调用异常", thrown);
    }

    private static boolean isAlreadyExists(VectorStoreException e) {
        return (e.getError() == VectorStoreError.SERVER_ERROR || e.getError() == VectorStoreError.BAD_REQUEST)
                && e.getMessage() != null && e.getMessage().contains("already exists");
    }

    private static Map<String, Object> chunkFilter(long chunkId) {
        return Map.of("must", List.of(match("chunk_id", chunkId)));
    }

    private static Map<String, Object> match(String key, Object value) {
        return Map.of("key", key, "match", Map.of("value", value));
    }

    private static void validateName(String name) {
        if (name == null || !SAFE_NAME.matcher(name).matches()) {
            throw new VectorStoreException(VectorStoreError.BAD_RESPONSE,
                    "collection/alias 名称非法（仅允许字母、数字、下划线、连字符）");
        }
    }

    /** Qdrant 错误体形如 {"status":{"error":"..."}}，只取简短文本。 */
    private static String errorText(String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        try {
            String error = JsonUtils.mapper().readTree(body).path("status").path("error").asText("");
            return error.isEmpty() ? brief(body) : brief(error);
        } catch (Exception e) {
            return brief(body);
        }
    }

    private static String brief(String text) {
        if (text == null) {
            return "";
        }
        String oneLine = text.replaceAll("\\s+", " ").trim();
        return oneLine.length() > 200 ? oneLine.substring(0, 200) + "…" : oneLine;
    }

    private static long elapsedMs(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000;
    }

    /** 在线读路径（查询、别名解析、计数）默认超时。 */
    private Duration online(Deadline deadline) {
        return deadline.clamp(Duration.ofMillis(props.getQdrant().getTimeoutMs()));
    }

    /** 后台写路径（建表、写入、删除、滚动对账、别名切换）默认超时。 */
    private Duration background(Deadline deadline) {
        return deadline.clamp(Duration.ofMillis(props.getIndex().getQdrantTimeoutMs()));
    }
}
