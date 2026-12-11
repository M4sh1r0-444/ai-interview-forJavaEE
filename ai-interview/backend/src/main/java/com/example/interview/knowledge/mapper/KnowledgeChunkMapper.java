package com.example.interview.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.interview.knowledge.entity.KnowledgeChunk;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 知识片段 Mapper（计划 §3.3）：中文全文检索走 ngram 联合索引
 * ft_chunk_text(content, keywords)，BOOLEAN MODE 词间 + 连接。
 * 全参数绑定（#{query}），无字符串拼接（计划 §7-8 SQL 注入防护）。
 */
public interface KnowledgeChunkMapper extends BaseMapper<KnowledgeChunk> {

    @SelectProvider(type = OnlineKnowledgeSql.class, method = "fulltext")
    List<KnowledgeChunk> searchFulltextBounded(@Param("positionId") Long positionId, @Param("query") String query,
                                              @Param("limit") int limit, @Param("timeoutMs") int timeoutMs);

    @SelectProvider(type = OnlineKnowledgeSql.class, method = "sources")
    List<KnowledgeChunk> selectSourcesBounded(@Param("ids") List<Long> ids, @Param("timeoutMs") int timeoutMs);

    /**
     * 按岗位检索最相关的知识片段 TopN。
     *
     * @param positionId 岗位
     * @param query      BOOLEAN MODE 查询串（如 "+缓存 +redis"，词长 ≥2 汉字，风险 R3）
     * @param limit      返回条数（检索 Top5）
     */
    @Select("""
            SELECT id, position_id, title, content, keywords, skill_tags, source_type, status, created_at,
                   MATCH(content, keywords) AGAINST(#{query} IN BOOLEAN MODE) AS score
            FROM knowledge_chunk
            WHERE status = 'ENABLED'
              AND position_id = #{positionId}
              AND MATCH(content, keywords) AGAINST(#{query} IN BOOLEAN MODE) > 0
            ORDER BY score DESC
            LIMIT #{limit}
            """)
    List<KnowledgeChunk> searchByFulltext(@Param("positionId") Long positionId,
                                          @Param("query") String query,
                                          @Param("limit") int limit);

    /** 重建 FULLTEXT 索引（计划 §5.5-26：简化为 OPTIMIZE TABLE 重建表与索引）。 */
    @Update("OPTIMIZE TABLE knowledge_chunk")
    int rebuildFulltextIndex();

    // ==================== 向量索引（V10，向量 RAG 改造 阶段一）====================
    // 以下仅服务后台批量索引；上面的 searchByFulltext 及其调用路径保持不变。

    @Select("SELECT * FROM knowledge_chunk WHERE id = #{id} FOR UPDATE")
    KnowledgeChunk lockSnapshot(@Param("id") long id);

    /** 全量构建的扫描上界：当前 ENABLED 原文的最大 id（无数据为 0）。 */
    @Select("SELECT COALESCE(MAX(id), 0) FROM knowledge_chunk WHERE status = 'ENABLED'")
    long selectMaxEnabledId();

    /** 上界之后新增的 ENABLED 来源数（构建期间有新增 → 报告标记需要补齐）。 */
    @Select("SELECT COUNT(*) FROM knowledge_chunk WHERE status = 'ENABLED' AND id > #{id}")
    long countEnabledAbove(@Param("id") long id);

    /**
     * 按 id 游标分批扫描全部 ENABLED 原文（id &gt; cursor 且 ≤ upperId，ORDER BY id）。
     * 从实际数据库扫描，不局限于迁移种子；每批读取当时的版本与 hash。
     */
    @Select("""
            SELECT id, position_id, title, content, keywords, skill_tags, source_type, status, created_at,
                   content_version, content_hash, updated_at
            FROM knowledge_chunk
            WHERE status = 'ENABLED' AND id > #{cursor} AND id <= #{upperId}
            ORDER BY id
            LIMIT #{limit}
            """)
    List<KnowledgeChunk> scanEnabledAfter(@Param("cursor") long cursor,
                                          @Param("upperId") long upperId,
                                          @Param("limit") int limit);

    /** 单条来源的当前快照（含版本与 hash；不限状态，用于写入后的版本复核）。 */
    @Select("""
            SELECT id, position_id, title, content, keywords, skill_tags, source_type, status, created_at,
                   content_version, content_hash, updated_at
            FROM knowledge_chunk
            WHERE id = #{id}
            """)
    KnowledgeChunk selectSnapshot(@Param("id") long id);

    /**
     * 回填 hash（带版本条件）：仅当版本未变且 hash 仍为空时生效，返回影响行数。
     * 并发下被他人先回填则返回 0，由调用方重读。
     */
    @Update("""
            UPDATE knowledge_chunk
            SET content_hash = #{hash}
            WHERE id = #{id} AND content_version = #{version} AND content_hash IS NULL
            """)
    int backfillHash(@Param("id") long id, @Param("version") long version, @Param("hash") String hash);

    /**
     * 修复不一致：原文与已存 hash 不符（变更未经服务层递增版本）时，以旧值为条件递增版本并写入新 hash。
     * 返回影响行数；0 表示已被并发修改，由调用方重读重试。
     */
    @Update("""
            UPDATE knowledge_chunk
            SET content_version = content_version + 1, content_hash = #{newHash}
            WHERE id = #{id} AND content_version = #{version} AND content_hash = #{oldHash}
            """)
    int repairHash(@Param("id") long id, @Param("version") long version,
                   @Param("oldHash") String oldHash, @Param("newHash") String newHash);
}
