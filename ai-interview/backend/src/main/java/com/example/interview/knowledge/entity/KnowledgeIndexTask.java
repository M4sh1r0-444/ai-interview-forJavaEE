package com.example.interview.knowledge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识向量索引任务明细（V10 表 14，公共契约 §5.3）：一行处理某知识来源的一个版本，
 * 负责该版本的全部子片段。唯一约束 (job_id, chunk_id, source_version, operation)：
 * 同一 job 内同一来源版本幂等，重试复用同一行而不是新增。
 *
 * <p>领取索引按 (status, next_retry_at, lease_until) 建立，供阶段三 worker 轮询；
 * 租约字段（lease_owner/token/until）阶段一 CLI 顺序执行不使用，保留给 worker。</p>
 */
@Data
@TableName("knowledge_index_task")
public class KnowledgeIndexTask {

    public static final String OP_UPSERT = "UPSERT";
    public static final String OP_DELETE = "DELETE";

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_RETRY_WAIT = "RETRY_WAIT";
    public static final String STATUS_SUCCEEDED = "SUCCEEDED";
    public static final String STATUS_FAILED = "FAILED";
    /** 有明确跳过原因（来源已禁用/删除、构建期间版本变化、内容为空），不计为成功 */
    public static final String STATUS_SKIPPED = "SKIPPED";

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long jobId;
    private Long chunkId;
    private Long sourceVersion;
    private String sourceHash;
    private String operation;
    private String status;
    private Integer attempts;
    private LocalDateTime nextRetryAt;
    private String leaseOwner;
    private String leaseToken;
    private LocalDateTime leaseUntil;
    /** 成功时写入的子片段数 */
    private Integer segmentCount;
    private String lastErrorCode;
    private String lastError;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
