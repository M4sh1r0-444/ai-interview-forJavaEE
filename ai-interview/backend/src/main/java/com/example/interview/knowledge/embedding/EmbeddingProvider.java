package com.example.interview.knowledge.embedding;

import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.EmbeddingProfile;

import java.util.List;

/**
 * 平台统一 Embedding 入口（公共契约 §6）。查询与文档入口分开，各自使用不同的默认超时
 * （在线 {@code rag.embedding.timeout-ms}，后台 {@code rag.index.embedding-timeout-ms}），
 * 并再取「当前剩余预算」的较小值。单次调用不自动重试；是否重试交给上层任务。
 *
 * <p>使用共享的平台级配置，不读取用户级聊天模型或 Key；聊天仍沿用 RoutingAiProvider。</p>
 */
public interface EmbeddingProvider {

    /** 单条查询文本向量化（在线检索路径）。文本为空抛 {@link EmbeddingException}。 */
    float[] embedQuery(String text, Deadline deadline);

    /** 批量文档向量化（后台索引路径），返回顺序与输入一致；按配置批大小分批，每批一次请求。 */
    List<float[]> embedDocuments(List<String> texts, Deadline deadline);

    /** 当前共享 profile（含 fingerprint），不包含任何凭据。 */
    EmbeddingProfile profile();

    /** 端点 / Key / 模型是否齐备；false 时调用会抛 NOT_CONFIGURED 而不是发出请求。 */
    boolean configured();
}
