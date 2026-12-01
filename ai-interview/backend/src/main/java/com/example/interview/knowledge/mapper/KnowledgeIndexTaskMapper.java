package com.example.interview.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.interview.knowledge.entity.KnowledgeIndexTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 索引任务 task Mapper（V10）：按唯一键定位来源版本；job 计数从 task 聚合，
 * 同一来源存在多行（重试/版本变化）时取最新一行，避免重复计数。
 */
public interface KnowledgeIndexTaskMapper extends BaseMapper<KnowledgeIndexTask> {

    /** 按唯一键 (job_id, chunk_id, source_version, operation) 精确查找。 */
    @Select("""
            SELECT * FROM knowledge_index_task
            WHERE job_id = #{jobId} AND chunk_id = #{chunkId}
              AND source_version = #{sourceVersion} AND operation = #{operation}
            """)
    KnowledgeIndexTask selectByKey(@Param("jobId") long jobId, @Param("chunkId") long chunkId,
                                   @Param("sourceVersion") long sourceVersion,
                                   @Param("operation") String operation);

    /** 某 job 下每个来源的最新一行（按 id 最大），用于聚合 job 计数与报告。 */
    @Select("""
            SELECT t.* FROM knowledge_index_task t
            JOIN (
                SELECT MAX(id) AS id
                FROM knowledge_index_task
                WHERE job_id = #{jobId}
                GROUP BY chunk_id
            ) latest ON latest.id = t.id
            ORDER BY t.chunk_id
            """)
    List<KnowledgeIndexTask> selectLatestPerChunk(@Param("jobId") long jobId);

    /**
     * 记录一次执行结果（attempts 递增）。显式覆盖 error 字段，成功时清空上次的错误信息
     * （MyBatis-Plus updateById 会跳过 null 字段，无法清空）。
     */
    @Update("""
            UPDATE knowledge_index_task
            SET status = #{status}, attempts = attempts + 1, segment_count = #{segmentCount},
                last_error_code = #{errorCode}, last_error = #{error}, updated_at = NOW(3)
            WHERE id = #{id}
            """)
    int markResult(@Param("id") long id, @Param("status") String status,
                   @Param("segmentCount") Integer segmentCount,
                   @Param("errorCode") String errorCode, @Param("error") String error);
}
