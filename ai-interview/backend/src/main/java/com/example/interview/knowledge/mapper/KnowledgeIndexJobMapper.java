package com.example.interview.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.interview.knowledge.entity.KnowledgeIndexJob;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

/**
 * 索引任务 job Mapper（V10）：状态流转用显式 SQL，保证终态清空 active_rebuild_key
 * （MyBatis-Plus updateById 会跳过 null 字段，无法清空唯一键）。全参数绑定，无字符串拼接。
 */
public interface KnowledgeIndexJobMapper extends BaseMapper<KnowledgeIndexJob> {

    @Select("SELECT * FROM knowledge_index_job WHERE active_rebuild_key='ALL' FOR UPDATE")
    KnowledgeIndexJob lockActiveRebuild();

    @Select("SELECT * FROM knowledge_index_job WHERE id = #{id} FOR UPDATE")
    KnowledgeIndexJob lockById(@Param("id") long id);

    @Select("""
            SELECT * FROM knowledge_index_job
            WHERE status IN ('QUEUED','RUNNING') AND job_type IN ('REBUILD','INCREMENTAL','DELETE')
            ORDER BY id LIMIT 100
            """)
    java.util.List<KnowledgeIndexJob> selectActiveWorkerJobs();

    @Update("""
            UPDATE knowledge_index_job SET status='RUNNING', started_at=COALESCE(started_at,NOW(3))
            WHERE id=#{id} AND status='QUEUED'
            """)
    int startWorkerJob(@Param("id") long id);

    @Update("""
            UPDATE knowledge_index_job SET status='QUEUED', active_rebuild_key=#{key},
              manual_retry_count=manual_retry_count+1, finished_at=NULL, error_code=NULL, error_summary=NULL
            WHERE id=#{id} AND status='FAILED'
            """)
    int retryWorkerJob(@Param("id") long id, @Param("key") String key);

    @SelectProvider(type = OnlineKnowledgeSql.class, method = "manifest")
    KnowledgeIndexJob selectReadManifest(@Param("collection") String collection, @Param("timeoutMs") int timeoutMs);

    /** 占用全局互斥键并置为运行中（恢复或首次启动共用；已成功的 job 不再回到 RUNNING）。 */
    @Update("""
            UPDATE knowledge_index_job
            SET status = 'RUNNING', started_at = COALESCE(started_at, NOW(3)), finished_at = NULL,
                active_rebuild_key = 'ALL', error_code = NULL, error_summary = NULL
            WHERE id = #{jobId} AND status IN ('QUEUED', 'FAILED', 'CANCELLED', 'RUNNING')
            """)
    int markRunning(@Param("jobId") long jobId);

    /** 推进已提交扫描位置（只前进不后退）。 */
    @Update("""
            UPDATE knowledge_index_job
            SET scan_cursor = GREATEST(scan_cursor, #{cursor})
            WHERE id = #{jobId}
            """)
    int advanceScanCursor(@Param("jobId") long jobId, @Param("cursor") long cursor);

    /** 成功：扫描完成且任务全部成功或有明确跳过原因；释放互斥键。 */
    @Update("""
            UPDATE knowledge_index_job
            SET status = 'SUCCEEDED', scan_completed = 1, finished_at = NOW(3),
                active_rebuild_key = NULL, error_code = NULL, error_summary = NULL
            WHERE id = #{jobId}
            """)
    int markSucceeded(@Param("jobId") long jobId);

    /** 失败/取消终态：记录错误码与摘要，释放互斥键。 */
    @Update("""
            UPDATE knowledge_index_job
            SET status = #{status}, finished_at = NOW(3),
                active_rebuild_key = NULL, error_code = #{errorCode}, error_summary = #{errorSummary}
            WHERE id = #{jobId}
            """)
    int markTerminal(@Param("jobId") long jobId, @Param("status") String status,
                     @Param("errorCode") String errorCode, @Param("errorSummary") String errorSummary);
}
