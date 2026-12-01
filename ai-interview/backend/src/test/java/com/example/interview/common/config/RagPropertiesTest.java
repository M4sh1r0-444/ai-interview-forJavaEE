package com.example.interview.common.config;

import com.example.interview.knowledge.config.RagClientConfig;
import com.example.interview.knowledge.embedding.EmbeddingError;
import com.example.interview.knowledge.embedding.EmbeddingException;
import com.example.interview.knowledge.embedding.EmbeddingProvider;
import com.example.interview.knowledge.model.Deadline;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;

import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 向量 RAG 改造 P1-01：RagProperties 分模式校验。fulltext 下无向量端点 / Key 也能启动；
 * 非法维度、数量、预算被识别为绑定失败。拒绝断言同时校验「因哪个字段被拒」，避免因无关原因
 * 失败的假通过。不发起任何网络请求。
 */
class RagPropertiesTest {

    @Configuration
    @EnableConfigurationProperties(RagProperties.class)
    @Import(RagClientConfig.class)
    static class TestConfig {
    }

    private static ApplicationContextRunner runner() {
        return new ApplicationContextRunner().withUserConfiguration(TestConfig.class);
    }

    /** 提取启动失败中的全部校验字段（形如 rag.embedding.dimensions）。 */
    private static Set<String> rejectedFields(Throwable failure) {
        Set<String> fields = new TreeSet<>();
        for (Throwable t = failure; t != null; t = t.getCause()) {
            if (t instanceof BindValidationException bve) {
                for (ObjectError error : bve.getValidationErrors().getAllErrors()) {
                    if (error instanceof FieldError field) {
                        fields.add(field.getObjectName() + "." + field.getField());
                    }
                }
            }
        }
        return fields;
    }

    /** 断言给定配置使上下文启动失败，且失败原因包含指定字段（最后两个参数前为属性值）。 */
    private void assertRejectedFor(String expectedField, String... propertyValues) {
        runner().withPropertyValues(propertyValues).run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(rejectedFields(ctx.getStartupFailure()))
                    .as("配置 %s 应因 %s 被拒绝", String.join(" , ", propertyValues), expectedField)
                    .contains(expectedField);
        });
    }

    @Test
    void fulltextModeStartsWithoutVectorEndpointOrKey() {
        runner().withPropertyValues("rag.mode=fulltext").run(ctx -> {
            assertThat(ctx).hasNotFailed();
            RagProperties props = ctx.getBean(RagProperties.class);
            assertThat(props.isVectorMode()).isFalse();
            assertThat(props.hasEmbeddingConfig()).isFalse();
            // 公共契约初始值
            assertThat(props.getTotalTimeoutMs()).isEqualTo(2500);
            assertThat(props.getVectorBudgetMs()).isEqualTo(1800);
            assertThat(props.getCandidateLimit()).isEqualTo(20);
            assertThat(props.getTopK()).isEqualTo(5);
            assertThat(props.getMinScore()).isNull();
            assertThat(props.getContextMaxChars()).isEqualTo(3000);
            assertThat(props.getPerSourceMaxChars()).isEqualTo(900);
            assertThat(props.getEmbedding().getModel()).isEqualTo("text-embedding-v4");
            assertThat(props.getEmbedding().getDimensions()).isEqualTo(1024);
            assertThat(props.getEmbedding().getBatchSize()).isEqualTo(10);
            assertThat(props.getEmbedding().getTimeoutMs()).isEqualTo(1200);
            assertThat(props.getQdrant().getReadAlias()).isEqualTo("knowledge_active");
            assertThat(props.getQdrant().getWriteCollection()).isEqualTo("knowledge_v1");
            assertThat(props.getQdrant().getTimeoutMs()).isEqualTo(400);
            assertThat(props.getIndex().getVersion()).isEqualTo("rag-v1");
            assertThat(props.getIndex().isWorkerEnabled()).isFalse();
            assertThat(props.getIndex().isAdminWriteEnabled()).isTrue();
            assertThat(props.getIndex().getPollIntervalMs()).isEqualTo(5000);
            assertThat(props.getIndex().getLeaseMs()).isEqualTo(60000);
            assertThat(props.getIndex().getMaxAttempts()).isEqualTo(5);
            assertThat(props.getIndex().getEmbeddingTimeoutMs()).isEqualTo(30000);
            assertThat(props.getIndex().getQdrantTimeoutMs()).isEqualTo(10000);
            assertThat(props.getIndex().getTaskTimeoutMs()).isEqualTo(45000);
            // 适配器随配置创建，但未配置时调用直接 NOT_CONFIGURED，不发请求
            EmbeddingProvider provider = ctx.getBean(EmbeddingProvider.class);
            assertThat(provider.configured()).isFalse();
            assertThatThrownBy(() -> provider.embedQuery("缓存击穿", Deadline.unbounded()))
                    .isInstanceOf(EmbeddingException.class)
                    .extracting(e -> ((EmbeddingException) e).getError())
                    .isEqualTo(EmbeddingError.NOT_CONFIGURED);
        });
    }

    @Test
    void defaultsApplyWhenNoRagPropertiesAreGiven() {
        // 不提供任何 rag.* 配置（全新环境）：默认 fulltext，正常启动
        runner().run(ctx -> {
            assertThat(ctx).hasNotFailed();
            assertThat(ctx.getBean(RagProperties.class).getMode()).isEqualTo("fulltext");
        });
    }

    @Test
    void invalidDimensionIsRejected() {
        assertRejectedFor("rag.embedding.dimensions", "rag.embedding.dimensions=0");
        assertRejectedFor("rag.embedding.dimensions", "rag.embedding.dimensions=-1");
        assertRejectedFor("rag.embedding.dimensions", "rag.embedding.dimensions=8193");
        assertRejectedFor("rag.embedding.batchSize", "rag.embedding.batch-size=0");
        assertRejectedFor("rag.embedding.batchSize", "rag.embedding.batch-size=101");
        assertRejectedFor("rag.embedding.timeoutMs", "rag.embedding.timeout-ms=0");
        // 合法取值不被误拒
        runner().withPropertyValues("rag.embedding.dimensions=64", "rag.embedding.batch-size=1")
                .run(ctx -> assertThat(ctx).hasNotFailed());
    }

    @Test
    void invalidCountsAreRejected() {
        assertRejectedFor("rag.topK", "rag.top-k=0");
        assertRejectedFor("rag.candidateLimit", "rag.candidate-limit=0");
        assertRejectedFor("rag.candidateLimit", "rag.candidate-limit=101");
        // top-k 不能超过 candidate-limit（5 个不同来源必须来自候选集）
        assertRejectedFor("rag.topKWithinCandidates", "rag.candidate-limit=4");
        assertRejectedFor("rag.contextMaxChars", "rag.context-max-chars=0");
        // 单来源字符上限不能超过知识区总预算
        assertRejectedFor("rag.perSourceWithinContext", "rag.per-source-max-chars=3001");
    }

    @Test
    void invalidBudgetsAreRejected() {
        // 向量预算必须为全文回退留出时间，不能超过总预算（等于总预算是允许的上限）
        assertRejectedFor("rag.vectorBudgetWithinTotal", "rag.vector-budget-ms=2501");
        runner().withPropertyValues("rag.vector-budget-ms=2500").run(ctx -> assertThat(ctx).hasNotFailed());
        assertRejectedFor("rag.totalTimeoutMs", "rag.total-timeout-ms=0");
        assertRejectedFor("rag.qdrant.timeoutMs", "rag.qdrant.timeout-ms=0");
        // 单来源执行上限必须严格小于租约
        assertRejectedFor("rag.taskTimeoutWithinLease", "rag.index.task-timeout-ms=60000");
        assertRejectedFor("rag.taskTimeoutWithinLease", "rag.index.task-timeout-ms=60001");
        assertRejectedFor("rag.index.maxAttempts", "rag.index.max-attempts=0");
        assertRejectedFor("rag.index.leaseMs", "rag.index.lease-ms=0");
        assertRejectedFor("rag.index.pollIntervalMs", "rag.index.poll-interval-ms=0");
        assertRejectedFor("rag.index.embeddingTimeoutMs", "rag.index.embedding-timeout-ms=0");
        assertRejectedFor("rag.index.qdrantTimeoutMs", "rag.index.qdrant-timeout-ms=0");
        // 物理 collection 不能与读别名同名
        assertRejectedFor("rag.writeCollectionDistinctFromAlias", "rag.qdrant.write-collection=knowledge_active");
        assertRejectedFor("rag.qdrant.readAlias", "rag.qdrant.read-alias=");
        assertRejectedFor("rag.index.version", "rag.index.version=");
    }

    @Test
    void invalidModeAndMinScoreAreRejected() {
        assertRejectedFor("rag.mode", "rag.mode=hybrid");
        assertRejectedFor("rag.minScore", "rag.min-score=1.5");
        assertRejectedFor("rag.minScore", "rag.min-score=-2");
        // 空字符串（Compose 透传 RAG_MIN_SCORE= 为空）必须绑定为 null 而不是启动失败
        runner().withPropertyValues("rag.min-score=").run(ctx -> {
            assertThat(ctx).hasNotFailed();
            assertThat(ctx.getBean(RagProperties.class).getMinScore()).isNull();
        });
        runner().withPropertyValues("rag.min-score=0.35").run(ctx -> {
            assertThat(ctx).hasNotFailed();
            assertThat(ctx.getBean(RagProperties.class).getMinScore()).isEqualTo(0.35);
        });
    }

    @Test
    void incompleteVectorConfigStartsForFulltextFallback() {
        runner().withPropertyValues("rag.mode=vector").run(ctx -> {
            assertThat(ctx).hasNotFailed();
            assertThat(ctx.getBean(RagProperties.class).isVectorModeConfigured()).isFalse();
            assertThat(ctx.getBean(EmbeddingProvider.class).configured()).isFalse();
        });
        // 大小写不敏感；配置齐全则可启动（仅校验完整性，启动不发起网络请求）
        runner().withPropertyValues("rag.mode=Vector",
                        "rag.embedding.api-url=https://example.invalid/v1/embeddings",
                        "rag.embedding.api-key=secret", "rag.qdrant.url=http://127.0.0.1:6333")
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    RagProperties props = ctx.getBean(RagProperties.class);
                    assertThat(props.isVectorMode()).isTrue();
                    assertThat(props.hasEmbeddingConfig()).isTrue();
                    assertThat(ctx.getBean(EmbeddingProvider.class).configured()).isTrue();
                });
    }

    @Test
    void apiKeyNeverAppearsInToString() {
        runner().withPropertyValues("rag.embedding.api-key=sk-very-secret", "rag.qdrant.api-key=qdrant-secret")
                .run(ctx -> {
                    RagProperties props = ctx.getBean(RagProperties.class);
                    assertThat(props.toString()).doesNotContain("sk-very-secret").doesNotContain("qdrant-secret");
                    assertThat(props.getEmbedding().toString()).doesNotContain("sk-very-secret");
                    assertThat(props.getQdrant().toString()).doesNotContain("qdrant-secret");
                });
    }
}
