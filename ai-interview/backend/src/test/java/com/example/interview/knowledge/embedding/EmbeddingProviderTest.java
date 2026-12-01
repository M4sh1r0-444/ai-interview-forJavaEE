package com.example.interview.knowledge.embedding;

import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.StubEmbeddingServer;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.EmbeddingProfile;
import com.example.interview.knowledge.service.KnowledgeSegmenter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;

import static com.example.interview.knowledge.StubEmbeddingServer.hashVector;
import static com.example.interview.knowledge.StubEmbeddingServer.hashVectors;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 向量 RAG 改造 P1-03：OpenAI 兼容 Embedding 客户端，用本地 <b>STUB</b> HTTP 服务覆盖
 * 成功、乱序、多批次、鉴权、超时与异常响应。stub 返回的是占位向量，本测试只验证协议与
 * 错误分类，不代表真实语义效果。
 */
class EmbeddingProviderTest {

    private static final int DIMS = 8;

    private StubEmbeddingServer stub;
    private RagProperties props;
    private OpenAiCompatibleEmbeddingProvider provider;

    @BeforeEach
    void setUp() throws Exception {
        stub = new StubEmbeddingServer();
        stub.vectorFn = hashVectors(DIMS);
        stub.start();
        props = new RagProperties();
        props.getEmbedding().setApiUrl(stub.url());
        props.getEmbedding().setApiKey(StubEmbeddingServer.API_KEY);
        props.getEmbedding().setDimensions(DIMS);
        props.getEmbedding().setBatchSize(2);   // 小批量以便覆盖多批次
        provider = newProvider(props);
    }

    @AfterEach
    void tearDown() {
        stub.close();
    }

    private static OpenAiCompatibleEmbeddingProvider newProvider(RagProperties properties) {
        return new OpenAiCompatibleEmbeddingProvider(properties, WebClient.builder().build(),
                new KnowledgeSegmenter());
    }

    private static EmbeddingError errorOf(Throwable thrown) {
        assertThat(thrown).isInstanceOf(EmbeddingException.class);
        return ((EmbeddingException) thrown).getError();
    }

    private void assertQueryFailsWith(EmbeddingError expected) {
        assertThatThrownBy(() -> provider.embedQuery("文本", Deadline.unbounded()))
                .satisfies(thrown -> assertThat(errorOf(thrown)).isEqualTo(expected));
    }

    // ==================== 成功路径 ====================

    @Test
    void batchesRequestsAndRestoresIndexOrder() {
        stub.reverseOrder = true;   // 服务端按 index 降序返回
        List<String> texts = List.of("甲", "乙", "丙", "丁", "戊");
        List<float[]> vectors = provider.embedDocuments(texts, Deadline.unbounded());

        assertThat(vectors).hasSize(5);
        assertThat(stub.calls.get()).isEqualTo(3);   // 5 条 / 批大小 2 → 3 次请求
        // 按 data[].index 还原：每条向量与对应文本的确定性向量一致
        for (int i = 0; i < texts.size(); i++) {
            assertThat(vectors.get(i)).containsExactly(hashVector(texts.get(i), DIMS));
        }
    }

    @Test
    void sendsBearerKeyModelDimensionsAndNoUnverifiedExtensions() {
        provider.embedQuery("缓存击穿怎么处理", Deadline.unbounded());

        assertThat(stub.calls.get()).isEqualTo(1);
        assertThat(stub.authHeaders).containsExactly("Bearer " + StubEmbeddingServer.API_KEY);
        var body = stub.requests.get(0);
        assertThat(body.get("model").asText()).isEqualTo("text-embedding-v4");
        assertThat(body.get("dimensions").asInt()).isEqualTo(DIMS);
        assertThat(body.get("input").get(0).asText()).isEqualTo("缓存击穿怎么处理");
        // text_type 等扩展字段仅在原生接口可用：OpenAI 兼容模式不发送未经确认的字段
        List<String> fields = new java.util.ArrayList<>();
        body.fieldNames().forEachRemaining(fields::add);
        assertThat(fields).containsExactlyInAnyOrder("model", "input", "dimensions");
    }

    @Test
    void respectsConfiguredBatchSizeLimit() {
        props.getEmbedding().setBatchSize(10);
        List<String> texts = java.util.stream.Stream.generate(() -> "文本").limit(23).toList();
        provider.embedDocuments(texts, Deadline.unbounded());
        assertThat(stub.calls.get()).isEqualTo(3);   // 10 + 10 + 3
        assertThat(stub.requests.get(0).get("input").size()).isEqualTo(10);
        assertThat(stub.requests.get(1).get("input").size()).isEqualTo(10);
        assertThat(stub.requests.get(2).get("input").size()).isEqualTo(3);
    }

    @Test
    void emptyBatchMakesNoRequestAndBlankInputIsRejected() {
        assertThat(provider.embedDocuments(List.of(), Deadline.unbounded())).isEmpty();
        assertThatThrownBy(() -> provider.embedDocuments(List.of("有内容", "   "), Deadline.unbounded()))
                .satisfies(thrown -> assertThat(errorOf(thrown)).isEqualTo(EmbeddingError.INVALID_INPUT));
        assertThatThrownBy(() -> provider.embedQuery("  \n ", Deadline.unbounded()))
                .satisfies(thrown -> assertThat(errorOf(thrown)).isEqualTo(EmbeddingError.INVALID_INPUT));
        assertThat(stub.calls.get()).isZero();
    }

    // ==================== 超时与预算 ====================

    @Test
    void queryTimesOutQuicklyWithoutRetry() {
        stub.delayMs = 2000;
        props.getEmbedding().setTimeoutMs(200);
        long started = System.nanoTime();
        assertQueryFailsWith(EmbeddingError.TIMEOUT);
        // 单次在线调用不重试：只打了一次，且按在线超时快速失败
        assertThat(stub.calls.get()).isEqualTo(1);
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(2));
    }

    @Test
    void documentsUseLongerBackgroundTimeoutThanQuery() {
        stub.delayMs = 700;
        props.getEmbedding().setTimeoutMs(200);          // 在线：200ms
        props.getIndex().setEmbeddingTimeoutMs(3000);    // 后台：3s
        assertQueryFailsWith(EmbeddingError.TIMEOUT);
        // 同样的延迟，后台文档路径有更长的超时，可以成功
        assertThat(provider.embedDocuments(List.of("文档"), Deadline.unbounded())).hasSize(1);
    }

    @Test
    void remainingBudgetClampsTimeoutAndExpiredBudgetSendsNothing() {
        stub.delayMs = 2000;
        // 后台默认 30s，但预算只剩 100ms：取较小值
        assertThatThrownBy(() -> provider.embedDocuments(List.of("文档"), Deadline.after(100)))
                .satisfies(thrown -> assertThat(errorOf(thrown)).isEqualTo(EmbeddingError.TIMEOUT));
        assertThat(stub.calls.get()).isEqualTo(1);
        // 预算已耗尽：直接失败，不再发出请求
        assertThatThrownBy(() -> provider.embedDocuments(List.of("文档"), Deadline.after(0)))
                .satisfies(thrown -> assertThat(errorOf(thrown)).isEqualTo(EmbeddingError.TIMEOUT));
        assertThat(stub.calls.get()).isEqualTo(1);
    }

    // ==================== 错误分类 ====================

    @Test
    void classifiesHttpErrorsWithoutRetry() {
        assertHttp(401, EmbeddingError.AUTH);
        assertHttp(403, EmbeddingError.AUTH);
        assertHttp(429, EmbeddingError.RATE_LIMITED);
        assertHttp(500, EmbeddingError.SERVER_ERROR);
        assertHttp(503, EmbeddingError.SERVER_ERROR);
        assertHttp(400, EmbeddingError.INVALID_INPUT);   // 输入过长 / 非法：明确失败，不静默截断
        assertHttp(404, EmbeddingError.NOT_FOUND);
        assertHttp(422, EmbeddingError.BAD_REQUEST);
    }

    private void assertHttp(int status, EmbeddingError expected) {
        stub.respondWith(status, "{\"error\":{\"message\":\"boom\"}}");
        int before = stub.calls.get();
        assertQueryFailsWith(expected);
        assertThat(stub.calls.get() - before).isEqualTo(1);   // 不重试
    }

    @Test
    void wrongBearerKeyIsAuthError() {
        stub.requireBearer = true;
        props.getEmbedding().setApiKey("wrong-key");
        assertQueryFailsWith(EmbeddingError.AUTH);
        assertThat(stub.calls.get()).isEqualTo(1);
    }

    @Test
    void rejectsMalformedBodies() {
        assertRawBody("not json at all", EmbeddingError.BAD_RESPONSE);
        assertRawBody("{}", EmbeddingError.BAD_RESPONSE);
        assertRawBody("{\"data\":[]}", EmbeddingError.BAD_RESPONSE);
        assertRawBody("{\"data\":{}}", EmbeddingError.BAD_RESPONSE);
        assertRawBody("{\"data\":[{\"embedding\":[1,0,0,0,0,0,0,0]}]}", EmbeddingError.BAD_RESPONSE);   // 缺 index
        assertRawBody("{\"data\":[{\"embedding\":null,\"index\":0}]}", EmbeddingError.BAD_RESPONSE);    // 缺 embedding
        assertRawBody("{\"data\":[{\"embedding\":[1,0,0,0,0,0,0,0],\"index\":5}]}", EmbeddingError.BAD_RESPONSE);   // index 越界
    }

    @Test
    void duplicateIndexIsRejectedEvenWhenCountMatches() {
        // 条数相符但 index 重复：必有一项缺失，不能把错位的向量当成结果
        assertRawBody("{\"data\":[{\"embedding\":[1,0,0,0,0,0,0,0],\"index\":0},"
                + "{\"embedding\":[0,1,0,0,0,0,0,0],\"index\":0}]}", EmbeddingError.BAD_RESPONSE);
    }

    @Test
    void wrongDimensionAndInvalidVectorsAreRejected() {
        stub.vectorFn = hashVectors(DIMS - 1);
        assertQueryFailsWith(EmbeddingError.DIMENSION_MISMATCH);

        stub.vectorFn = inputs -> inputs.stream().map(t -> new float[DIMS]).toList();
        assertQueryFailsWith(EmbeddingError.INVALID_VECTOR);   // 全零

        assertRawBody("{\"data\":[{\"embedding\":[0,0,0,0,0,0,0,\"x\"],\"index\":0}]}",
                EmbeddingError.INVALID_VECTOR);                // 非数值
        assertRawBody("{\"data\":[{\"embedding\":[0,0,0,0,0,0,0,null],\"index\":0}]}",
                EmbeddingError.INVALID_VECTOR);                // null
    }

    private void assertRawBody(String body, EmbeddingError expected) {
        stub.respondWith(200, body);
        assertQueryFailsWith(expected);
    }

    @Test
    void unreachableEndpointIsConnectError() {
        String url = stub.url();
        stub.close();
        props.getEmbedding().setApiUrl(url);   // 端口已关闭
        assertThatThrownBy(() -> provider.embedQuery("连接", Deadline.unbounded()))
                .satisfies(thrown -> assertThat(errorOf(thrown)).isEqualTo(EmbeddingError.CONNECT));
    }

    @Test
    void errorMessagesNeverContainApiKey() {
        props.getEmbedding().setApiKey("sk-secret-key-xyz");
        try {
            stub.respondWith(401, "{\"error\":{\"message\":\"bad key\"}}");
            provider.embedQuery("文本", Deadline.unbounded());
        } catch (EmbeddingException e) {
            assertThat(e.getMessage()).doesNotContain("sk-secret-key-xyz").contains("401");
        }
    }

    // ==================== profile 与 fingerprint ====================

    @Test
    void fingerprintExcludesApiKeyAndTracksModelDimensionsAndTemplates() {
        EmbeddingProfile base = provider.profile();
        assertThat(base.fingerprint()).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(base.providerId()).isEqualTo("127.0.0.1");   // 只取 host
        assertThat(base.model()).isEqualTo("text-embedding-v4");
        assertThat(base.dimensions()).isEqualTo(DIMS);
        assertThat(base.queryTemplateVersion()).isEqualTo(KnowledgeSegmenter.QUERY_TEMPLATE_VERSION);
        assertThat(base.documentTemplateVersion()).isEqualTo(KnowledgeSegmenter.DOCUMENT_TEMPLATE_VERSION);
        assertThat(base.normalizationVersion()).isEqualTo(KnowledgeSegmenter.NORMALIZATION_VERSION);
        assertThat(base.chunkingVersion()).isEqualTo(KnowledgeSegmenter.CHUNKING_VERSION);

        // 换 Key、换端口、换批大小都不改变共享向量 profile
        RagProperties other = new RagProperties();
        other.getEmbedding().setApiUrl("http://127.0.0.1:1/embeddings");
        other.getEmbedding().setApiKey("another-key");
        other.getEmbedding().setDimensions(DIMS);
        other.getEmbedding().setBatchSize(99);
        EmbeddingProfile sameFingerprint = newProvider(other).profile();
        assertThat(sameFingerprint.fingerprint()).isEqualTo(base.fingerprint());
        assertThat(sameFingerprint.providerId()).isEqualTo("127.0.0.1");
        // 快照与 toString 不含 Key
        assertThat(base.toSnapshot().toString()).doesNotContain(StubEmbeddingServer.API_KEY);
        assertThat(base.toString()).doesNotContain(StubEmbeddingServer.API_KEY);
        assertThat(base.toSnapshot().get("fingerprint")).isEqualTo(base.fingerprint());

        // 模型变化 → 新 fingerprint（维度相同也不够）
        props.getEmbedding().setModel("text-embedding-v3");
        EmbeddingProfile newModel = newProvider(props).profile();
        assertThat(newModel.fingerprint()).isNotEqualTo(base.fingerprint());
        // 维度变化 → 新 fingerprint
        props.getEmbedding().setModel("text-embedding-v4");
        props.getEmbedding().setDimensions(DIMS + 1);
        EmbeddingProfile newDims = newProvider(props).profile();
        assertThat(newDims.fingerprint()).isNotEqualTo(base.fingerprint()).isNotEqualTo(newModel.fingerprint());
        // 提供方、模板、规范化、切分版本都参与 fingerprint
        for (EmbeddingProfile variant : List.of(
                EmbeddingProfile.of("other.example.com", "text-embedding-v4", DIMS, 10,
                        KnowledgeSegmenter.QUERY_TEMPLATE_VERSION, KnowledgeSegmenter.DOCUMENT_TEMPLATE_VERSION,
                        KnowledgeSegmenter.NORMALIZATION_VERSION, KnowledgeSegmenter.CHUNKING_VERSION),
                EmbeddingProfile.of("127.0.0.1", "text-embedding-v4", DIMS, 10,
                        KnowledgeSegmenter.QUERY_TEMPLATE_VERSION + "-x", KnowledgeSegmenter.DOCUMENT_TEMPLATE_VERSION,
                        KnowledgeSegmenter.NORMALIZATION_VERSION, KnowledgeSegmenter.CHUNKING_VERSION),
                EmbeddingProfile.of("127.0.0.1", "text-embedding-v4", DIMS, 10,
                        KnowledgeSegmenter.QUERY_TEMPLATE_VERSION, KnowledgeSegmenter.DOCUMENT_TEMPLATE_VERSION + "-x",
                        KnowledgeSegmenter.NORMALIZATION_VERSION, KnowledgeSegmenter.CHUNKING_VERSION),
                EmbeddingProfile.of("127.0.0.1", "text-embedding-v4", DIMS, 10,
                        KnowledgeSegmenter.QUERY_TEMPLATE_VERSION, KnowledgeSegmenter.DOCUMENT_TEMPLATE_VERSION,
                        KnowledgeSegmenter.NORMALIZATION_VERSION + "-x", KnowledgeSegmenter.CHUNKING_VERSION),
                EmbeddingProfile.of("127.0.0.1", "text-embedding-v4", DIMS, 10,
                        KnowledgeSegmenter.QUERY_TEMPLATE_VERSION, KnowledgeSegmenter.DOCUMENT_TEMPLATE_VERSION,
                        KnowledgeSegmenter.NORMALIZATION_VERSION, KnowledgeSegmenter.CHUNKING_VERSION + "-x"))) {
            assertThat(variant.fingerprint()).as(variant.toString()).isNotEqualTo(base.fingerprint());
        }
    }

    @Test
    void providerIdFallsBackWhenUrlIsUnparseable() {
        assertThat(OpenAiCompatibleEmbeddingProvider.providerId(null)).isEqualTo("unconfigured");
        assertThat(OpenAiCompatibleEmbeddingProvider.providerId("  ")).isEqualTo("unconfigured");
        assertThat(OpenAiCompatibleEmbeddingProvider.providerId("not a url")).isEqualTo("custom");
        assertThat(OpenAiCompatibleEmbeddingProvider.providerId("/no/host/v1/embeddings")).isEqualTo("custom");
        // 只取 host：路径与查询串不进入 fingerprint
        assertThat(OpenAiCompatibleEmbeddingProvider.providerId(
                "HTTPS://DashScope.Aliyuncs.COM/compatible-mode/v1/embeddings?x=1"))
                .isEqualTo("dashscope.aliyuncs.com");
    }
}
