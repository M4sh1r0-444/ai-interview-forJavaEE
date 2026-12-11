package com.example.interview.knowledge.vector;

/**
 * 向量库操作失败的分类。上游据此决定拒绝继续混写（不兼容）还是把任务标记失败等待重试。
 */
public enum VectorStoreError {
    /** collection 不存在（404） */
    NOT_FOUND,
    /** 既有 collection 的维度或距离与当前 profile 不兼容：拒绝混写，不自动删除再建 */
    INCOMPATIBLE,
    /** 既有 collection 中的 point 来自其它 fingerprint / index_version：拒绝混写 */
    FINGERPRINT_MISMATCH,
    /** Qdrant 鉴权失败（401 / 403） */
    AUTH,
    TIMEOUT,
    /** 连接失败 / 服务不可达 */
    CONNECT,
    /** 服务端错误（5xx）或请求被拒绝（4xx） */
    SERVER_ERROR,
    /** 响应不符合 Qdrant REST 约定，或 wait=true 未得到 completed */
    BAD_RESPONSE,
    RATE_LIMITED,
    BAD_REQUEST
}
