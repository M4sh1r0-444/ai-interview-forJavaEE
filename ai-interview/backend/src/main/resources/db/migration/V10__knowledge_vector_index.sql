-- ============================================================
-- V10：知识向量索引（向量 RAG 改造 · 公共契约 §5）
--   1) knowledge_chunk 增量：content_version / content_hash / updated_at。
--      原表 status 的业务状态（ENABLED/DISABLED）与索引状态分离；
--      FULLTEXT ft_chunk_text 与 idx_chunk_position 原样保留，全文检索不受影响。
--   2) knowledge_index_job：一次 BOOTSTRAP / REBUILD / INCREMENTAL / DELETE 操作。
--   3) knowledge_index_task：某知识来源一个版本的全部子片段处理单元。
--   本迁移不调用外部服务；存量记录 content_hash 暂为 NULL，
--   由 Java 批量程序带版本条件回填（旧记录不因迁移而视为已索引）。
--   阶段一只预建任务表（供阶段三 worker 使用），不启用轮询。
-- ============================================================

-- ========== 1. 既有表：知识片段增量（兼容默认值，对历史行透明） ==========
ALTER TABLE knowledge_chunk
    ADD COLUMN content_version BIGINT       NOT NULL DEFAULT 1 COMMENT '内容版本：检索相关字段经服务层变更时递增' AFTER status,
    ADD COLUMN content_hash    CHAR(64)     NULL COMMENT '规范序列化 SHA-256（source-hash-v1）；旧记录由批量程序回填',
    ADD COLUMN updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '最近更新时间';

-- ========== 13. 索引任务（job）：一次全量/增量构建 ==========
CREATE TABLE knowledge_index_job (
    id                     BIGINT       PRIMARY KEY AUTO_INCREMENT,
    job_type               VARCHAR(20)  NOT NULL COMMENT 'BOOTSTRAP / REBUILD / INCREMENTAL / DELETE',
    requested_by           VARCHAR(50)  NULL COMMENT '发起人用户名；CLI 可空',
    target_collection      VARCHAR(200) NOT NULL COMMENT '显式物理 collection（禁止 alias）',
    index_version          VARCHAR(50)  NOT NULL COMMENT '可读发布名，如 rag-v1',
    embedding_fingerprint  CHAR(64)     NOT NULL COMMENT '严格兼容标识（EmbeddingProfile fingerprint）',
    embedding_profile_json JSON         NULL COMMENT '不含凭据的 profile 快照',
    status                 VARCHAR(20)  NOT NULL COMMENT 'QUEUED / RUNNING / SUCCEEDED / FAILED / CANCELLED',
    scan_cursor            BIGINT       NOT NULL DEFAULT 0 COMMENT '已提交扫描位置（knowledge_chunk.id）',
    scan_upper_id          BIGINT       NOT NULL DEFAULT 0 COMMENT '扫描上界：启动时 ENABLED 最大 id',
    scan_completed         TINYINT      NOT NULL DEFAULT 0 COMMENT '扫描是否完成',
    active_rebuild_key     VARCHAR(100) NULL COMMENT '全局重建存活期间为 ALL，终态清空；唯一约束阻止并发重复重建',
    manual_retry_count     INT          NOT NULL DEFAULT 0,
    created_at             DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    started_at             DATETIME(3)  NULL,
    finished_at            DATETIME(3)  NULL,
    error_code             VARCHAR(50)  NULL,
    error_summary          VARCHAR(500) NULL,
    UNIQUE KEY uk_job_active_rebuild (active_rebuild_key),
    KEY idx_job_status_created (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识向量索引任务（job）';

-- ========== 14. 索引任务明细（task）：某来源一个版本的全部子片段 ==========
CREATE TABLE knowledge_index_task (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    job_id          BIGINT       NOT NULL,
    chunk_id        BIGINT       NOT NULL COMMENT 'knowledge_chunk.id',
    source_version  BIGINT       NOT NULL COMMENT '处理时的 content_version',
    source_hash     CHAR(64)     NOT NULL COMMENT '处理时的 content_hash',
    operation       VARCHAR(20)  NOT NULL COMMENT 'UPSERT / DELETE',
    status          VARCHAR(20)  NOT NULL COMMENT 'PENDING / RUNNING / RETRY_WAIT / SUCCEEDED / FAILED / SKIPPED',
    attempts        INT          NOT NULL DEFAULT 0,
    next_retry_at   DATETIME(3)  NULL,
    lease_owner     VARCHAR(100) NULL,
    lease_token     VARCHAR(64)  NULL,
    lease_until     DATETIME(3)  NULL,
    segment_count   INT          NULL COMMENT '成功时写入的子片段数',
    last_error_code VARCHAR(50)  NULL,
    last_error      VARCHAR(500) NULL,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    UNIQUE KEY uk_task_source_version (job_id, chunk_id, source_version, operation),
    KEY idx_task_claim (status, next_retry_at, lease_until),
    KEY idx_task_job_status (job_id, status),
    CONSTRAINT fk_task_job FOREIGN KEY (job_id) REFERENCES knowledge_index_job(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识向量索引任务明细（task）';
