package com.example.interview.knowledge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识向量索引任务（V10 表 13，向量 RAG 改造公共契约 §5.2）：一行表示一次
 * BOOTSTRAP / REBUILD / INCREMENTAL / DELETE 操作。计数从 task 聚合，不在本表累加，
 * 避免重试使计数重复累加；SUCCEEDED 仅表示索引构建完成，不表示别名已经切换。
 *
 * <p>全局重建存活期间 {@code active_rebuild_key = ALL}，终态清空；数据库唯一约束
 * 阻止并发重复重建。阶段一仅 CLI 写入，阶段三 worker 复用同一状态结构。</p>
 */
@Data
@TableName("knowledge_index_job")
public class KnowledgeIndexJob {

    public static final String TYPE_BOOTSTRAP = "BOOTSTRAP";
    public static final String TYPE_REBUILD = "REBUILD";
    public static final String TYPE_INCREMENTAL = "INCREMENTAL";
    public static final String TYPE_DELETE = "DELETE";

    public static final String STATUS_QUEUED = "QUEUED";
    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_SUCCEEDED = "SUCCEEDED";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    /** 全局重建的互斥键：存活期间占用，终态清空（唯一列保证至多一个） */
    public static final String ACTIVE_REBUILD_KEY_ALL = "ALL";

    @TableId(type = IdType.AUTO)
    private Long id;
    private String jobType;
    /** 发起人用户名；CLI 可空 */
    private String requestedBy;
    /** 显式物理 collection（禁止 alias） */
    private String targetCollection;
    private String indexVersion;
    private String embeddingFingerprint;
    /** 不含凭据的 EmbeddingProfile 快照（JSON） */
    private String embeddingProfileJson;
    private String status;
    /** 已提交扫描位置（knowledge_chunk.id） */
    private Long scanCursor;
    /** 扫描上界：启动时 ENABLED 最大 id */
    private Long scanUpperId;
    /** TINYINT：0/1 */
    private Integer scanCompleted;
    private String activeRebuildKey;
    private Integer manualRetryCount;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private String errorCode;
    private String errorSummary;
}
