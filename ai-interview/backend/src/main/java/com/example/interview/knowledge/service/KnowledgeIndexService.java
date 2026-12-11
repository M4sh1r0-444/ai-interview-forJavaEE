package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.embedding.EmbeddingError;
import com.example.interview.knowledge.embedding.EmbeddingException;
import com.example.interview.knowledge.embedding.EmbeddingProvider;
import com.example.interview.knowledge.embedding.ConfiguredEmbeddingProvider;
import com.example.interview.knowledge.entity.KnowledgeChunk;
import com.example.interview.knowledge.entity.KnowledgeIndexJob;
import com.example.interview.knowledge.entity.KnowledgeIndexTask;
import com.example.interview.knowledge.mapper.KnowledgeChunkMapper;
import com.example.interview.knowledge.mapper.KnowledgeIndexJobMapper;
import com.example.interview.knowledge.mapper.KnowledgeIndexTaskMapper;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.EmbeddingProfile;
import com.example.interview.knowledge.model.IndexManifest;
import com.example.interview.knowledge.model.IndexReport;
import com.example.interview.knowledge.model.KnowledgeSegment;
import com.example.interview.knowledge.model.PointMeta;
import com.example.interview.knowledge.model.VectorPoint;
import com.example.interview.knowledge.vector.VectorStore;
import com.example.interview.knowledge.vector.VectorStoreError;
import com.example.interview.knowledge.vector.VectorStoreException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 知识向量索引（公共契约 §6）：单来源索引与批量构建共用实现；阶段一由 CLI 调用，
 * 阶段三 worker 复用同一入口。MySQL {@code knowledge_chunk} 是权威原文，Qdrant 是可重建副本。
 *
 * <p>单来源流程：计算 hash 与当前版本（旧记录回填 hash、不一致时递增版本修复）→ 切分 →
 * 文档向量化 → upsert → <b>再次复核来源版本</b>（已变化标记过期，不混报为成功）→ 清理旧版本
 * point。所有段确认写入后才计成功；point ID 稳定，重跑不扩大数据量。</p>
 *
 * <p>批量构建：按 {@code id > cursor ORDER BY id} 分批扫描全部 ENABLED 原文并记录扫描上界，
 * 建立 BOOTSTRAP job 与每来源 task；支持从失败 job 恢复。结束后按来源版本 / hash / 预期段数
 * 逐一对账，而不只是比较总 point 数。</p>
 */
@Slf4j
public class KnowledgeIndexService {

    /** 每批读取后逐来源处理，批末提交 cursor */
    static final int SCAN_BATCH_SIZE = 100;
    /** 连续失败达到该数即中止本次构建（服务整体不可用时不再逐来源空等），可用 --resume-job-id 恢复 */
    static final int MAX_CONSECUTIVE_FAILURES = 5;
    private static final int ERROR_TEXT_LIMIT = 500;
    private static final String ENABLED = "ENABLED";

    /** 全局性错误：继续执行只会让每个来源都失败，直接中止 job */
    private static final Set<EmbeddingError> GLOBAL_EMBEDDING_ERRORS =
            EnumSet.of(EmbeddingError.NOT_CONFIGURED, EmbeddingError.AUTH, EmbeddingError.CONNECT, EmbeddingError.NOT_FOUND);
    private static final Set<VectorStoreError> GLOBAL_VECTOR_ERRORS =
            EnumSet.of(VectorStoreError.CONNECT, VectorStoreError.AUTH, VectorStoreError.INCOMPATIBLE,
                    VectorStoreError.FINGERPRINT_MISMATCH);

    private final KnowledgeChunkMapper chunkMapper;
    private final KnowledgeIndexJobMapper jobMapper;
    private final KnowledgeIndexTaskMapper taskMapper;
    private final KnowledgeSegmenter segmenter;
    private final EmbeddingProvider embedding;
    private final VectorStore vectorStore;
    private final RagProperties props;
    private final TransactionTemplate tx;
    private final DataSource dataSource;
    private volatile String databaseName;

    public KnowledgeIndexService(KnowledgeChunkMapper chunkMapper, KnowledgeIndexJobMapper jobMapper,
                                 KnowledgeIndexTaskMapper taskMapper, KnowledgeSegmenter segmenter,
                                 EmbeddingProvider embedding, VectorStore vectorStore,
                                 RagProperties props, TransactionTemplate tx, DataSource dataSource) {
        this.chunkMapper = chunkMapper;
        this.jobMapper = jobMapper;
        this.taskMapper = taskMapper;
        this.segmenter = segmenter;
        this.embedding = embedding;
        this.vectorStore = vectorStore;
        this.props = props;
        this.tx = tx;
        this.dataSource = dataSource;
    }

    /** 当前共享 profile（fingerprint 等），供调用方与报告使用。 */
    public EmbeddingProfile profile() {
        return embedding.profile();
    }

    /** Pin credentials and profile for a whole build/task, including its point payloads and reports. */
    public KnowledgeIndexService snapshot() {
        EmbeddingProvider current = ConfiguredEmbeddingProvider.snapshot(embedding);
        if (current == embedding) return this;
        return new KnowledgeIndexService(chunkMapper, jobMapper, taskMapper, segmenter,
                current, vectorStore, props, tx, dataSource);
    }

    // ==================== 命令入口 ====================

    public record BuildCommand(String collection, Long resumeJobId) {
    }

    /** 单来源索引结果：status 取 SUCCEEDED / FAILED / SKIPPED；来源已不存在或未启用时无版本可记。 */
    public record SourceResult(long chunkId, String title, Long sourceVersion, String sourceHash,
                               String status, int segmentCount, String errorCode, String error) {
        public boolean success() {
            return KnowledgeIndexTask.STATUS_SUCCEEDED.equals(status);
        }
    }

    /**
     * 全量构建到显式物理 collection。命令级失败（缺配置、别名当目标、并发重建）不创建 job，
     * 直接体现在报告的 errorCode；来源级失败体现在清单，job 进入 FAILED 并保留 jobId 以便恢复。
     */
    public IndexReport build(BuildCommand command) {
        KnowledgeIndexService current = snapshot();
        if (current != this) return current.build(command);
        long started = System.nanoTime();
        IndexReport report = IndexReport.now("BUILD");
        fillProfile(report);
        boolean reconcilable = false;
        try {
            String collection = requirePhysicalCollection(command.collection());
            report.setCollection(collection);
            requireEmbeddingConfigured();
            vectorStore.ensureCollection(collection, embedding.profile().dimensions(),
                    props.getIndex().getVersion(), embedding.profile().fingerprint(), Deadline.unbounded());
            reconcilable = true;
            KnowledgeIndexJob job = openJob(collection, command.resumeJobId(), report);
            if (KnowledgeIndexJob.STATUS_SUCCEEDED.equals(job.getStatus())) {
                // 已成功的 job 不重新索引，只重新对账
                report.setScanCompleted(true);
                report.setScanUpperId(job.getScanUpperId());
            } else {
                runScan(job, collection, report);
            }
        } catch (IndexCommandException e) {
            report.setErrorCode(e.getCode());
            report.setErrorSummary(abbreviate(e.getMessage()));
        } catch (VectorStoreException e) {
            // Qdrant 不可达 / 鉴权失败 / 不兼容：未进入扫描，不创建 job
            report.setErrorCode(e.getError().name());
            report.setErrorSummary(abbreviate(e.getMessage()));
        }
        if (reconcilable) {
            try {
                reconcileInto(report, false);   // BUILD：来源计数保持任务口径，只填对账字段
            } catch (IndexCommandException e) {
                report.setErrorCode(e.getCode());
                report.setErrorSummary(abbreviate(e.getMessage()));
            }
        }
        report.setPassed(isJobSucceeded(report) && report.getMissingSources() == 0
                && report.getStaleSources() == 0 && report.getExtraSources() == 0);
        report.setDurationMs(elapsedMs(started));
        return report;
    }

    /** 逐来源对账：版本 / hash / fingerprint / 预期段数，输出缺失、过期与多余清单。只读，不写库不调用 Embedding。 */
    public IndexReport verify(String collection) {
        KnowledgeIndexService current = snapshot();
        if (current != this) return current.verify(collection);
        long started = System.nanoTime();
        IndexReport report = IndexReport.now("VERIFY");
        fillProfile(report);
        report.setCollection(collection == null ? null : collection.trim());
        try {
            reconcileInto(report, true);    // VERIFY：没有任务，来源计数即对账口径
        } catch (IndexCommandException e) {
            report.setErrorCode(e.getCode());
            report.setErrorSummary(abbreviate(e.getMessage()));
        }
        report.setPassed(report.getErrorCode() == null && report.getFailedSources() == 0
                && report.getExtraSources() == 0);
        report.setDurationMs(elapsedMs(started));
        return report;
    }

    /** 解析别名：返回「别名 → 物理 collection」及其配置，未绑定返回 null。 */
    public String resolveAlias(String alias) {
        return vectorStore.resolveAlias(alias, Deadline.unbounded());
    }

    public IndexManifest describeCollection(String collection) {
        return vectorStore.describeCollection(collection, Deadline.unbounded());
    }

    // ==================== 单来源索引 ====================

    /**
     * 索引单个来源（幂等）。来源级失败返回 FAILED；全局性错误原样抛出，由调用方中止 job。
     */
    public SourceResult indexSource(long chunkId, String collection) {
        KnowledgeIndexService currentOperation = snapshot();
        if (currentOperation != this) return currentOperation.indexSource(chunkId, collection);
        Deadline deadline = Deadline.after(props.getIndex().getTaskTimeoutMs());
        KnowledgeChunk chunk = chunkMapper.selectSnapshot(chunkId);
        if (chunk == null || !ENABLED.equals(chunk.getStatus())) {
            return new SourceResult(chunkId, null, null, null, KnowledgeIndexTask.STATUS_SKIPPED, 0,
                    "NOT_ENABLED", "来源不存在或未启用");
        }
        chunk = alignHash(chunk);
        long version = chunk.getContentVersion();
        String hash = chunk.getContentHash();
        List<KnowledgeSegment> segments = segmenter.segment(chunk.getContent());
        if (segments.isEmpty()) {
            return new SourceResult(chunkId, chunk.getTitle(), version, hash, KnowledgeIndexTask.STATUS_SKIPPED, 0,
                    "EMPTY_CONTENT", "正文为空白");
        }
        try {
            List<String> inputs = new ArrayList<>(segments.size());
            for (KnowledgeSegment segment : segments) {
                inputs.add(segmenter.buildDocumentInput(chunk.getTitle(), chunk.getSkillTags(), segment.text()));
            }
            List<float[]> vectors = embedding.embedDocuments(inputs, deadline);
            vectorStore.upsertPoints(collection, buildPoints(chunk, version, hash, segments, vectors), deadline);
        } catch (EmbeddingException | VectorStoreException e) {
            rethrowIfGlobal(e);
            return new SourceResult(chunkId, chunk.getTitle(), version, hash, KnowledgeIndexTask.STATUS_FAILED, 0,
                    e instanceof EmbeddingException em ? em.getError().name() : ((VectorStoreException) e).getError().name(),
                    e.getMessage());
        }
        // 写入后再次检查来源版本：构建期间被修改的来源不混报为成功
        KnowledgeChunk current = chunkMapper.selectSnapshot(chunkId);
        if (current == null || !ENABLED.equals(current.getStatus())
                || !Objects.equals(current.getContentVersion(), version)
                || !Objects.equals(current.getContentHash(), hash)) {
            return new SourceResult(chunkId, chunk.getTitle(), version, hash, KnowledgeIndexTask.STATUS_SKIPPED, segments.size(),
                    "SOURCE_CHANGED", "向量写入期间来源已变化：v" + version + " → "
                            + (current == null ? "已删除" : "v" + current.getContentVersion()));
        }
        try {
            vectorStore.deleteStaleVersions(collection, chunkId, version, hash, deadline);
        } catch (VectorStoreException e) {
            rethrowIfGlobal(e);
            return new SourceResult(chunkId, chunk.getTitle(), version, hash, KnowledgeIndexTask.STATUS_FAILED, 0,
                    e.getError().name(), "新版本已写入但旧版本清理失败：" + e.getMessage());
        }
        return new SourceResult(chunkId, chunk.getTitle(), version, hash, KnowledgeIndexTask.STATUS_SUCCEEDED,
                segments.size(), null, null);
    }

    public void prepareJob(KnowledgeIndexJob job) {
        KnowledgeIndexService current = snapshot();
        if (current != this) {
            current.prepareJob(job);
            return;
        }
        requireJobProfile(job);
        vectorStore.ensureCollection(job.getTargetCollection(),embedding.profile().dimensions(),
                job.getIndexVersion(),job.getEmbeddingFingerprint(),Deadline.after(props.getIndex().getTaskTimeoutMs()));
    }

    /** Durable worker entry: task and job snapshots are authoritative; do not resolve aliases here. */
    public SourceResult indexTask(KnowledgeIndexJob job, KnowledgeIndexTask task, Runnable checkpoint) {
        KnowledgeIndexService current = snapshot();
        if (current != this) return current.indexTask(job, task, checkpoint);
        requireJobProfile(job);
        Deadline deadline = Deadline.after(props.getIndex().getTaskTimeoutMs());
        checkpoint.run();
        KnowledgeChunk source = chunkMapper.selectSnapshot(task.getChunkId());
        if ("DELETE".equals(task.getOperation())) {
            vectorStore.ensureCollection(job.getTargetCollection(), embedding.profile().dimensions(),
                    job.getIndexVersion(), job.getEmbeddingFingerprint(), deadline);
            checkpoint.run();
            vectorStore.deleteSourceThroughVersion(job.getTargetCollection(), task.getChunkId(),
                    task.getSourceVersion(), task.getSourceHash(), deadline);
            checkpoint.run();
            return new SourceResult(task.getChunkId(), null, task.getSourceVersion(),task.getSourceHash(),"SUCCEEDED",0,null,null);
        }
        if (!matches(source,task)) return changed(task);
        var segments = segmenter.segment(source.getContent());
        if (segments.isEmpty()) throw new IndexCommandException("EMPTY_CONTENT", "知识正文为空，请修复原文");
        vectorStore.ensureCollection(job.getTargetCollection(), embedding.profile().dimensions(),
                job.getIndexVersion(), job.getEmbeddingFingerprint(), deadline);
        int batchSize = embedding.profile().batchSize();
        for (int from=0; from<segments.size(); from+=batchSize) {
            checkpoint.run();
            if (!matches(chunkMapper.selectSnapshot(task.getChunkId()),task)) return changed(task);
            var batch = segments.subList(from,Math.min(from+batchSize,segments.size()));
            List<String> inputs = batch.stream().map(s -> segmenter.buildDocumentInput(source.getTitle(),
                    source.getSkillTags(),s.text())).toList();
            var vectors = embedding.embedDocuments(inputs,deadline);
            checkpoint.run();
            if (!matches(chunkMapper.selectSnapshot(task.getChunkId()),task)) return changed(task);
            vectorStore.upsertPoints(job.getTargetCollection(),buildPoints(source,task.getSourceVersion(),
                    task.getSourceHash(),batch,vectors),deadline);
        }
        checkpoint.run();
        if (!matches(chunkMapper.selectSnapshot(task.getChunkId()),task)) return changed(task);
        vectorStore.deleteStaleVersions(job.getTargetCollection(),task.getChunkId(),task.getSourceVersion(),task.getSourceHash(),deadline);
        checkpoint.run();
        return new SourceResult(task.getChunkId(),source.getTitle(),task.getSourceVersion(),task.getSourceHash(),
                "SUCCEEDED",segments.size(),null,null);
    }

    private boolean matches(KnowledgeChunk source, KnowledgeIndexTask task) {
        return source != null && "ENABLED".equals(source.getStatus())
            && Objects.equals(source.getContentVersion(),task.getSourceVersion())
            && Objects.equals(source.getContentHash(),task.getSourceHash())
            && Objects.equals(segmenter.sourceHash(source),task.getSourceHash());
    }

    private void requireJobProfile(KnowledgeIndexJob job) {
        if (!Objects.equals(job.getEmbeddingFingerprint(), embedding.profile().fingerprint())) {
            throw new IndexCommandException("PROFILE_MISMATCH", "Embedding 配置已变化，请恢复原配置或重新构建索引");
        }
    }
    private static SourceResult changed(KnowledgeIndexTask task) {
        return new SourceResult(task.getChunkId(),null,task.getSourceVersion(),task.getSourceHash(),
                "SKIPPED",0,"SOURCE_CHANGED","来源版本已变化，已安排当前版本同步；切换前须对账补齐");
    }

    /** Read-only by default; apply deletes only explicitly observed stale point IDs in one physical collection. */
    public IndexReport cleanup(String collection, boolean apply) {
        KnowledgeIndexService current = snapshot();
        if (current != this) return current.cleanup(collection, apply);
        long started=System.nanoTime();
        IndexReport report=IndexReport.now(apply ? "CLEANUP_APPLY" : "CLEANUP_DRY_RUN");
        fillProfile(report);
        report.setCollection(collection);
        try {
            collection=requirePhysicalCollection(collection);
            List<UUID> stale=new ArrayList<>();
            for (PointMeta point : vectorStore.scrollAll(collection,Deadline.unbounded())) {
                KnowledgeChunk source=chunkMapper.selectSnapshot(point.chunkId());
                if (source != null && !Objects.equals(segmenter.sourceHash(source),source.getContentHash()))
                    throw new IndexCommandException("SOURCE_HASH_MISMATCH", "原文 hash 不一致，请先通过索引修复再清理");
                // Preserve future versions; current source has a verified authoritative hash.
                boolean removable=source == null || point.sourceVersion() < source.getContentVersion()
                    || (point.sourceVersion() == source.getContentVersion()
                        && (!Objects.equals(point.sourceHash(),source.getContentHash()) || !"ENABLED".equals(source.getStatus())));
                if (removable) {
                    stale.add(point.id());
                    report.addStale(point.chunkId(),null,"过期 point " + point.id() + " v" + point.sourceVersion());
                }
            }
            if (apply) vectorStore.deletePointIds(collection,stale,Deadline.unbounded());
            report.setActualSegments(stale.size());
            report.setPassed(true);
        } catch (IndexCommandException | VectorStoreException e) {
            report.setErrorCode(e instanceof IndexCommandException i ? i.getCode() : ((VectorStoreException)e).getError().name());
            report.setErrorSummary("清理未完成，请检查指定 collection 与服务配置");
        }
        report.setDurationMs(elapsedMs(started));
        return report;
    }

    /** 旧记录回填 hash；原文与已存 hash 不符则递增版本修复。返回生效的来源快照。 */
    private KnowledgeChunk alignHash(KnowledgeChunk chunk) {
        String computed = segmenter.sourceHash(chunk);
        if (computed.equals(chunk.getContentHash())) {
            return chunk;
        }
        if (chunk.getContentHash() == null) {
            if (chunkMapper.backfillHash(chunk.getId(), chunk.getContentVersion(), computed) == 1) {
                log.info("回填知识 hash id={} version={}", chunk.getId(), chunk.getContentVersion());
            }
        } else {
            if (chunkMapper.repairHash(chunk.getId(), chunk.getContentVersion(), chunk.getContentHash(), computed) == 1) {
                log.warn("知识原文与已存 hash 不一致，已递增版本修复 id={} version={}", chunk.getId(), chunk.getContentVersion() + 1);
            }
        }
        // 条件更新未生效（并发修改）时以数据库当前值为准
        return chunkMapper.selectSnapshot(chunk.getId());
    }

    private List<VectorPoint> buildPoints(KnowledgeChunk chunk, long version, String hash,
                                          List<KnowledgeSegment> segments, List<float[]> vectors) {
        String indexVersion = props.getIndex().getVersion();
        String fingerprint = embedding.profile().fingerprint();
        List<VectorPoint> points = new ArrayList<>(segments.size());
        for (int i = 0; i < segments.size(); i++) {
            KnowledgeSegment segment = segments.get(i);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("chunk_id", chunk.getId());
            payload.put("source_version", version);
            payload.put("source_hash", hash);
            payload.put("segment_no", segment.segmentNo());
            payload.put("segment_text", segment.text());
            payload.put("title", chunk.getTitle());
            payload.put("position_id", chunk.getPositionId());
            payload.put("skill_tags", KeywordExtractor.splitCsv(chunk.getSkillTags()));
            payload.put("status", chunk.getStatus());
            payload.put("index_version", indexVersion);
            payload.put("embedding_fingerprint", fingerprint);
            points.add(new VectorPoint(segmenter.pointId(indexVersion, chunk.getId(), version, hash, segment.segmentNo()),
                    vectors.get(i), payload));
        }
        return points;
    }

    private static void rethrowIfGlobal(RuntimeException e) {
        boolean global = e instanceof EmbeddingException em && GLOBAL_EMBEDDING_ERRORS.contains(em.getError())
                || e instanceof VectorStoreException vm && GLOBAL_VECTOR_ERRORS.contains(vm.getError());
        if (global) {
            throw e;
        }
    }

    // ==================== 批量构建 ====================

    private void requireEmbeddingConfigured() {
        if (!embedding.configured()) {
            throw new IndexCommandException("NOT_CONFIGURED",
                    "Embedding 未配置：需要 RAG_EMBEDDING_API_URL / RAG_EMBEDDING_API_KEY / RAG_EMBEDDING_MODEL");
        }
        if (props.getQdrant().getUrl() == null || props.getQdrant().getUrl().isBlank()) {
            throw new IndexCommandException("NOT_CONFIGURED", "Qdrant 未配置：需要 QDRANT_URL");
        }
    }

    /** build 只接受物理 collection：拒绝别名，也不自动修改正式别名。 */
    private String requirePhysicalCollection(String collection) {
        String name = collection == null ? "" : collection.trim();
        if (name.isEmpty()) {
            throw new IndexCommandException("BAD_TARGET", "必须通过 --collection 指定显式物理 collection");
        }
        if (name.equals(props.getQdrant().getReadAlias().trim())) {
            throw new IndexCommandException("ALIAS_TARGET", name + " 是配置的读别名，不能作为写入目标");
        }
        String target = vectorStore.resolveAlias(name, Deadline.unbounded());
        if (target != null) {
            throw new IndexCommandException("ALIAS_TARGET",
                    name + " 是别名（指向 " + target + "），build 只接受物理 collection");
        }
        return name;
    }

    private KnowledgeIndexJob openJob(String collection, Long resumeJobId, IndexReport report) {
        String fingerprint = embedding.profile().fingerprint();
        String indexVersion = props.getIndex().getVersion();
        if (resumeJobId == null) {
            KnowledgeIndexJob job = new KnowledgeIndexJob();
            job.setJobType(KnowledgeIndexJob.TYPE_BOOTSTRAP);
            job.setTargetCollection(collection);
            job.setIndexVersion(indexVersion);
            job.setEmbeddingFingerprint(fingerprint);
            job.setEmbeddingProfileJson(JsonUtils.toJson(embedding.profile().toSnapshot()));
            job.setStatus(KnowledgeIndexJob.STATUS_RUNNING);
            job.setScanCursor(0L);
            job.setScanUpperId(chunkMapper.selectMaxEnabledId());
            job.setScanCompleted(0);
            job.setActiveRebuildKey(KnowledgeIndexJob.ACTIVE_REBUILD_KEY_ALL);
            job.setManualRetryCount(0);
            job.setStartedAt(LocalDateTime.now());
            try {
                jobMapper.insert(job);
            } catch (DuplicateKeyException e) {
                throw new IndexCommandException("KNOWLEDGE_INDEX_BUSY",
                        "已有全局重建任务运行中（active_rebuild_key=ALL），同一时间只允许一个");
            }
            log.info("索引 job 已创建 id={} collection={} scanUpperId={}", job.getId(), collection, job.getScanUpperId());
            report.setJobId(job.getId());
            report.setJobStatus(KnowledgeIndexJob.STATUS_RUNNING);
            return job;
        }
        KnowledgeIndexJob job = jobMapper.selectById(resumeJobId);
        if (job == null) {
            throw new IndexCommandException("JOB_NOT_FOUND", "索引 job 不存在：" + resumeJobId);
        }
        if (!KnowledgeIndexJob.TYPE_BOOTSTRAP.equals(job.getJobType())
                || !collection.equals(job.getTargetCollection())
                || !fingerprint.equals(job.getEmbeddingFingerprint())
                || !indexVersion.equals(job.getIndexVersion())) {
            throw new IndexCommandException("RESUME_MISMATCH",
                    "job " + resumeJobId + " 的类型、目标 collection 或 embedding fingerprint 与当前配置不一致，不能恢复");
        }
        report.setResumed(true);
        report.setJobId(job.getId());
        if (KnowledgeIndexJob.STATUS_SUCCEEDED.equals(job.getStatus())) {
            report.setJobStatus(job.getStatus());
            return job;
        }
        try {
            if (jobMapper.markRunning(job.getId()) == 0) {
                throw new IndexCommandException("RESUME_MISMATCH",
                        "job " + resumeJobId + " 状态为 " + job.getStatus() + "，不能恢复");
            }
        } catch (DuplicateKeyException e) {
            throw new IndexCommandException("KNOWLEDGE_INDEX_BUSY",
                    "已有全局重建任务运行中（active_rebuild_key=ALL），不能恢复 job " + resumeJobId);
        }
        report.setJobStatus(KnowledgeIndexJob.STATUS_RUNNING);
        log.info("恢复索引 job id={} collection={} cursor={}", job.getId(), collection, job.getScanCursor());
        return job;
    }

    /**
     * 扫描全部 ENABLED 原文并逐来源索引，批末提交 cursor；结束或中止时写入 job 终态。
     *
     * <p>恢复时先重做本 job 中<b>尚未成功且位于游标之前</b>的来源（失败的、构建期间变化的），
     * 再从游标继续未完成的扫描——上次已扫描到末尾时，失败来源位于游标之前，只续扫不会重试到它们；
     * 游标之后的来源扫描自然会经过，不在此重放，避免同一来源被重复计次。</p>
     */
    private void runScan(KnowledgeIndexJob job, String collection, IndexReport report) {
        long jobId = job.getId();
        long upper = job.getScanUpperId();
        long cursor = job.getScanCursor();
        int[] consecutiveFailures = {0};
        String abortCode = null;
        String abortMessage = null;
        try {
            for (KnowledgeIndexTask unfinished : unfinishedTasks(jobId, cursor)) {
                processSource(jobId, unfinished.getChunkId(), collection, consecutiveFailures);
            }
            while (true) {
                List<KnowledgeChunk> batch = chunkMapper.scanEnabledAfter(cursor, upper, SCAN_BATCH_SIZE);
                if (batch.isEmpty()) {
                    break;
                }
                for (KnowledgeChunk chunk : batch) {
                    processSource(jobId, chunk.getId(), collection, consecutiveFailures);
                }
                cursor = batch.get(batch.size() - 1).getId();
                jobMapper.advanceScanCursor(jobId, cursor);
            }
        } catch (IndexCommandException | EmbeddingException | VectorStoreException e) {
            abortCode = e instanceof IndexCommandException ice ? ice.getCode()
                    : e instanceof EmbeddingException em ? em.getError().name()
                    : ((VectorStoreException) e).getError().name();
            abortMessage = abbreviate(e.getMessage());
            log.error("索引 job 中止 id={} code={}：{}", jobId, abortCode, abortMessage);
        }

        Aggregate aggregate = aggregate(jobId);
        int failedTasks = aggregate.failed();
        if (abortCode != null) {
            jobMapper.markTerminal(jobId, KnowledgeIndexJob.STATUS_FAILED, abortCode, abortMessage);
            report.setJobStatus(KnowledgeIndexJob.STATUS_FAILED);
            report.setErrorCode(abortCode);          // 报告与 job 表一致，保留可恢复的 jobId
            report.setErrorSummary(abortMessage);
        } else if (failedTasks > 0) {
            jobMapper.markTerminal(jobId, KnowledgeIndexJob.STATUS_FAILED, "SOURCES_FAILED",
                    failedTasks + " 个来源索引失败，可用 --resume-job-id 恢复");
            report.setJobStatus(KnowledgeIndexJob.STATUS_FAILED);
        } else {
            jobMapper.markSucceeded(jobId);
            report.setJobStatus(KnowledgeIndexJob.STATUS_SUCCEEDED);
        }
        fillFromTasks(report, aggregate);
        int newSources = (int) chunkMapper.countEnabledAbove(upper);
        report.setScanUpperId(upper);
        report.setScanCompleted(abortCode == null);
        report.setNewSourcesSinceScan(newSources);
        report.setNeedsCatchUp(newSources > 0 || hasSourceChanged(aggregate));
    }

    /** 处理单个来源并落 task；连续失败达到上限即中止本次构建（服务整体不可用时不逐来源空等）。 */
    private void processSource(long jobId, long chunkId, String collection, int[] consecutiveFailures) {
        SourceResult result = indexSource(chunkId, collection);
        recordTask(jobId, result);
        consecutiveFailures[0] = result.success() ? 0 : consecutiveFailures[0] + 1;
        if (consecutiveFailures[0] >= MAX_CONSECUTIVE_FAILURES) {
            throw new IndexCommandException("TOO_MANY_FAILURES",
                    "连续 " + MAX_CONSECUTIVE_FAILURES + " 个来源失败，中止本次构建，可用 --resume-job-id 恢复");
        }
    }

    /**
     * 游标之前需要重做的来源：上次运行失败，或因构建期间变化而被跳过（内容已变，按新版本重做）。
     * 停在运行态 / 等待重试的来源若在游标之前（批已提交但未落终态）同样重做。
     */
    private List<KnowledgeIndexTask> unfinishedTasks(long jobId, long cursor) {
        return taskMapper.selectLatestPerChunk(jobId).stream()
                .filter(task -> task.getChunkId() <= cursor)
                .filter(task -> KnowledgeIndexTask.STATUS_FAILED.equals(task.getStatus())
                        || KnowledgeIndexTask.STATUS_RUNNING.equals(task.getStatus())
                        || KnowledgeIndexTask.STATUS_RETRY_WAIT.equals(task.getStatus())
                        || (KnowledgeIndexTask.STATUS_SKIPPED.equals(task.getStatus())
                            && "SOURCE_CHANGED".equals(task.getLastErrorCode())))
                .toList();
    }

    private record Aggregate(List<KnowledgeIndexTask> latest, int succeeded, int failed, int skipped) {
    }

    private Aggregate aggregate(long jobId) {
        List<KnowledgeIndexTask> latest = taskMapper.selectLatestPerChunk(jobId);
        return new Aggregate(latest,
                (int) latest.stream().filter(t -> KnowledgeIndexTask.STATUS_SUCCEEDED.equals(t.getStatus())).count(),
                (int) latest.stream().filter(t -> KnowledgeIndexTask.STATUS_FAILED.equals(t.getStatus())).count(),
                (int) latest.stream().filter(t -> KnowledgeIndexTask.STATUS_SKIPPED.equals(t.getStatus())).count());
    }

    private static boolean hasSourceChanged(Aggregate aggregate) {
        return aggregate.latest().stream().anyMatch(t -> "SOURCE_CHANGED".equals(t.getLastErrorCode()));
    }

    /** 报告的来源计数与清单取自 task 表聚合（恢复场景下包含上次运行的结果）。 */
    private void fillFromTasks(IndexReport report, Aggregate aggregate) {
        report.setSourceTotal(aggregate.latest().size());
        report.setSuccessSources(aggregate.succeeded());
        for (KnowledgeIndexTask task : aggregate.latest()) {
            KnowledgeChunk chunk = chunkMapper.selectSnapshot(task.getChunkId());
            String title = chunk == null ? null : chunk.getTitle();
            if (KnowledgeIndexTask.STATUS_FAILED.equals(task.getStatus())) {
                report.addFailed(task.getChunkId(), title, task.getLastErrorCode() + "：" + task.getLastError());
            } else if (KnowledgeIndexTask.STATUS_SKIPPED.equals(task.getStatus())) {
                report.addSkipped(task.getChunkId(), title, task.getLastErrorCode() + "：" + task.getLastError());
            }
        }
    }

    /** task 与来源处理结果同事务落库；同一来源版本复用同一行（attempts 递增），不新增重复行。 */
    private void recordTask(long jobId, SourceResult result) {
        if (result.sourceVersion() == null || result.sourceHash() == null) {
            return;   // 来源已删除 / 未启用：无版本可记，仅体现在报告计数
        }
        tx.executeWithoutResult(status -> {
            KnowledgeIndexTask task = taskMapper.selectByKey(jobId, result.chunkId(), result.sourceVersion(),
                    KnowledgeIndexTask.OP_UPSERT);
            if (task == null) {
                task = new KnowledgeIndexTask();
                task.setJobId(jobId);
                task.setChunkId(result.chunkId());
                task.setSourceVersion(result.sourceVersion());
                task.setSourceHash(result.sourceHash());
                task.setOperation(KnowledgeIndexTask.OP_UPSERT);
                task.setStatus(KnowledgeIndexTask.STATUS_PENDING);
                task.setAttempts(0);
                task.setUpdatedAt(LocalDateTime.now());
                taskMapper.insert(task);
            }
            taskMapper.markResult(task.getId(), result.status(), result.success() ? result.segmentCount() : null,
                    result.errorCode(), abbreviate(result.error()));
        });
    }

    // ==================== 对账 ====================

    /**
     * 逐来源对账并填充缺失 / 过期 / 多余与段数。{@code fillSourceCounts} 为 true（VERIFY）时，
     * 来源总数 / 成功 / 失败取对账口径；为 false（BUILD）时保留任务口径的计数，两者不混写。
     */
    private void reconcileInto(IndexReport report, boolean fillSourceCounts) {
        String collection = report.getCollection();
        if (collection == null || collection.isBlank()) {
            return;
        }
        String fingerprint = embedding.profile().fingerprint();
        String indexVersion = props.getIndex().getVersion();
        try {
            IndexManifest manifest = vectorStore.describeCollection(collection, Deadline.unbounded());
            if (!manifest.isCompatibleWith(embedding.profile().dimensions())) {
                throw new IndexCommandException("COLLECTION_INCOMPATIBLE",
                        "collection " + collection + " 维度/距离(" + manifest.dimensions() + "," + manifest.distance()
                                + ")与当前 profile 不一致");
            }
            Map<Long, List<PointMeta>> byChunk = new LinkedHashMap<>();
            for (PointMeta meta : vectorStore.scrollAll(collection, Deadline.unbounded())) {
                byChunk.computeIfAbsent(meta.chunkId(), k -> new ArrayList<>()).add(meta);
            }
            int total = 0;
            int success = 0;
            int failed = 0;
            int expected = 0;
            int actual = 0;
            long cursor = 0;
            while (true) {
                List<KnowledgeChunk> batch = chunkMapper.scanEnabledAfter(cursor, Long.MAX_VALUE, SCAN_BATCH_SIZE);
                if (batch.isEmpty()) {
                    break;
                }
                for (KnowledgeChunk chunk : batch) {
                    cursor = chunk.getId();
                    total++;
                    String computed = segmenter.sourceHash(chunk);
                    if (chunk.getContentHash() != null && !chunk.getContentHash().equals(computed)) {
                        // 原文变了但 hash 未更新：旧索引不能视为有效，需要重新构建修复。
                        // 该来源在 Qdrant 里的 point 属于「过期」，不能因跳过逐 point 比对被误报成「多余」。
                        byChunk.remove(chunk.getId());
                        failed++;
                        report.addStale(chunk.getId(), chunk.getTitle(),
                                "原文与 content_hash 不一致（版本 v" + chunk.getContentVersion() + "），需重新构建修复");
                        continue;
                    }
                    String hash = chunk.getContentHash() == null ? computed : chunk.getContentHash();
                    Set<UUID> expectedIds = new HashSet<>();
                    List<KnowledgeSegment> expectedPieces = segmenter.segment(chunk.getContent());
                    for (KnowledgeSegment segment : expectedPieces) {
                        expectedIds.add(segmenter.pointId(indexVersion, chunk.getId(), chunk.getContentVersion(), hash,
                                segment.segmentNo()));
                    }
                    expected += expectedIds.size();
                    List<PointMeta> points = byChunk.getOrDefault(chunk.getId(), List.of());
                    List<PointMeta> valid = new ArrayList<>();
                    List<String> staleReasons = new ArrayList<>();
                    for (PointMeta point : points) {
                        if (!point.isComplete()) {
                            staleReasons.add("payload 不完整");
                        } else if (!fingerprint.equals(point.embeddingFingerprint())
                                || !indexVersion.equals(point.indexVersion())) {
                            staleReasons.add("其它 embedding profile / index_version");
                        } else if (point.sourceVersion() != chunk.getContentVersion()
                                || !hash.equals(point.sourceHash())) {
                            staleReasons.add("旧版本 v" + point.sourceVersion());
                        } else if (!Objects.equals(point.positionId(), chunk.getPositionId()) || !"ENABLED".equals(point.status())
                                || point.segmentNo() < 0 || point.segmentNo() >= expectedPieces.size()
                                || !expectedPieces.get(point.segmentNo()).text().equals(point.segmentText())
                                || !segmenter.pointId(indexVersion, chunk.getId(), chunk.getContentVersion(), hash, point.segmentNo()).equals(point.id())) {
                            staleReasons.add("payload 岗位/状态/段正文或段号不一致");
                        } else if (expectedIds.contains(point.id())) {
                            valid.add(point);
                        } else {
                            staleReasons.add("切分结果之外的 point");
                        }
                    }
                    actual += valid.size();
                    boolean ok = valid.size() == expectedIds.size() && staleReasons.isEmpty();
                    if (valid.size() < expectedIds.size()) {
                        report.addMissing(chunk.getId(), chunk.getTitle(),
                                "期望 " + expectedIds.size() + " 段，有效 " + valid.size() + " 段");
                    }
                    if (!staleReasons.isEmpty()) {
                        report.addStale(chunk.getId(), chunk.getTitle(),
                                staleReasons.size() + " 个过期 point：" + String.join("；", staleReasons.stream().distinct().toList()));
                    }
                    if (ok) {
                        success++;
                    } else {
                        failed++;
                    }
                    byChunk.remove(chunk.getId());
                }
            }
            for (Map.Entry<Long, List<PointMeta>> orphan : byChunk.entrySet()) {
                KnowledgeChunk chunk = chunkMapper.selectSnapshot(orphan.getKey());
                report.addExtra(orphan.getKey(), chunk == null ? null : chunk.getTitle(),
                        "来源" + (chunk == null ? "已删除" : "状态为 " + chunk.getStatus())
                                + "，Qdrant 残留 " + orphan.getValue().size() + " 个 point");
            }
            report.setConsistentSources(success);
            report.setExpectedSegments(expected);
            report.setActualSegments(actual);
            if (fillSourceCounts) {
                report.setSourceTotal(total);
                report.setSuccessSources(success);
                report.setFailedSources(failed);
            }
        } catch (VectorStoreException e) {
            throw new IndexCommandException(e.getError().name(), "对账失败：" + e.getMessage());
        }
    }

    private static boolean isJobSucceeded(IndexReport report) {
        return KnowledgeIndexJob.STATUS_SUCCEEDED.equals(report.getJobStatus());
    }

    private void fillProfile(IndexReport report) {
        EmbeddingProfile profile = embedding.profile();
        report.setDatabase(databaseName());
        report.setEmbeddingProvider(profile.providerId());
        report.setModel(profile.model());
        report.setDimensions(profile.dimensions());
        report.setEmbeddingFingerprint(profile.fingerprint());
        report.setIndexVersion(props.getIndex().getVersion());
    }

    /** 报告只记库名，不含连接串与密码。 */
    private String databaseName() {
        String name = databaseName;
        if (name == null) {
            try (Connection connection = dataSource.getConnection()) {
                name = connection.getCatalog();
            } catch (SQLException e) {
                name = "unknown";
            }
            databaseName = name;
        }
        return name;
    }

    private static String abbreviate(String text) {
        if (text == null) {
            return null;
        }
        return text.length() > ERROR_TEXT_LIMIT ? text.substring(0, ERROR_TEXT_LIMIT) : text;
    }

    private static long elapsedMs(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000;
    }
}
