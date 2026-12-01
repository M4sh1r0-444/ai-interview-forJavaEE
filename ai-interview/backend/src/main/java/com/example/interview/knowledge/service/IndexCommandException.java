package com.example.interview.knowledge.service;

/**
 * 索引命令在进入任务前被拒绝（配置缺失、把别名当写入目标、并发重建、恢复配置不一致等）。
 * {@code code} 进入 CLI 的错误输出与退出码；此类失败不创建无法执行的 job。
 */
public class IndexCommandException extends RuntimeException {

    private final String code;

    public IndexCommandException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
