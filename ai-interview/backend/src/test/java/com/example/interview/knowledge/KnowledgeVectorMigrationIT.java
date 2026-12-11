package com.example.interview.knowledge;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 向量 RAG 改造 P1-02：V10 迁移的两条路径——空库 V1→V10 与存量库 V9→V10——
 * 均在<b>独立可清理的临时数据库</b>上执行（每次随机库名，结束后 DROP，不触碰 dev / 测试库）。
 * 验证：旧 FULLTEXT 与岗位索引保留、旧记录逐列不变、新列取兼容默认值、
 * job / task 的状态、唯一约束与领取索引齐备、全文召回不受影响。
 *
 * <p>连接参数默认与 application-test.yml 的本机测试依赖一致，可用系统属性
 * {@code rag.it.jdbc.base / user / password} 覆盖。</p>
 */
class KnowledgeVectorMigrationIT {

    private static final String BASE_URL = System.getProperty("rag.it.jdbc.base", "jdbc:mysql://127.0.0.1:3306/");
    private static final String USER = System.getProperty("rag.it.jdbc.user", "root");
    private static final String PASSWORD = System.getProperty("rag.it.jdbc.password", "root123456");
    private static final String OPTIONS = "?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai";

    private String database;

    @AfterEach
    void dropTemporaryDatabase() throws SQLException {
        if (database != null) {
            execute(BASE_URL, "DROP DATABASE IF EXISTS `" + database + "`");
        }
    }

    // ==================== 路径一：空库 V1 → V10 ====================

    @Test
    void emptyDatabaseMigratesStraightToV10() throws Exception {
        String url = createDatabase();

        migrate(url, "10");

        assertSchemaAtV10(url);
        // 全新库：V5 种子 42 条照常写入，新列取默认值，等待批量程序回填 hash
        assertThat(count(url, "knowledge_chunk")).isEqualTo(42);
        assertThat(scalarLong(url, "SELECT COUNT(*) FROM knowledge_chunk WHERE content_version = 1 AND content_hash IS NULL"))
                .isEqualTo(42);
        assertThat(count(url, "knowledge_index_job")).isZero();
        assertThat(count(url, "knowledge_index_task")).isZero();
    }

    // ==================== 路径二：存量库 V9 → V10 ====================

    @Test
    void existingV9DatabaseUpgradesToV10KeepingRowsAndFulltextRecall() throws Exception {
        String url = createDatabase();
        migrate(url, "9");   // 模拟尚未升级的存量库（含 V5 的 42 条种子知识）
        // 以 V9 格式（不含任何新列）追加两条知识，模拟管理员已创建的数据
        long cacheId = insertLegacyKnowledge(url, 1L, "缓存探针标题", "缓存探针正文：互斥锁与逻辑过期。", "缓存探针,互斥锁", "redis_mq");
        long frontendId = insertLegacyKnowledge(url, 2L, "前端探针标题", "虚拟滚动探针正文。", "虚拟滚动", "performance");
        Map<Long, Map<String, Object>> before = snapshot(url);
        Map<String, List<Long>> recallBefore = recallMatrix(url);
        List<Map<String, Object>> historyBefore = query(url,
                "SELECT version, checksum FROM flyway_schema_history WHERE version IS NOT NULL ORDER BY installed_rank");
        // 迁移前确实没有新列
        assertThatThrownBy(() -> executeQuery(url, "SELECT content_version FROM knowledge_chunk"))
                .isInstanceOf(SQLException.class);
        assertThat(before).hasSize(44);   // 42 条种子 + 2 条探针

        migrate(url, "10");

        // 已执行的历史迁移 checksum 原样保留（只追加 V10）
        List<Map<String, Object>> historyAfter = query(url,
                "SELECT version, checksum FROM flyway_schema_history WHERE version IS NOT NULL ORDER BY installed_rank");
        assertThat(historyAfter).hasSize(historyBefore.size() + 1);
        assertThat(historyAfter.subList(0, historyBefore.size())).isEqualTo(historyBefore);
        assertSchemaAtV10(url);
        // 全部 44 行：原有各列逐值不变
        Map<Long, Map<String, Object>> after = snapshot(url);
        assertThat(after.keySet()).isEqualTo(before.keySet());
        for (Long id : before.keySet()) {
            assertThat(after.get(id)).as("知识 #%s 的原有列", id).containsAllEntriesOf(before.get(id));
        }
        // 新列取兼容默认值：版本 1、hash 暂空（待批量程序回填）、更新时间非空
        for (Long id : List.of(cacheId, frontendId)) {
            Map<String, Object> row = row(url,
                    "SELECT content_version, content_hash, updated_at FROM knowledge_chunk WHERE id = " + id);
            assertThat(((Number) row.get("content_version")).longValue()).isEqualTo(1L);
            assertThat(row.get("content_hash")).isNull();
            assertThat(row.get("updated_at")).isNotNull();
        }
        // 全文召回矩阵（种子 + 探针、命中与岗位隔离）迁移前后逐项一致
        assertThat(recallMatrix(url)).isEqualTo(recallBefore);
        assertThat(recallBefore.get("1|+缓存探针")).contains(cacheId);
        assertThat(recallBefore.get("2|+虚拟滚动")).contains(frontendId);
        assertThat(recallBefore.get("1|+JVM +内存")).isNotEmpty();     // 种子知识仍可召回
        assertThat(recallBefore.get("2|+响应式")).isNotEmpty();
        // 岗位隔离：探针不会被另一个岗位检索到
        assertThat(recallBefore.get("2|+缓存探针")).doesNotContain(cacheId);
        assertThat(recallBefore.get("1|+虚拟滚动")).doesNotContain(frontendId);
    }

    @Test
    void activeRebuildKeyAllowsSingleGlobalRebuildOnly() throws Exception {
        String url = createDatabase();
        migrate(url, "10");
        String insert = "INSERT INTO knowledge_index_job (job_type, target_collection, index_version, "
                + "embedding_fingerprint, status, scan_upper_id, active_rebuild_key) VALUES "
                + "('BOOTSTRAP', 'knowledge_v1', 'rag-v1', 'fp', 'RUNNING', 0, ?)";

        execute(url, insert.replace("?", "'ALL'"));
        // 数据库唯一约束阻止并发重复重建
        assertThatThrownBy(() -> execute(url, insert.replace("?", "'ALL'")))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("uk_job_active_rebuild");
        // 没有持有互斥键的 job（如增量任务）可以并存
        execute(url, insert.replace("?", "NULL"));
        execute(url, insert.replace("?", "NULL"));
        assertThat(count(url, "knowledge_index_job")).isEqualTo(3);
    }

    @Test
    void existingV10DatabaseUpgradesToV11KeepingChatConfiguration() throws Exception {
        String url = createDatabase();
        migrate(url, "10");
        execute(url, "INSERT INTO user_ai_config (user_id,api_url,api_key_cipher,model) "
                + "SELECT id,'https://example.com/v1','v1:preserved','chat-model' FROM sys_user LIMIT 1");
        var before = query(url, "SELECT * FROM user_ai_config");
        migrate(url, null);
        assertThat(query(url, "SELECT * FROM user_ai_config")).isEqualTo(before);
        assertThat(scalarLong(url, "SELECT COUNT(*) FROM platform_embedding_config WHERE id=1 AND api_url IS NULL AND api_key_cipher IS NULL")).isEqualTo(1);
        assertThat(scalarLong(url, "SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success=1")).isEqualTo(11);
    }

    // ==================== 断言：V10 结构 ====================

    private static void assertSchemaAtV10(String url) throws SQLException {
        assertThat(scalarLong(url, "SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1"))
                .isEqualTo(10);
        assertThat(scalarLong(url, "SELECT COUNT(*) FROM flyway_schema_history WHERE NOT success")).isZero();
        assertThat(tables(url)).contains("knowledge_chunk", "knowledge_index_job", "knowledge_index_task");
        assertThat(tables(url)).hasSize(15);   // 原 12 张业务表 + V10 两张索引任务表 + flyway_schema_history

        // knowledge_chunk：原有列与 FULLTEXT / 岗位索引保留，新增三列
        assertThat(columns(url, "knowledge_chunk")).containsExactlyInAnyOrder("id", "position_id", "title", "content",
                "keywords", "skill_tags", "source_type", "status", "content_version", "content_hash",
                "created_at", "updated_at");
        Map<String, Object> versionColumn = row(url, "SELECT COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'knowledge_chunk' AND COLUMN_NAME = 'content_version'");
        assertThat(versionColumn.get("COLUMN_TYPE").toString()).startsWith("bigint");
        assertThat(versionColumn.get("IS_NULLABLE")).isEqualTo("NO");
        assertThat(versionColumn.get("COLUMN_DEFAULT").toString()).isEqualTo("1");
        Map<String, Object> hashColumn = row(url, "SELECT COLUMN_TYPE, IS_NULLABLE FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'knowledge_chunk' AND COLUMN_NAME = 'content_hash'");
        assertThat(hashColumn.get("COLUMN_TYPE").toString()).isEqualTo("char(64)");
        assertThat(hashColumn.get("IS_NULLABLE")).isEqualTo("YES");   // 旧记录允许暂空
        Map<String, Object> updatedColumn = row(url, "SELECT COLUMN_TYPE FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'knowledge_chunk' AND COLUMN_NAME = 'updated_at'");
        assertThat(updatedColumn.get("COLUMN_TYPE").toString()).startsWith("datetime(3)");
        assertThat(indexColumns(url, "knowledge_chunk")).containsEntry("ft_chunk_text", "content,keywords")
                .containsEntry("idx_chunk_position", "position_id,status");

        // job：互斥键唯一，按状态与创建时间建索引
        assertThat(indexColumns(url, "knowledge_index_job"))
                .containsEntry("uk_job_active_rebuild", "active_rebuild_key")
                .containsEntry("idx_job_status_created", "status,created_at");
        assertThat(uniqueIndexes(url, "knowledge_index_job")).containsExactlyInAnyOrder("uk_job_active_rebuild", "PRIMARY");
        // task：来源版本唯一，按状态、下次重试时间及租约到期时间建领取索引
        assertThat(indexColumns(url, "knowledge_index_task"))
                .containsEntry("uk_task_source_version", "job_id,chunk_id,source_version,operation")
                .containsEntry("idx_task_claim", "status,next_retry_at,lease_until");
        assertThat(uniqueIndexes(url, "knowledge_index_task"))
                .containsExactlyInAnyOrder("uk_task_source_version", "PRIMARY");
        // task 引用 job
        assertThat(scalarLong(url, "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'knowledge_index_task' AND REFERENCED_TABLE_NAME = 'knowledge_index_job'")).isEqualTo(1);
    }

    // ==================== 工具：临时库 / Flyway / JDBC ====================

    private String createDatabase() throws SQLException {
        database = "ai_interview_ragmig_" + Long.toUnsignedString(System.nanoTime(), 36);
        execute(BASE_URL, "CREATE DATABASE `" + database + "` DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_unicode_ci");
        return BASE_URL + database + OPTIONS;
    }

    private static void migrate(String url, String target) {
        var configuration = Flyway.configure()
                .dataSource(url, USER, PASSWORD)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true);
        if (target != null) {
            configuration.target(target);
        }
        configuration.load().migrate();
    }

    /** 以 V9 的列集合写入（不涉及任何 V10 新列）。 */
    private static long insertLegacyKnowledge(String url, long positionId, String title, String content,
                                              String keywords, String skillTags) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url, USER, PASSWORD);
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO knowledge_chunk (position_id, title, content, keywords, skill_tags, source_type, status) "
                             + "VALUES (?, ?, ?, ?, ?, 'MANUAL', 'ENABLED')", Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, positionId);
            statement.setString(2, title);
            statement.setString(3, content);
            statement.setString(4, keywords);
            statement.setString(5, skillTags);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /** V9 时代的全部列：迁移前后逐值比较。 */
    private static Map<Long, Map<String, Object>> snapshot(String url) throws SQLException {
        Map<Long, Map<String, Object>> rows = new LinkedHashMap<>();
        for (Map<String, Object> row : query(url, "SELECT * FROM knowledge_chunk ORDER BY id")) {
            rows.put(((Number) row.get("id")).longValue(), new LinkedHashMap<>(row));
        }
        return rows;
    }

    /** 若干查询在各岗位下的命中 id 集合，用于比较迁移前后的全文召回是否一致。 */
    private static Map<String, List<Long>> recallMatrix(String url) throws SQLException {
        Map<String, List<Long>> matrix = new LinkedHashMap<>();
        for (long positionId : new long[]{1L, 2L}) {
            for (String booleanQuery : List.of("+缓存探针", "+虚拟滚动", "+JVM +内存", "+响应式", "+互斥锁", "+打包体积")) {
                matrix.put(positionId + "|" + booleanQuery, fulltextHits(url, positionId, booleanQuery));
            }
        }
        return matrix;
    }

    private static List<Long> fulltextHits(String url, long positionId, String booleanQuery) throws SQLException {
        List<Long> hits = new ArrayList<>();
        for (Map<String, Object> row : query(url, "SELECT id FROM knowledge_chunk WHERE status = 'ENABLED' "
                + "AND position_id = " + positionId + " AND MATCH(content, keywords) AGAINST('" + booleanQuery
                + "' IN BOOLEAN MODE) > 0 ORDER BY id")) {
            hits.add(((Number) row.get("id")).longValue());
        }
        return hits;
    }

    private static List<String> tables(String url) throws SQLException {
        List<String> names = new ArrayList<>();
        for (Map<String, Object> row : query(url, "SHOW TABLES")) {
            names.add(String.valueOf(row.values().iterator().next()));
        }
        return names;
    }

    private static Set<String> columns(String url, String table) throws SQLException {
        Set<String> names = new LinkedHashSet<>();
        for (Map<String, Object> row : query(url, "SELECT COLUMN_NAME FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + table + "' ORDER BY ORDINAL_POSITION")) {
            names.add(String.valueOf(row.values().iterator().next()));
        }
        return names;
    }

    private static Map<String, String> indexColumns(String url, String table) throws SQLException {
        Map<String, String> indexes = new LinkedHashMap<>();
        for (Map<String, Object> row : query(url, "SELECT INDEX_NAME, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS cols "
                + "FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + table + "' "
                + "GROUP BY INDEX_NAME")) {
            indexes.put(String.valueOf(row.get("INDEX_NAME")), String.valueOf(row.get("cols")));
        }
        return indexes;
    }

    private static Set<String> uniqueIndexes(String url, String table) throws SQLException {
        Set<String> names = new LinkedHashSet<>();
        for (Map<String, Object> row : query(url, "SELECT DISTINCT INDEX_NAME FROM information_schema.STATISTICS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + table + "' AND NON_UNIQUE = 0")) {
            names.add(String.valueOf(row.get("INDEX_NAME")));
        }
        return names;
    }

    private static long scalarLong(String url, String sql) throws SQLException {
        List<Map<String, Object>> rows = query(url, sql);
        assertThat(rows).hasSize(1);
        return ((Number) rows.get(0).values().iterator().next()).longValue();
    }

    private static long count(String url, String table) throws SQLException {
        return scalarLong(url, "SELECT COUNT(*) FROM " + table);
    }

    private static Map<String, Object> row(String url, String sql) throws SQLException {
        List<Map<String, Object>> rows = query(url, sql);
        assertThat(rows).as(sql).hasSize(1);
        return rows.get(0);
    }

    private static List<Map<String, Object>> query(String url, String sql) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url, USER, PASSWORD);
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            ResultSetMetaData meta = resultSet.getMetaData();
            List<Map<String, Object>> rows = new ArrayList<>();
            while (resultSet.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    row.put(meta.getColumnLabel(i), resultSet.getObject(i));
                }
                rows.add(row);
            }
            return rows;
        }
    }

    private static void executeQuery(String url, String sql) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url, USER, PASSWORD);
             Statement statement = connection.createStatement();
             ResultSet ignored = statement.executeQuery(sql)) {
            // 仅用于断言"列不存在"这类异常
        }
    }

    private static void execute(String url, String sql) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url, USER, PASSWORD);
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
