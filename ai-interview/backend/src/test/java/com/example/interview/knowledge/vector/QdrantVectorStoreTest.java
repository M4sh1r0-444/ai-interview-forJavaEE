package com.example.interview.knowledge.vector;

import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.IndexManifest;
import com.example.interview.knowledge.model.PointMeta;
import com.example.interview.knowledge.model.VectorPoint;
import com.example.interview.knowledge.model.VectorSearchHit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 向量 RAG 改造 P1-05：QdrantVectorStore 的<b>请求形态与响应解析 / 错误分类</b>，
 * 对着内存 FAKE（{@link FakeQdrant}）验证，默认 {@code mvn test} 即运行、不依赖真实服务。
 * 真实 Qdrant 的幂等、过滤、版本删除与持久化由 {@code QdrantVectorStoreIT} 验证。
 */
class QdrantVectorStoreTest {

    private static final int DIMS = 8;
    private static final String FP = "fp-0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String VERSION = "rag-v1";

    private FakeQdrant fake;
    private RagProperties props;
    private QdrantVectorStore store;

    @BeforeEach
    void setUp() throws Exception {
        fake = new FakeQdrant();
        fake.start();
        props = props(null);
        store = new QdrantVectorStore(props, WebClient.builder().build());
    }

    @AfterEach
    void tearDown() {
        fake.close();
    }

    private RagProperties props(String apiKey) {
        RagProperties p = new RagProperties();
        p.getQdrant().setUrl(fake.url());
        p.getQdrant().setApiKey(apiKey);
        p.getEmbedding().setDimensions(DIMS);
        return p;
    }

    /** 直接在 fake 里预建兼容的 collection（不经过适配器），供只关心写入 / 查询的用例使用。 */
    private void givenCollection() {
        fake.collections.putIfAbsent("kb", new FakeQdrant.Collection(DIMS, "Cosine"));
    }

    private List<String> calls() {
        return fake.requests.stream().map(r -> r.method() + " " + r.path()).toList();
    }

    private static VectorPoint point(long chunkId, long version, String hash, int segmentNo) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("chunk_id", chunkId);
        payload.put("source_version", version);
        payload.put("source_hash", hash);
        payload.put("segment_no", segmentNo);
        payload.put("position_id", 1L);
        payload.put("status", "ENABLED");
        payload.put("index_version", VERSION);
        payload.put("embedding_fingerprint", FP);
        return new VectorPoint(UUID.randomUUID(), new float[DIMS], payload);
    }

    private void seed(long chunkId, long version, String hash, int segments) {
        givenCollection();
        List<VectorPoint> points = new ArrayList<>();
        for (int i = 0; i < segments; i++) {
            points.add(point(chunkId, version, hash, i));
        }
        store.upsertPoints("kb", points, Deadline.unbounded());
    }

    private List<PointMeta> metas(long chunkId) {
        List<PointMeta> metas = new ArrayList<>();
        for (PointMeta meta : store.scrollAll("kb", Deadline.unbounded())) {
            if (meta.chunkId() == chunkId) {
                metas.add(meta);
            }
        }
        return metas;
    }

    // ==================== collection ====================

    @Test
    void ensureCollectionCreatesWithCosineDimensionsAndPayloadIndexes() {
        IndexManifest manifest = store.ensureCollection("kb", DIMS, VERSION, FP, Deadline.unbounded());

        assertThat(manifest.collection()).isEqualTo("kb");
        assertThat(manifest.dimensions()).isEqualTo(DIMS);
        assertThat(manifest.distance()).isEqualTo("Cosine");
        assertThat(manifest.points()).isZero();
        // 先 GET（404）再 PUT；创建后、导入前建立 5 个 payload 索引
        assertThat(calls()).startsWith("GET /collections/kb", "PUT /collections/kb?wait=true", "GET /collections/kb");
        FakeQdrant.Request create = fake.requests.get(1);
        assertThat(create.body().get("vectors").get("size").asInt()).isEqualTo(DIMS);
        assertThat(create.body().get("vectors").get("distance").asText()).isEqualTo("Cosine");
        List<String> indexed = new ArrayList<>();
        for (FakeQdrant.Request request : fake.requests) {
            if (request.path().endsWith("/index?wait=true")) {
                indexed.add(request.body().get("field_name").asText() + ":" + request.body().get("field_schema").asText());
            }
        }
        assertThat(indexed).containsExactly("position_id:integer", "status:keyword", "chunk_id:integer",
                "source_version:integer", "embedding_fingerprint:keyword");
    }

    @Test
    void ensureCollectionOnCompatibleExistingOnlyAddsMissingIndexes() {
        store.ensureCollection("kb", DIMS, VERSION, FP, Deadline.unbounded());
        fake.requests.clear();
        fake.collections.get("kb").indexes.remove("chunk_id");

        IndexManifest manifest = store.ensureCollection("kb", DIMS, VERSION, FP, Deadline.unbounded());

        assertThat(manifest.points()).isZero();
        // 读取配置 → 只补缺失的那个索引；不重复创建 collection
        assertThat(calls()).containsExactly("GET /collections/kb", "PUT /collections/kb/index?wait=true");
    }

    @Test
    void ensureCollectionRejectsIncompatibleDimensionsWithoutDeleting() {
        fake.collections.put("kb", new FakeQdrant.Collection(4, "Cosine"));
        assertThatThrownBy(() -> store.ensureCollection("kb", DIMS, VERSION, FP, Deadline.unbounded()))
                .isInstanceOf(VectorStoreException.class)
                .extracting(e -> ((VectorStoreException) e).getError())
                .isEqualTo(VectorStoreError.INCOMPATIBLE);
        // 拒绝混写：既不写入也不删除再建
        assertThat(fake.requests.stream().map(FakeQdrant.Request::method)).doesNotContain("DELETE");
        assertThat(fake.collections).containsKey("kb");
    }

    @Test
    void ensureCollectionRejectsOtherDistanceAndForeignFingerprint() {
        fake.collections.put("kb", new FakeQdrant.Collection(DIMS, "Dot"));
        assertError(VectorStoreError.INCOMPATIBLE, () -> store.ensureCollection("kb", DIMS, VERSION, FP, Deadline.unbounded()));

        fake.collections.clear();
        fake.collections.put("kb", new FakeQdrant.Collection(DIMS, "Cosine"));
        fake.collections.get("kb").points.put(UUID.randomUUID(), Map.of("chunk_id", 1L,
                "embedding_fingerprint", "another-fp", "index_version", VERSION));
        assertError(VectorStoreError.FINGERPRINT_MISMATCH,
                () -> store.ensureCollection("kb", DIMS, VERSION, FP, Deadline.unbounded()));
    }

    @Test
    void describeMissingCollectionIsNotFound() {
        assertError(VectorStoreError.NOT_FOUND, () -> store.describeCollection("nope", Deadline.unbounded()));
    }

    // ==================== 写入 / 删除 / 计数 ====================

    @Test
    void upsertBatchesWithWaitAndRequiresCompleted() {
        givenCollection();
        List<VectorPoint> points = new ArrayList<>();
        for (int i = 0; i < 600; i++) {
            points.add(point(1, 1, "h", i));
        }
        store.upsertPoints("kb", points, Deadline.unbounded());

        List<FakeQdrant.Request> writes = fake.requests.stream()
                .filter(r -> r.path().equals("/collections/kb/points?wait=true")).toList();
        assertThat(writes).hasSize(3);                          // 256 + 256 + 88
        assertThat(writes.get(0).body().get("points").size()).isEqualTo(256);
        assertThat(writes.get(2).body().get("points").size()).isEqualTo(88);
        for (FakeQdrant.Request write : writes) {
            assertThat(write.body().get("wait").asBoolean()).isTrue();
            assertThat(write.body().get("points").get(0).get("id").asText()).isNotBlank();
        }
        assertThat(store.count("kb", Deadline.unbounded())).isEqualTo(600);

        // acknowledged 不算完成
        fake.writeStatus = "acknowledged";
        assertError(VectorStoreError.BAD_RESPONSE, () -> store.upsertPoints("kb", List.of(point(1, 1, "h", 0)),
                Deadline.unbounded()));
    }

    @Test
    void deleteStaleVersionsKeepsCurrentAndNewerVersions() {
        seed(7, 1, "v1-hash", 2);
        seed(7, 2, "v2-hash", 3);
        seed(7, 3, "v3-hash", 1);          // 更高版本（例如并发写入）
        seed(8, 1, "other", 1);            // 其它来源

        store.deleteStaleVersions("kb", 7, 2, "v2-hash", Deadline.unbounded());

        List<Long> versions = metas(7).stream().map(PointMeta::sourceVersion).sorted().toList();
        // 只删「版本或 hash 与保留值不同」的旧 point；更高版本与其它来源不受影响
        assertThat(versions).containsExactly(2L, 2L, 2L, 3L);
        assertThat(metas(8)).hasSize(1);
        assertThat(fake.requests.stream().filter(r -> r.path().endsWith("/points/delete?wait=true")))
                .allSatisfy(r -> assertThat(r.body().has("points")).isTrue());
    }

    @Test
    void deleteSourceRemovesEveryVersionOfTheSourceOnly() {
        seed(7, 1, "v1", 2);
        seed(7, 2, "v2", 1);
        seed(8, 1, "other", 1);

        store.deleteSource("kb", 7, Deadline.unbounded());

        assertThat(metas(7)).isEmpty();
        assertThat(metas(8)).hasSize(1);
    }

    @Test
    void scrollAllPagesThroughLargeCollections() {
        givenCollection();
        List<VectorPoint> points = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            points.add(point(1, 1, "h", i));
        }
        store.upsertPoints("kb", points, Deadline.unbounded());
        fake.requests.clear();

        List<PointMeta> metas = store.scrollAll("kb", Deadline.unbounded());

        assertThat(metas).hasSize(300);
        assertThat(fake.requests.stream().filter(r -> r.path().endsWith("/scroll"))).hasSize(2);
        assertThat(fake.requests.get(0).body().get("with_vector").asBoolean()).isFalse();
    }

    // ==================== 查询 / 别名 ====================

    @Test
    void querySendsMandatoryFiltersAndNeverRequestsVectors() {
        seed(7, 1, "h", 1);
        fake.requests.clear();

        List<VectorSearchHit> hits = store.query("kb", new float[DIMS], 20, 1L, FP, null, Deadline.unbounded());

        assertThat(hits).hasSize(1);
        assertThat(hits.get(0).chunkId()).isEqualTo(7);
        assertThat(hits.get(0).embeddingFingerprint()).isEqualTo(FP);
        FakeQdrant.Request query = fake.requests.get(0);
        assertThat(query.path()).isEqualTo("/collections/kb/points/query");
        List<String> filters = new ArrayList<>();
        for (var cond : query.body().get("filter").get("must")) {
            filters.add(cond.get("key").asText() + "=" + cond.get("match").get("value").asText());
        }
        assertThat(filters).containsExactlyInAnyOrder("position_id=1", "status=ENABLED", "embedding_fingerprint=" + FP);
        assertThat(query.body().get("with_vector").asBoolean()).isFalse();
        assertThat(query.body().get("with_payload").asBoolean()).isTrue();
        assertThat(query.body().get("limit").asInt()).isEqualTo(20);
        assertThat(query.body().has("score_threshold")).isFalse();   // 未标定不发送

        store.query("kb", new float[DIMS], 20, 1L, FP, 0.35, Deadline.unbounded());
        assertThat(fake.requests.get(1).body().get("score_threshold").asDouble()).isEqualTo(0.35);
    }

    @Test
    void queryWithoutPositionReturnsEmptyAndSendsNothing() {
        // 禁止无过滤查询：缺少岗位参数时不发请求
        assertThat(store.query("kb", new float[DIMS], 20, null, FP, null, Deadline.unbounded())).isEmpty();
        assertThat(store.query("kb", new float[DIMS], 20, null, null, null, Deadline.unbounded())).isEmpty();
        assertThat(fake.requests).isEmpty();
    }

    @Test
    void aliasResolutionAndAtomicSwitch() {
        assertThat(store.resolveAlias("knowledge_active", Deadline.unbounded())).isNull();
        store.switchAlias("knowledge_active", "kb", Deadline.unbounded());
        assertThat(store.resolveAlias("knowledge_active", Deadline.unbounded())).isEqualTo("kb");

        FakeQdrant.Request switchRequest = fake.requests.get(1);
        assertThat(switchRequest.path()).isEqualTo("/collections/aliases");
        assertThat(switchRequest.body().get("actions")).hasSize(2);   // 先解绑再指向，单次事务
        assertThat(switchRequest.body().get("actions").get(0).get("delete_alias").get("alias_name").asText())
                .isEqualTo("knowledge_active");
        assertThat(switchRequest.body().get("actions").get(1).get("create_alias").get("collection_name").asText())
                .isEqualTo("kb");
    }

    @Test
    void apiKeyHeaderIsOnlySentWhenConfigured() {
        givenCollection();
        store.describeCollection("kb", Deadline.unbounded());
        assertThat(fake.authHeaders).containsExactly((String) null);   // 未配置 Key：不发 api-key 头

        fake.authHeaders.clear();
        new QdrantVectorStore(props("qdrant-secret"), WebClient.builder().build())
                .describeCollection("kb", Deadline.unbounded());
        assertThat(fake.authHeaders).containsExactly("qdrant-secret");
    }

    // ==================== 防护与错误分类 ====================

    @Test
    void rejectsUnsafeNamesWithoutSendingRequests() {
        for (String bad : List.of("kb/points", "kb?wait=true", "kb x", "", "知识")) {
            assertError(VectorStoreError.BAD_RESPONSE, () -> store.describeCollection(bad, Deadline.unbounded()));
        }
        assertError(VectorStoreError.BAD_RESPONSE,
                () -> store.upsertPoints("../etc", List.of(point(1, 1, "h", 0)), Deadline.unbounded()));
        assertThat(fake.requests).isEmpty();
    }

    @Test
    void missingQdrantUrlIsConnectErrorWithoutRequest() {
        RagProperties blank = new RagProperties();
        assertThatThrownBy(() -> new QdrantVectorStore(blank, WebClient.builder().build())
                .count("kb", Deadline.unbounded()))
                .isInstanceOf(VectorStoreException.class)
                .extracting(e -> ((VectorStoreException) e).getError())
                .isEqualTo(VectorStoreError.CONNECT);
        assertThat(fake.requests).isEmpty();
    }

    @Test
    void httpErrorsAreClassified() {
        fake.overrideStatus = 404;
        assertError(VectorStoreError.NOT_FOUND, () -> store.describeCollection("kb", Deadline.unbounded()));
        fake.overrideStatus = 401;
        assertError(VectorStoreError.AUTH, () -> store.count("kb", Deadline.unbounded()));
        fake.overrideStatus = 403;
        assertError(VectorStoreError.AUTH, () -> store.count("kb", Deadline.unbounded()));
        fake.overrideStatus = 400;
        assertError(VectorStoreError.BAD_REQUEST, () -> store.count("kb", Deadline.unbounded()));
        fake.overrideStatus = 429;
        assertError(VectorStoreError.RATE_LIMITED, () -> store.count("kb", Deadline.unbounded()));
        fake.overrideStatus = 503;
        assertError(VectorStoreError.SERVER_ERROR, () -> store.count("kb", Deadline.unbounded()));
    }

    @Test
    void nonOkEnvelopeIsBadResponse() {
        fake.overrideStatus = 200;
        fake.overrideBody = "{\"status\":{\"error\":\"wrong input\"}}";
        assertError(VectorStoreError.BAD_RESPONSE, () -> store.count("kb", Deadline.unbounded()));
        fake.overrideBody = "not json";
        assertError(VectorStoreError.BAD_RESPONSE, () -> store.count("kb", Deadline.unbounded()));
    }

    @Test
    void timeoutsAndUnreachableServerAreDistinguished() {
        RagProperties quickProps = props(null);
        quickProps.getQdrant().setTimeoutMs(150);
        QdrantVectorStore quick = new QdrantVectorStore(quickProps, WebClient.builder().build());
        fake.delayMs = 2000;
        long started = System.nanoTime();
        assertError(VectorStoreError.TIMEOUT, () -> quick.count("kb", Deadline.unbounded()));
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(2));

        // 剩余预算小于默认超时：取较小值
        fake.delayMs = 2000;
        assertError(VectorStoreError.TIMEOUT, () -> store.count("kb", Deadline.after(100)));

        String url = fake.url();
        fake.close();
        RagProperties gone = props(null);
        assertError(VectorStoreError.CONNECT, () -> new QdrantVectorStore(gone, WebClient.builder().build())
                .count("kb", Deadline.unbounded()));
    }

    @Test
    void expiredDeadlineFailsFastWithoutRequest() {
        assertError(VectorStoreError.TIMEOUT, () -> store.count("kb", Deadline.after(0)));
        assertThat(fake.requests).isEmpty();
    }

    // ==================== 辅助 ====================

    private void assertError(VectorStoreError expected, org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(VectorStoreException.class)
                .extracting(e -> ((VectorStoreException) e).getError())
                .isEqualTo(expected);
    }
}
