package com.example.interview.knowledge.embedding;

/**
 * Embedding 调用失败的分类（公共契约 P1-03）：超时、401/403、429、5xx、响应缺项、
 * 重复 index、维度错误等。上层据此决定重试还是直接失败，实现不返回随机或全零向量。
 */
public enum EmbeddingError {
    /** 向量端点 / Key / 模型未配置 */
    NOT_CONFIGURED,
    /** 输入为空或超过提供方 token 上限（HTTP 400）：明确失败并记录来源，不静默截断 */
    INVALID_INPUT,
    TIMEOUT,
    /** 连接失败 / DNS / 网络不可达 */
    CONNECT,
    /** 401 / 403 */
    AUTH,
    /** 429 */
    RATE_LIMITED,
    /** 5xx */
    SERVER_ERROR,
    /** 404：端点或模型不存在 */
    NOT_FOUND,
    /** 其它 4xx */
    BAD_REQUEST,
    /** 响应不是合法 JSON、缺 data、缺项、index 重复或越界 */
    BAD_RESPONSE,
    /** 返回向量维度与配置维度不符 */
    DIMENSION_MISMATCH,
    /** 向量含 NaN/Infinity、非数值或全零 */
    INVALID_VECTOR
}
