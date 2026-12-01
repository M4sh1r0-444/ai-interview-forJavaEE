package com.example.interview.knowledge.vector;

import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.IndexManifest;
import com.example.interview.knowledge.model.PointMeta;
import com.example.interview.knowledge.model.VectorPoint;
import com.example.interview.knowledge.model.VectorSearchHit;
import com.fasterxml.jackson.databind.JsonNode;
import com.example.interview.common.util.JsonUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 向量 RAG 改造 P1-05：<b>真实 Qdrant</b> 集成测试。必须显式开启 {@code RAG_QDRANT_IT=true}
 * （地址取 {@code RAG_QDRANT_IT_URL}，默认 http://127.0.0.1:6333），未开启时整类跳过——
 * 常规 {@code mvn test} 不得把「Qdrant 未启动」记为已通过真实集成。
 *
 * <p>只使用带随机后缀的唯一 collection / alias，并在结束时仅清理它们；向量是测试内构造的
 * one-hot 占位向量，只验证写入、过滤、幂等、版本删除、分页、别名与持久化，不代表语义效果。</p>
 */
@EnabledIfEnvironmentVariable(named = "RAG_QDRANT_IT", matches = "true",
        disabledReason = "需要真实 Qdrant：设置 RAG_QDRANT_IT=true（可选 RAG_QDRANT_IT_URL）后运行")
class QdrantVectorStoreIT {

    private static final String URL = System.getenv().getOrDefault("RAG_QDRANT_IT_URL", "http://127.0.0.1:6333");
    private static final int DIMS = 8;
    private static final String FP = "fp-0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String VERSION = "rag-it-v1";

    private final WebClient http = WebClient.builder().baseUrl(URL).build();
    private QdrantVectorStore store;
    private String collection;
    private String alias;
    private final List<String> extraCollections = new ArrayList<>();

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        collection = "rag_it_" + suffix;
        alias = "rag_it_alias_" + suffix;
        RagProperties props = new RagProperties();
        props.getQdrant().setUrl(URL);
        props.getEmbedding().setDimensions(DIMS);
        store = new QdrantVectorStore(props, WebClient.builder().build());
    }

    @AfterEach
    void cleanUp() {
        // 仅清理本次运行创建的唯一 collection 与 alias
        for (String name : List.of(collection, alias)) {
            deleteQuietly(name);
        }
        for (String name : extraCollections) {
            deleteQuietly(name);
        }
    }

    private void deleteQuietly(String name) {
        try {
            store.deleteCollection(name, Deadline.unbounded());
        } catch (RuntimeException ignored) {
            // alias 或 collection 本就不存在
        }
    }

    private static VectorPoint point(UUID id, long chunkId, long version, String hash, int segmentNo,
                                     long positionId, String status, String fingerprint, int hot) {
        float[] vector = new float[DIMS];
        vector[hot % DIMS] = 1f;
        Map<String, Object> payload = Map.of(
                "chunk_id", chunkId, "source_version", version, "source_hash", hash, "segment_no", segmentNo,
                "position_id", positionId, "status", status,
                "index_version", VERSION, "embedding_fingerprint", fingerprint);
        return new VectorPoint(id, vector, payload);
    }

    private JsonNode get(String path) {
        return JsonUtils.parse(http.get().uri(path).retrieve().bodyToMono(String.class).block(), JsonNode.class);
    }

    // ==================== collection ====================

    @Test
    void createsCollectionWithCosineAndAllPayloadIndexes() {
        store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded());

        JsonNode info = get("/collections/" + collection).path("result");
        assertThat(info.path("config").path("params").path("vectors").path("size").asInt()).isEqualTo(DIMS);
        assertThat(info.path("config").path("params").path("vectors").path("distance").asText()).isEqualTo("Cosine");
        JsonNode payloadSchema = info.path("payload_schema");
        assertThat(payloadSchema.path("position_id").path("data_type").asText()).isEqualTo("integer");
        assertThat(payloadSchema.path("status").path("data_type").asText()).isEqualTo("keyword");
        assertThat(payloadSchema.path("chunk_id").path("data_type").asText()).isEqualTo("integer");
        assertThat(payloadSchema.path("source_version").path("data_type").asText()).isEqualTo("integer");
        assertThat(payloadSchema.path("embedding_fingerprint").path("data_type").asText()).isEqualTo("keyword");
        assertThat(payloadSchema.size()).isEqualTo(5);
    }

    @Test
    void incompatibleCollectionIsRejectedAndNeverRecreated() {
        // 既有 collection 是 4 维：与当前 profile（8 维）不兼容
        http.put().uri("/collections/" + collection + "?wait=true")
                .bodyValue(Map.of("vectors", Map.of("size", 4, "distance", "Cosine")))
                .retrieve().bodyToMono(String.class).block();
        String createdAt = get("/collections/" + collection).path("result").path("created_at").asText();

        assertThatThrownBy(() -> store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded()))
                .isInstanceOf(VectorStoreException.class)
                .extracting(e -> ((VectorStoreException) e).getError())
                .isEqualTo(VectorStoreError.INCOMPATIBLE);

        // 不自动删除再建：仍是原来的 4 维 collection
        JsonNode info = get("/collections/" + collection).path("result");
        assertThat(info.path("config").path("params").path("vectors").path("size").asInt()).isEqualTo(4);
        assertThat(info.path("created_at").asText()).isEqualTo(createdAt);
    }

    @Test
    void foreignFingerprintIsRejectedBeforeMixing() {
        store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded());
        store.upsertPoints(collection, List.of(point(UUID.randomUUID(), 1, 1, "h", 0, 1, "ENABLED", FP, 0)),
                Deadline.unbounded());

        assertThatThrownBy(() -> store.ensureCollection(collection, DIMS, VERSION, "another-fingerprint", Deadline.unbounded()))
                .isInstanceOf(VectorStoreException.class)
                .extracting(e -> ((VectorStoreException) e).getError())
                .isEqualTo(VectorStoreError.FINGERPRINT_MISMATCH);
        // 维度相同也不够：另一个 index_version 同样拒绝
        assertThatThrownBy(() -> store.ensureCollection(collection, DIMS, "rag-it-v2", FP, Deadline.unbounded()))
                .isInstanceOf(VectorStoreException.class)
                .extracting(e -> ((VectorStoreException) e).getError())
                .isEqualTo(VectorStoreError.FINGERPRINT_MISMATCH);
        // 同一 profile 重复执行是安全的
        store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded());
        assertThat(store.count(collection, Deadline.unbounded())).isEqualTo(1);
    }

    // ==================== point ====================

    @Test
    void repeatedUpsertDoesNotCreateDuplicates() {
        store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded());
        List<VectorPoint> batch = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            batch.add(point(UUID.randomUUID(), 1, 1, "h", i, 1, "ENABLED", FP, i));
        }

        store.upsertPoints(collection, batch, Deadline.unbounded());
        long first = store.count(collection, Deadline.unbounded());
        store.upsertPoints(collection, batch, Deadline.unbounded());
        store.upsertPoints(collection, batch, Deadline.unbounded());

        assertThat(first).isEqualTo(7);
        assertThat(store.count(collection, Deadline.unbounded())).isEqualTo(7);   // 稳定 ID：重跑不扩大数据量
    }

    @Test
    void queryOnlyReturnsMatchingPositionStatusAndFingerprint() {
        store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded());
        VectorPoint javaCache = point(UUID.randomUUID(), 1, 1, "h", 0, 1, "ENABLED", FP, 0);
        VectorPoint frontend = point(UUID.randomUUID(), 2, 1, "h", 0, 2, "ENABLED", FP, 1);
        VectorPoint disabled = point(UUID.randomUUID(), 3, 1, "h", 0, 1, "DISABLED", FP, 2);
        VectorPoint staleProfile = point(UUID.randomUUID(), 4, 1, "h", 0, 1, "ENABLED", "old-fp", 3);
        store.upsertPoints(collection, List.of(javaCache, frontend, disabled, staleProfile), Deadline.unbounded());

        float[] probe = new float[DIMS];
        probe[0] = 1f;
        List<VectorSearchHit> javaHits = store.query(collection, probe, 20, 1L, FP, null, Deadline.unbounded());

        assertThat(javaHits).extracting(VectorSearchHit::pointId).containsExactly(javaCache.id());
        assertThat(javaHits.get(0).score()).isCloseTo(1.0, within(1e-4));
        assertThat(javaHits.get(0).chunkId()).isEqualTo(1);
        assertThat(javaHits.get(0).embeddingFingerprint()).isEqualTo(FP);
        // 岗位隔离：前端岗只返回前端来源
        assertThat(store.query(collection, probe, 20, 2L, FP, null, Deadline.unbounded()))
                .extracting(VectorSearchHit::pointId).containsExactly(frontend.id());
        // 错误岗位无命中（即使向量完全相同）
        assertThat(store.query(collection, probe, 20, 99L, FP, null, Deadline.unbounded())).isEmpty();
        // 查询必须带 fingerprint：旧 profile 的 point 不返回
        assertThat(store.query(collection, probe, 20, 1L, "old-fp", null, Deadline.unbounded()))
                .extracting(VectorSearchHit::pointId).containsExactly(staleProfile.id());
        // 缺少岗位参数：禁止无过滤查询
        assertThat(store.query(collection, probe, 20, null, FP, null, Deadline.unbounded())).isEmpty();
        // 最低分阈值生效
        assertThat(store.query(collection, probe, 20, 2L, FP, 0.99, Deadline.unbounded())).isEmpty();
    }

    @Test
    void deleteStaleVersionsRemovesOlderButKeepsCurrentAndNewer() {
        store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded());
        List<VectorPoint> points = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            points.add(point(UUID.randomUUID(), 7, 1, "v1", i, 1, "ENABLED", FP, 0));
        }
        for (int i = 0; i < 3; i++) {
            points.add(point(UUID.randomUUID(), 7, 2, "v2", i, 1, "ENABLED", FP, 0));
        }
        points.add(point(UUID.randomUUID(), 7, 3, "v3", 0, 1, "ENABLED", FP, 0));    // 更高版本
        points.add(point(UUID.randomUUID(), 8, 1, "other", 0, 1, "ENABLED", FP, 0)); // 其它来源
        store.upsertPoints(collection, points, Deadline.unbounded());

        store.deleteStaleVersions(collection, 7, 2, "v2", Deadline.unbounded());

        Set<Long> versions = store.scrollAll(collection, Deadline.unbounded()).stream()
                .filter(m -> m.chunkId() == 7).map(PointMeta::sourceVersion).collect(Collectors.toSet());
        assertThat(versions).containsExactly(2L, 3L);           // 删除旧版本不会移除新版本
        assertThat(store.count(collection, Deadline.unbounded())).isEqualTo(5);   // 3 (v2) + 1 (v3) + 1 (其它来源)
    }

    @Test
    void deleteSourceRemovesEveryVersionOfOneSourceOnly() {
        store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded());
        store.upsertPoints(collection, List.of(
                point(UUID.randomUUID(), 7, 1, "v1", 0, 1, "ENABLED", FP, 0),
                point(UUID.randomUUID(), 7, 2, "v2", 0, 1, "ENABLED", FP, 0),
                point(UUID.randomUUID(), 8, 1, "other", 0, 1, "ENABLED", FP, 0)), Deadline.unbounded());

        store.deleteSource(collection, 7, Deadline.unbounded());

        assertThat(store.scrollAll(collection, Deadline.unbounded())).extracting(PointMeta::chunkId).containsExactly(8L);
    }

    @Test
    void scrollAllPaginatesBeyondOnePage() {
        store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded());
        List<VectorPoint> points = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            points.add(point(UUID.randomUUID(), 1, 1, "h", i, 1, "ENABLED", FP, i));
        }
        store.upsertPoints(collection, points, Deadline.unbounded());

        List<PointMeta> metas = store.scrollAll(collection, Deadline.unbounded());

        assertThat(metas).hasSize(300);                          // 单页 256，需两页
        assertThat(metas.stream().map(PointMeta::id)).hasSize(300).doesNotHaveDuplicates();
        assertThat(store.count(collection, Deadline.unbounded())).isEqualTo(300);
    }

    // ==================== 别名 ====================

    @Test
    void aliasSwitchIsAtomicAndReadableThroughAlias() {
        String second = collection + "_b";
        extraCollections.add(second);
        store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded());
        store.ensureCollection(second, DIMS, VERSION, FP, Deadline.unbounded());
        VectorPoint inFirst = point(UUID.randomUUID(), 1, 1, "h", 0, 1, "ENABLED", FP, 0);
        VectorPoint inSecond = point(UUID.randomUUID(), 2, 1, "h", 0, 1, "ENABLED", FP, 0);
        store.upsertPoints(collection, List.of(inFirst), Deadline.unbounded());
        store.upsertPoints(second, List.of(inSecond), Deadline.unbounded());
        float[] probe = new float[DIMS];
        probe[0] = 1f;

        assertThat(store.resolveAlias(alias, Deadline.unbounded())).isNull();   // 初次构建不自动修改别名
        store.switchAlias(alias, collection, Deadline.unbounded());
        assertThat(store.resolveAlias(alias, Deadline.unbounded())).isEqualTo(collection);
        assertThat(store.query(alias, probe, 20, 1L, FP, null, Deadline.unbounded()))
                .extracting(VectorSearchHit::pointId).containsExactly(inFirst.id());

        // 原子切换到另一个 collection：单次请求内先解绑再绑定，别名始终只有一个目标
        store.switchAlias(alias, second, Deadline.unbounded());
        assertThat(store.resolveAlias(alias, Deadline.unbounded())).isEqualTo(second);
        List<String> bindings = new ArrayList<>();
        for (JsonNode item : get("/aliases").path("result").path("aliases")) {
            if (alias.equals(item.path("alias_name").asText())) {
                bindings.add(item.path("collection_name").asText());
            }
        }
        assertThat(bindings).containsExactly(second);
        assertThat(store.query(alias, probe, 20, 1L, FP, null, Deadline.unbounded()))
                .extracting(VectorSearchHit::pointId).containsExactly(inSecond.id());
    }

    // ==================== 持久化 ====================

    /**
     * 容器重启后数据仍在。需要通过 {@code RAG_QDRANT_IT_CONTAINER} 指定 Qdrant 容器名
     * （例如 aiinterview-qdrant）才会执行；未提供时跳过，不算作已验证。
     */
    @Test
    void dataSurvivesContainerRestart() throws Exception {
        String container = System.getenv("RAG_QDRANT_IT_CONTAINER");
        assumeTrue(container != null && !container.isBlank(), "未提供 RAG_QDRANT_IT_CONTAINER，跳过重启验证");
        store.ensureCollection(collection, DIMS, VERSION, FP, Deadline.unbounded());
        VectorPoint kept = point(UUID.randomUUID(), 1, 1, "h", 0, 1, "ENABLED", FP, 0);
        store.upsertPoints(collection, List.of(kept), Deadline.unbounded());
        float[] probe = new float[DIMS];
        probe[0] = 1f;

        // 不继承 IO（surefire 不允许直接写原生流）；等待 docker restart 返回后再轮询就绪
        new ProcessBuilder("docker", "restart", container).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor();
        awaitReady();

        assertThat(store.count(collection, Deadline.unbounded())).isEqualTo(1);
        assertThat(store.query(collection, probe, 20, 1L, FP, null, Deadline.unbounded()))
                .extracting(VectorSearchHit::pointId).containsExactly(kept.id());
        assertThat(get("/collections/" + collection).path("result").path("payload_schema").size()).isEqualTo(5);
    }

    private void awaitReady() throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(90).toNanos();
        while (System.nanoTime() < deadline) {
            try {
                String ready = http.get().uri("/readyz").retrieve().bodyToMono(String.class)
                        .block(Duration.ofSeconds(2));
                if (ready != null && ready.contains("ready")) {
                    return;
                }
            } catch (RuntimeException notYet) {
                // 仍在重启
            }
            TimeUnit.MILLISECONDS.sleep(500);
        }
        throw new IllegalStateException("Qdrant 容器重启后 90 秒内未就绪");
    }
}
