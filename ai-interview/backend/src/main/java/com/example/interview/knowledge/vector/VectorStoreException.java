package com.example.interview.knowledge.vector;

/**
 * 向量库操作异常。message 只含分类、collection 与状态信息，不含 API Key 或向量内容。
 */
public class VectorStoreException extends RuntimeException {

    private final VectorStoreError error;

    public VectorStoreException(VectorStoreError error, String message) {
        super(message);
        this.error = error;
    }

    public VectorStoreException(VectorStoreError error, String message, Throwable cause) {
        super(message, cause);
        this.error = error;
    }

    public VectorStoreError getError() {
        return error;
    }
}
