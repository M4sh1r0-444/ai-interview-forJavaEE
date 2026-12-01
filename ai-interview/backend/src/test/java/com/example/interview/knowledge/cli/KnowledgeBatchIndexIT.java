package com.example.interview.knowledge.cli;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * 向量 RAG 改造 P1-06：批量索引在<b>真实 Qdrant + 测试库 + STUB Embedding</b> 上的端到端验证。
 * 必须显式开启 {@code RAG_QDRANT_IT=true}，未开启时整类跳过——不把「Qdrant 未启动」记为已通过。
 * 断言与默认运行的 {@link KnowledgeBatchIndexFlowIT} 相同（见 {@link KnowledgeBatchIndexSupport}）。
 */
@EnabledIfEnvironmentVariable(named = "RAG_QDRANT_IT", matches = "true",
        disabledReason = "需要真实 Qdrant：设置 RAG_QDRANT_IT=true（可选 RAG_QDRANT_IT_URL）后运行")
class KnowledgeBatchIndexIT extends KnowledgeBatchIndexSupport {

    @Override
    protected String vectorStoreUrl() {
        return System.getenv().getOrDefault("RAG_QDRANT_IT_URL", "http://127.0.0.1:6333");
    }
}
