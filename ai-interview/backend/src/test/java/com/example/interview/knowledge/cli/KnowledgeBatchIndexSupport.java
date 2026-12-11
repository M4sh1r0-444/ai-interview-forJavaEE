package com.example.interview.knowledge.cli;

import com.example.interview.knowledge.StubEmbeddingServer;
import com.example.interview.knowledge.entity.KnowledgeChunk;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.IndexReport;
import com.example.interview.knowledge.model.PointMeta;
import com.example.interview.knowledge.service.KnowledgeIndexService;
import com.example.interview.knowledge.service.KnowledgeIndexService.BuildCommand;
import com.example.interview.knowledge.service.KnowledgeIndexService.SourceResult;
import com.example.interview.knowledge.service.KnowledgeSegmenter;
import com.example.interview.knowledge.vector.VectorStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.example.interview.knowledge.StubEmbeddingServer.hashVectors;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 批量索引流程测试的公共夹具与断言（向量 RAG 改造 P1-06）：以与 CLI 完全相同的独立 Spring 上下文
 * （{@link RagIndexCliConfig}）连接测试库 {@code ai_interview_test}，向量来自本地 STUB Embedding
 * （占位向量，只验证流程、状态与对账，不代表语义效果）。只创建唯一的测试 collection / index_version，
 * 结束时仅清理本次写入的知识行、job / task 与 collection。
 *
 * <p>同一套断言由两个子类执行：</p>
 * <ul>
 *   <li>{@link KnowledgeBatchIndexFlowIT}——向量库是内存 {@code FakeQdrant}，默认 {@code mvn test} 即运行；</li>
 *   <li>{@link KnowledgeBatchIndexIT}——向量库是<b>真实 Qdrant</b>，需显式 {@code RAG_QDRANT_IT=true}。</li>
 * </ul>
 */
abstract class KnowledgeBatchIndexSupport {

    static final int DIMS = 8;

    StubEmbeddingServer stub;
    ConfigurableApplicationContext context;
    JdbcTemplate jdbc;
    KnowledgeIndexService service;
    KnowledgeSegmenter segmenter;
    VectorStore vectorStore;
    String suffix;
    String collection;
    String indexVersion;
    final List<String> extraCollections = new ArrayList<>();
    private final List<Long> chunkIds = new ArrayList<>();
    final List<Long> jobIds = new ArrayList<>();

    /** 子类提供向量库地址：内存 fake 或真实 Qdrant。 */
    protected abstract String vectorStoreUrl() throws Exception;

    /** 子类在上下文关闭后释放自己启动的向量库。 */
    protected void closeVectorStore() {
    }

    @BeforeEach
    void setUp() throws Exception {
        stub = new StubEmbeddingServer();
        stub.vectorFn = hashVectors(DIMS);
        stub.start();
        suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        collection = "rag_it_batch_" + suffix;
        indexVersion = "rag-it-batch-" + suffix;
        // 经与 main 相同的入口启动（非 Web、无 banner、rag.cli.enabled 等默认属性由它保证）
        context = RagIndexCli.application().run(
                "--spring.profiles.active=test",                      // test profile 提供测试库数据源
                "--rag.embedding.api-url=" + stub.url(),
                "--rag.embedding.api-key=" + StubEmbeddingServer.API_KEY,
                "--rag.embedding.dimensions=" + DIMS,
                "--rag.embedding.batch-size=3",
                "--rag.qdrant.url=" + vectorStoreUrl(),
                "--rag.index.version=" + indexVersion);
        jdbc = context.getBean(JdbcTemplate.class);
        service = context.getBean(KnowledgeIndexService.class);
        segmenter = context.getBean(KnowledgeSegmenter.class);
        vectorStore = context.getBean(VectorStore.class);
    }

    @AfterEach
    void cleanUp() {
        // 仅清理本次运行创建的数据，不触碰真实用户知识
        List<String> targets = new ArrayList<>(extraCollections);
        targets.add(collection);
        String inTargets = targets.stream().map(c -> "'" + c + "'").collect(Collectors.joining(","));
        try {
            if (vectorStore != null) {
                for (String name : targets) {
                    try {
                        vectorStore.deleteCollection(name, Deadline.unbounded());
                    } catch (RuntimeException ignored) {
                        // collection 未创建
                    }
                }
            }
            if (jdbc != null) {
                jdbc.update("DELETE FROM knowledge_index_task WHERE job_id IN "
                        + "(SELECT id FROM knowledge_index_job WHERE target_collection IN (" + inTargets + "))");
                jdbc.update("DELETE FROM knowledge_index_job WHERE target_collection IN (" + inTargets + ")");
                if (!chunkIds.isEmpty()) {
                    jdbc.update("DELETE FROM knowledge_chunk WHERE id IN ("
                            + chunkIds.stream().map(String::valueOf).collect(Collectors.joining(",")) + ")");
                }
            }
        } finally {
            if (context != null) {
                context.close();
            }
            if (stub != null) {
                stub.close();
            }
            closeVectorStore();
        }
    }

    // ==================== 主流程 ====================

    @Test
    void payloadPositionStatusAndSegmentTamperingFailReconciliation() {
        long id = insertLegacyKnowledge("payload integrity", "原文知识，必须与向量 payload 的对应段一致。");
        var build = service.build(new BuildCommand(collection, null));
        assertThat(build.isPassed()).isTrue();
        var source = chunk(id);
        var meta = pointsOf(id).get(0);
        java.util.Map<String,Object> good = new java.util.HashMap<>();
        good.put("chunk_id", id); good.put("source_version", meta.sourceVersion());
        good.put("source_hash", meta.sourceHash()); good.put("segment_no", 0);
        good.put("segment_text", segmenter.segment(source.getContent()).get(0).text());
        good.put("position_id", source.getPositionId()); good.put("status", "ENABLED");
        good.put("index_version", indexVersion); good.put("embedding_fingerprint", service.profile().fingerprint());
        good.put("title", source.getTitle()); good.put("skill_tags", java.util.List.of());
        float[] vector = new float[DIMS]; vector[0] = 1;
        for (String field : java.util.List.of("position_id", "status", "segment_text", "segment_no")) {
            var tampered = new java.util.HashMap<>(good);
            tampered.put(field, switch (field) {
                case "position_id" -> 2L; case "status" -> "DISABLED";
                case "segment_no" -> 99; default -> "被替换的正文";
            });
            vectorStore.upsertPoints(collection, java.util.List.of(new com.example.interview.knowledge.model.VectorPoint(meta.id(), vector, tampered)), Deadline.unbounded());
            assertThat(service.verify(collection).isPassed()).as(field).isFalse();
        }
        vectorStore.upsertPoints(collection, java.util.List.of(new com.example.interview.knowledge.model.VectorPoint(meta.id(), vector, good)), Deadline.unbounded());
        assertThat(service.verify(collection).isPassed()).isTrue();
    }

    @Test
    void bootstrapScansLegacySourcesResumesFailuresAndReconcilesPerSource() {
        // 以 V9 时代的列写入（content_hash 为空）：一条正常、一条会被 stub 拒绝
        long okId = insertLegacyKnowledge("批量正常来源", content(900));         // 900 字 → 2 段
        long failId = insertLegacyKnowledge("批量失败来源", content(1200) + "FAILMARK");   // 2 段
        int enabledTotal = countEnabled();
        stub.statusFn = inputs -> inputs.stream().anyMatch(t -> t.contains("FAILMARK")) ? 500 : 0;

        // 首次构建：一个来源失败 → 扫描完成、job FAILED、报告保留可恢复 jobId
        IndexReport first = service.build(new BuildCommand(collection, null));
        jobIds.add(first.getJobId());
        assertThat(first.getErrorCode()).isNull();
        assertThat(first.getJobStatus()).isEqualTo("FAILED");
        assertThat(first.isPassed()).isFalse();
        assertThat(first.isScanCompleted()).isTrue();
        assertThat(first.getScanUpperId()).isEqualTo(maxEnabledId());
        assertThat(first.getDatabase()).isEqualTo("ai_interview_test");
        assertThat(first.getCollection()).isEqualTo(collection);
        assertThat(first.getModel()).isEqualTo("text-embedding-v4");
        assertThat(first.getDimensions()).isEqualTo(DIMS);
        assertThat(first.getEmbeddingFingerprint()).hasSize(64);
        assertThat(first.getIndexVersion()).isEqualTo(indexVersion);
        assertThat(first.getEmbeddingProvider()).isEqualTo("127.0.0.1");   // stub 的 host：报告可据此识别非真实服务
        // 扫描的是实际库中全部 ENABLED 来源（含种子与测试库里的其它来源），不只是本次新增的两条
        assertThat(first.getSourceTotal()).isEqualTo(enabledTotal);
        assertThat(first.getFailedSources()).isEqualTo(1);
        assertThat(first.getFailed()).extracting(IndexReport.SourceIssue::getChunkId).containsExactly(failId);
        assertThat(first.getFailed().get(0).getDetail()).startsWith("SERVER_ERROR");
        assertThat(first.getSuccessSources()).isEqualTo(enabledTotal - 1);
        // 存量来源的 hash 已被批量程序回填，且与规范 hash 一致
        assertThat(hashOf(okId)).isEqualTo(segmenter.sourceHash(chunk(okId)));
        assertThat(hashOf(failId)).isNotNull();
        // 成功来源的段已写入；失败来源没有任何 point
        assertThat(pointsOf(okId)).hasSize(2);
        assertThat(pointsOf(failId)).isEmpty();
        // FAILED 是终态：互斥键已释放，可立即从该 jobId 恢复
        assertThat(jobField(first.getJobId(), "active_rebuild_key")).isNull();
        assertThat(taskRow(first.getJobId(), failId)).containsEntry("status", "FAILED").containsEntry("attempts", 1);

        // 恢复：服务恢复后从同一 jobId 续跑，只重做未成功的来源
        stub.statusFn = null;
        IndexReport resumed = service.build(new BuildCommand(collection, first.getJobId()));
        assertThat(resumed.isResumed()).isTrue();
        assertThat(resumed.getJobId()).isEqualTo(first.getJobId());
        assertThat(resumed.getJobStatus()).isEqualTo("SUCCEEDED");
        assertThat(resumed.isPassed()).isTrue();        // job 成功且对账无缺失、无过期、无多余
        assertThat(resumed.getMissingSources()).isZero();
        assertThat(resumed.getStaleSources()).isZero();
        assertThat(resumed.getExtraSources()).isZero();
        assertThat(resumed.getSuccessSources()).isEqualTo(enabledTotal);
        assertThat(resumed.getExpectedSegments()).isEqualTo(resumed.getActualSegments()).isGreaterThan(enabledTotal);
        assertThat(resumed.isNeedsCatchUp()).isFalse();
        assertThat(pointsOf(failId)).hasSize(2);
        // 实际 point 数 = 预期段数：已成功的来源没有重复写入
        assertThat(vectorStore.count(collection, Deadline.unbounded())).isEqualTo(resumed.getExpectedSegments());
        assertThat(jobField(first.getJobId(), "status")).isEqualTo("SUCCEEDED");
        assertThat(jobField(first.getJobId(), "scan_completed")).isEqualTo(1);
        assertThat(jobField(first.getJobId(), "active_rebuild_key")).isNull();   // 终态释放互斥键
        assertThat(taskRow(first.getJobId(), failId)).containsEntry("status", "SUCCEEDED")
                .containsEntry("attempts", 2).containsEntry("segment_count", 2);

        // 重复运行：稳定 ID，数据量不变
        IndexReport again = service.build(new BuildCommand(collection, null));
        jobIds.add(again.getJobId());
        assertThat(again.isPassed()).isTrue();
        assertThat(vectorStore.count(collection, Deadline.unbounded())).isEqualTo(resumed.getExpectedSegments());

        // 对账：按来源版本 / hash / 预期段数逐一对齐
        IndexReport verified = service.verify(collection);
        assertThat(verified.isPassed()).isTrue();
        assertThat(verified.getKind()).isEqualTo("VERIFY");
        assertThat(verified.getSourceTotal()).isEqualTo(enabledTotal);
        assertThat(verified.getSuccessSources()).isEqualTo(enabledTotal);
        assertThat(verified.getExpectedSegments()).isEqualTo(resumed.getExpectedSegments());

        // 构建后来源被修改（版本递增、hash 仍为旧值）：Qdrant 里的旧版本 point 不能视为有效，
        // 归为「过期」而不是「多余」（来源本身仍存在且启用）
        jdbc.update("UPDATE knowledge_chunk SET content = ?, content_version = content_version + 1 WHERE id = ?",
                content(400), okId);
        IndexReport stale = service.verify(collection);
        assertThat(stale.isPassed()).isFalse();
        assertThat(stale.getStaleSources()).isEqualTo(1);
        assertThat(stale.getExtraSources()).isZero();
        assertThat(stale.getStale().get(0).getChunkId()).isEqualTo(okId);
        assertThat(stale.getStale().get(0).getDetail()).contains("content_hash 不一致");
        // 直接改 SQL 而绕过服务层不会留下新版本的 point：旧 point 仍在，但已被判为过期
        assertThat(pointsOf(okId)).hasSize(2);
        // 重新构建：修复版本与 hash，只保留新版本的段
        IndexReport rebuilt = service.build(new BuildCommand(collection, null));
        jobIds.add(rebuilt.getJobId());
        assertThat(rebuilt.isPassed()).isTrue();
        assertThat(pointsOf(okId)).hasSize(1);          // 新内容 400 字 → 1 段，旧版本的 2 个 point 已清理
        assertThat(vectorStore.count(collection, Deadline.unbounded())).isEqualTo(rebuilt.getExpectedSegments());
        assertThat(hashOf(okId)).isEqualTo(segmenter.sourceHash(chunk(okId)));

        // 来源下线后：Qdrant 里的残留被报告为「多余」，对账不通过
        jdbc.update("UPDATE knowledge_chunk SET status = 'DISABLED' WHERE id = ?", failId);
        IndexReport orphan = service.verify(collection);
        assertThat(orphan.isPassed()).isFalse();
        assertThat(orphan.getExtraSources()).isEqualTo(1);
        assertThat(orphan.getExtra()).extracting(IndexReport.SourceIssue::getChunkId).containsExactly(failId);
    }

    @Test
    void sourceChangedWhileIndexingIsReportedAsStaleNotAsSuccess() {
        // stub 在向量化期间（读取之后、写入复核之前）修改来源：模拟构建期间数据变化
        long id = insertLegacyKnowledge("构建期间变化来源", content(400) + "CHANGEME");
        vectorStore.ensureCollection(collection, DIMS, indexVersion, service.profile().fingerprint(), Deadline.unbounded());
        String changedContent = content(350);
        stub.statusFn = inputs -> {
            if (inputs.stream().anyMatch(t -> t.contains("CHANGEME"))) {
                jdbc.update("UPDATE knowledge_chunk SET content = ?, content_version = content_version + 1 WHERE id = ?",
                        changedContent, id);
            }
            return 0;
        };

        SourceResult result = service.indexSource(id, collection);

        // 已变化来源标记过期并报告，不混报为成功
        assertThat(result.status()).isEqualTo("SKIPPED");
        assertThat(result.errorCode()).isEqualTo("SOURCE_CHANGED");
        assertThat(result.success()).isFalse();
        assertThat(pointsOf(id)).hasSize(1);            // 旧版本已写入，但不会被视为有效
        IndexReport report = service.verify(collection);
        assertThat(report.isPassed()).isFalse();
        assertThat(report.getStaleSources()).isPositive();
        assertThat(report.getStale()).extracting(IndexReport.SourceIssue::getChunkId).contains(id);
        assertThat(report.getFailedSources()).isPositive();

        // 再次构建：递增版本并修复 hash，旧版本 point 被清理
        stub.statusFn = null;
        IndexReport rebuilt = service.build(new BuildCommand(collection, null));
        jobIds.add(rebuilt.getJobId());
        assertThat(rebuilt.isPassed()).isTrue();
        assertThat(versionOf(id)).isEqualTo(3L);        // 1（原始）→ 2（模拟变更）→ 3（构建修复）
        List<PointMeta> points = pointsOf(id);
        assertThat(points).hasSize(1);
        assertThat(points.get(0).sourceVersion()).isEqualTo(3L);
        assertThat(points.get(0).sourceHash()).isEqualTo(hashOf(id));
    }

    @Test
    void commandFailuresAreReportedWithoutCreatingUnexecutableJobs() {
        String physical = collection + "_p";
        extraCollections.add(physical);
        String alias = "rag_it_alias_" + suffix;
        vectorStore.ensureCollection(physical, DIMS, indexVersion, service.profile().fingerprint(), Deadline.unbounded());
        vectorStore.switchAlias(alias, physical, Deadline.unbounded());

        // 把别名当写入目标：拒绝，且不自动修改别名
        IndexReport aliasTarget = service.build(new BuildCommand(alias, null));
        assertThat(aliasTarget.getErrorCode()).isEqualTo("ALIAS_TARGET");
        assertThat(aliasTarget.isPassed()).isFalse();
        assertThat(vectorStore.resolveAlias(alias, Deadline.unbounded())).isEqualTo(physical);
        assertThat(jobsFor(alias)).isZero();

        // 并发互斥：已有全局重建在运行
        jdbc.update("INSERT INTO knowledge_index_job (job_type, target_collection, index_version, embedding_fingerprint, "
                        + "status, active_rebuild_key) VALUES ('BOOTSTRAP', ?, ?, ?, 'RUNNING', 'ALL')",
                collection, indexVersion, service.profile().fingerprint());
        long runningJob = jdbc.queryForObject("SELECT id FROM knowledge_index_job WHERE target_collection = ? "
                + "AND active_rebuild_key = 'ALL'", Long.class, collection);
        jobIds.add(runningJob);
        IndexReport busy = service.build(new BuildCommand(collection, null));
        assertThat(busy.getErrorCode()).isEqualTo("KNOWLEDGE_INDEX_BUSY");
        assertThat(jobsFor(collection)).isEqualTo(1);   // 没有创建出无法执行的 job

        // 恢复时的配置一致性：目标、fingerprint、index_version 任一不同都不能恢复
        jdbc.update("UPDATE knowledge_index_job SET status = 'FAILED', active_rebuild_key = NULL WHERE id = ?", runningJob);
        assertThat(service.build(new BuildCommand(physical, runningJob)).getErrorCode()).isEqualTo("RESUME_MISMATCH");
        jdbc.update("UPDATE knowledge_index_job SET embedding_fingerprint = 'another-fp' WHERE id = ?", runningJob);
        assertThat(service.build(new BuildCommand(collection, runningJob)).getErrorCode()).isEqualTo("RESUME_MISMATCH");
        jdbc.update("UPDATE knowledge_index_job SET embedding_fingerprint = ?, index_version = 'other-v' WHERE id = ?",
                service.profile().fingerprint(), runningJob);
        assertThat(service.build(new BuildCommand(collection, runningJob)).getErrorCode()).isEqualTo("RESUME_MISMATCH");
        assertThat(service.build(new BuildCommand(collection, Long.MAX_VALUE)).getErrorCode()).isEqualTo("JOB_NOT_FOUND");

        // 对账目标不存在：报告失败并给出错误码，而不是抛出
        IndexReport missing = service.verify(collection + "_none");
        assertThat(missing.isPassed()).isFalse();
        assertThat(missing.getErrorCode()).isEqualTo("NOT_FOUND");
        // （互斥用例中目标 collection 已被 ensureCollection 创建：为空，对账全部缺失，同样不通过）
        IndexReport empty = service.verify(collection);
        assertThat(empty.isPassed()).isFalse();
        assertThat(empty.getErrorCode()).isNull();
        assertThat(empty.getMissingSources()).isEqualTo(countEnabled());
    }


    // ==================== 工具 ====================

    protected static String content(int codePoints) {
        return "字".repeat(codePoints);
    }

    /** 以 V9 时代的列写入一条知识（不带 content_hash），模拟存量数据或管理员此前创建的来源。 */
    protected long insertLegacyKnowledge(String title, String content) {
        jdbc.update("INSERT INTO knowledge_chunk (position_id, title, content, keywords, skill_tags, source_type, status) "
                        + "VALUES (1, ?, ?, ?, 'mysql', 'MANUAL', 'ENABLED')",
                "RAGIT-" + title + "-" + suffix, content, "RAGIT探针" + suffix + ",索引,测试");
        Long id = jdbc.queryForObject("SELECT id FROM knowledge_chunk WHERE title = ?", Long.class,
                "RAGIT-" + title + "-" + suffix);
        chunkIds.add(id);
        return id;
    }

    protected int countEnabled() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_chunk WHERE status = 'ENABLED'", Integer.class);
    }

    protected long maxEnabledId() {
        return jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM knowledge_chunk WHERE status = 'ENABLED'", Long.class);
    }

    protected KnowledgeChunk chunk(long id) {
        return jdbc.queryForObject("SELECT * FROM knowledge_chunk WHERE id = ?", (rs, row) -> {
            KnowledgeChunk chunk = new KnowledgeChunk();
            chunk.setId(rs.getLong("id"));
            chunk.setPositionId(rs.getLong("position_id"));
            chunk.setTitle(rs.getString("title"));
            chunk.setContent(rs.getString("content"));
            chunk.setKeywords(rs.getString("keywords"));
            chunk.setSkillTags(rs.getString("skill_tags"));
            chunk.setStatus(rs.getString("status"));
            return chunk;
        }, id);
    }

    protected String hashOf(long id) {
        return jdbc.queryForObject("SELECT content_hash FROM knowledge_chunk WHERE id = ?", String.class, id);
    }

    protected long versionOf(long id) {
        return jdbc.queryForObject("SELECT content_version FROM knowledge_chunk WHERE id = ?", Long.class, id);
    }

    protected List<PointMeta> pointsOf(long chunkId) {
        return vectorStore.scrollAll(collection, Deadline.unbounded()).stream()
                .filter(meta -> meta.chunkId() == chunkId).toList();
    }

    protected Object jobField(long jobId, String column) {
        return jdbc.queryForObject("SELECT " + column + " FROM knowledge_index_job WHERE id = ?", Object.class, jobId);
    }

    protected Map<String, Object> taskRow(long jobId, long chunkId) {
        return jdbc.queryForMap("SELECT status, attempts, segment_count FROM knowledge_index_task WHERE job_id = ? "
                + "AND chunk_id = ? ORDER BY id DESC LIMIT 1", jobId, chunkId);
    }

    protected int jobsFor(String target) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_index_job WHERE target_collection = ?", Integer.class,
                target);
    }
}
