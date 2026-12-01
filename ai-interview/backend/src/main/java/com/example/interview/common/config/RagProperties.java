package com.example.interview.common.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.util.Locale;

/**
 * 向量 RAG 配置（向量 RAG 改造公共契约 §4），统一绑定 {@code rag.*}。
 *
 * <p>模式语义：{@code fulltext} 与 {@code vector} 两种。{@code vector} 表示向量优先、
 * 失败或无合格命中后回退全文检索，不能因为配置名为 vector 就跳过降级。
 * 默认保持 {@code fulltext}：该模式下不发起 Embedding / Qdrant / 别名检查网络请求，
 * 向量端点与 Key 允许为空，缺少向量配置仍能启动。</p>
 *
 * <p>共享索引使用平台统一 Embedding 配置，不读取用户级聊天模型或 Key；api-key 不参与
 * toString，不落日志。</p>
 */
@Data
@Validated
@Component
@ConfigurationProperties(prefix = "rag")
public class RagProperties {

    public static final String MODE_FULLTEXT = "fulltext";
    public static final String MODE_VECTOR = "vector";

    /** fulltext（默认，仅全文检索）/ vector（向量优先 + 全文回退） */
    @NotBlank
    @Pattern(regexp = "fulltext|vector")
    private String mode = MODE_FULLTEXT;

    /** 总检索预算（ms），阶段二共享 deadline 的上限 */
    @Positive
    private long totalTimeoutMs = 2500;

    /** 向量段预算（ms），需为全文回退预留时间，不能超过总预算 */
    @Positive
    private long vectorBudgetMs = 1800;

    /** 向量候选条数 */
    @Min(1) @Max(100)
    private int candidateLimit = 20;

    /** 最终返回的不同知识来源数 */
    @Min(1)
    private int topK = 5;

    /** 向量命中最低分（可空）：阶段四用开发集标定，未标定不能通过质量门禁 */
    @DecimalMin("-1.0") @DecimalMax("1.0")
    private Double minScore;

    /** 格式化后知识区总字符预算 */
    @Min(1)
    private int contextMaxChars = 3000;

    /** 单来源字符上限（含标题与来源标识） */
    @Min(1)
    private int perSourceMaxChars = 900;

    @Valid   // 级联校验：嵌套配置的字段约束才会执行
    private final Embedding embedding = new Embedding();

    @Valid   // 级联校验：嵌套配置的字段约束才会执行
    private final Qdrant qdrant = new Qdrant();

    @Valid   // 级联校验：嵌套配置的字段约束才会执行
    private final Index index = new Index();

    /** 归一化模式名（大小写/首尾空白不敏感），避免 "Vector" 被判非法。 */
    public void setMode(String mode) {
        this.mode = mode == null ? null : mode.trim().toLowerCase(Locale.ROOT);
    }

    public boolean isVectorMode() {
        return MODE_VECTOR.equals(mode);
    }

    /** Embedding 端点/Key/模型是否齐备（后台索引与 vector 模式的实际可用前提）。 */
    public boolean hasEmbeddingConfig() {
        return embedding != null && notBlank(embedding.apiUrl) && notBlank(embedding.apiKey)
                && notBlank(embedding.model);
    }

    // ==================== 跨字段校验（单字段注解覆盖不了的约束）====================

    @AssertTrue(message = "rag.vector-budget-ms 不能超过 rag.total-timeout-ms")
    public boolean isVectorBudgetWithinTotal() {
        return vectorBudgetMs <= totalTimeoutMs;
    }

    @AssertTrue(message = "rag.top-k 不能超过 rag.candidate-limit")
    public boolean isTopKWithinCandidates() {
        return topK <= candidateLimit;
    }

    @AssertTrue(message = "rag.per-source-max-chars 不能超过 rag.context-max-chars")
    public boolean isPerSourceWithinContext() {
        return perSourceMaxChars <= contextMaxChars;
    }

    @AssertTrue(message = "rag.qdrant.write-collection 不能与 rag.qdrant.read-alias 同名（物理 collection 与别名必须可区分）")
    public boolean isWriteCollectionDistinctFromAlias() {
        return qdrant != null && !qdrant.readAlias.equals(qdrant.writeCollection);
    }

    @AssertTrue(message = "rag.index.task-timeout-ms 必须小于 rag.index.lease-ms（单来源执行上限小于租约）")
    public boolean isTaskTimeoutWithinLease() {
        return index != null && index.taskTimeoutMs < index.leaseMs;
    }

    // 配置缺失由在线检索 CONFIG_MISSING 回退全文，不阻止应用启动。
    public boolean isVectorModeConfigured() {
        if (!isVectorMode()) {
            return true;   // fulltext：允许向量端点与 Key 为空
        }
        return hasEmbeddingConfig() && qdrant != null && notBlank(qdrant.url);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    /** 平台统一 Embedding 配置（完整 /embeddings 端点，不从聊天端点推导）。 */
    @Data
    public static class Embedding {

        /** 完整 embeddings 端点，按账户地域配置 */
        private String apiUrl;
        /** 运行环境注入；不落日志、不入仓库 */
        @ToString.Exclude
        private String apiKey;
        private String model = "text-embedding-v4";
        /** 显式维度，必须与 collection 的向量 size 一致 */
        @Min(1) @Max(8192)
        private int dimensions = 1024;
        /** 单次请求条数上限；还需服从服务端条数与 token 限制 */
        @Min(1) @Max(100)
        private int batchSize = 10;
        /** 在线单次请求上限（ms），远小于聊天的 30s */
        @Positive
        private long timeoutMs = 1200;
    }

    /** Qdrant 连接与 collection 约定。 */
    @Data
    public static class Qdrant {

        /** REST 端点：开发 http://127.0.0.1:6333，容器内 http://qdrant:6333 */
        private String url;
        /** 可空：按部署配置启用 */
        @ToString.Exclude
        private String apiKey;
        /** 在线查询使用的读别名 */
        @NotBlank
        private String readAlias = "knowledge_active";
        /** 后台写入的物理 collection，必须与当前别名目标一致 */
        @NotBlank
        private String writeCollection = "knowledge_v1";
        /** 在线单次请求上限（ms） */
        @Positive
        private long timeoutMs = 400;
    }

    /** 后台索引任务参数；worker 由 worker-enabled 独立控制，离线必须为 false。 */
    @Data
    public static class Index {

        /** 可读发布名；严格兼容以 EmbeddingProfile fingerprint 为准 */
        @NotBlank
        private String version = "rag-v1";
        private boolean workerEnabled = false;
        /** 迁移窗口置 false：冻结知识创建与新重建请求 */
        private boolean adminWriteEnabled = true;
        @Positive
        private long pollIntervalMs = 5000;
        /** 租约时长（ms），可续租；不是网络请求超时 */
        @Positive
        private long leaseMs = 60000;
        /** 包含第一次执行 */
        @Min(1)
        private int maxAttempts = 5;
        /** 后台单批次 Embedding 上限（ms），不用于在线检索 */
        @Positive
        private long embeddingTimeoutMs = 30000;
        /** 后台单次 Qdrant 写入上限（ms） */
        @Positive
        private long qdrantTimeoutMs = 10000;
        /** 单来源本次执行上限（ms），必须小于租约 */
        @Positive
        private long taskTimeoutMs = 45000;
    }
}
