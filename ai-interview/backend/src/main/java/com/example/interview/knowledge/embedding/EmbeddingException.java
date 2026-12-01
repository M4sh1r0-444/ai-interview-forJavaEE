package com.example.interview.knowledge.embedding;

/**
 * Embedding 调用异常。message 只含分类与状态信息，不含 API Key、请求正文或向量内容。
 */
public class EmbeddingException extends RuntimeException {

    private final EmbeddingError error;

    public EmbeddingException(EmbeddingError error, String message) {
        super(message);
        this.error = error;
    }

    public EmbeddingException(EmbeddingError error, String message, Throwable cause) {
        super(message, cause);
        this.error = error;
    }

    public EmbeddingError getError() {
        return error;
    }
}
