package com.example.interview.knowledge.mapper;

import java.util.Map;

/** MySQL 8 的 hint 需要整数字面量；只有内部预算经数值校验后写入，其余参数全部绑定。 */
public class OnlineKnowledgeSql {
    public static String hint(Map<String, Object> params) {
        long millis = ((Number) params.get("timeoutMs")).longValue();
        if (millis < 1 || millis > Integer.MAX_VALUE) throw new IllegalArgumentException("SQL budget");
        return "SELECT /*+ MAX_EXECUTION_TIME(" + millis + ") */ ";
    }

    public static String fulltext(Map<String, Object> params) {
        return hint(params) + "id, position_id, title, content, keywords, skill_tags, status, content_version, content_hash "
                + "FROM knowledge_chunk WHERE position_id = #{positionId} AND status = 'ENABLED' "
                + "AND MATCH(content, keywords) AGAINST(#{query} IN BOOLEAN MODE) > 0 "
                + "ORDER BY MATCH(content, keywords) AGAINST(#{query} IN BOOLEAN MODE) DESC, id LIMIT #{limit}";
    }

    public static String sources(Map<String, Object> params) {
        return "<script>" + hint(params) + "id, position_id, title, content, keywords, skill_tags, status, "
                + "content_version, content_hash FROM knowledge_chunk WHERE id IN "
                + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>";
    }

    public static String manifest(Map<String, Object> params) {
        return hint(params) + "* FROM knowledge_index_job WHERE target_collection = #{collection} "
                + "AND job_type IN ('BOOTSTRAP', 'REBUILD') AND status = 'SUCCEEDED' AND scan_completed = 1 "
                + "ORDER BY id DESC LIMIT 1";
    }
}
