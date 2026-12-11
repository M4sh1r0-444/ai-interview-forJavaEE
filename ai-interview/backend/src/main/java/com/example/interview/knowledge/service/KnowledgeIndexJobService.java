package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.exception.BizException;
import com.example.interview.common.result.ResultCode;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.dto.*;
import com.example.interview.knowledge.embedding.EmbeddingProvider;
import com.example.interview.knowledge.embedding.ConfiguredEmbeddingProvider;
import com.example.interview.knowledge.entity.*;
import com.example.interview.knowledge.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class KnowledgeIndexJobService {
    private final KnowledgeIndexJobMapper jobs;
    private final KnowledgeIndexTaskMapper tasks;
    private final KnowledgeChunkMapper chunks;
    private final EmbeddingProvider embedding;
    private final RagProperties props;

    public boolean configured() {
        return configured(ConfiguredEmbeddingProvider.snapshot(embedding));
    }

    private boolean configured(EmbeddingProvider provider) {
        return provider.configured() && text(props.getQdrant().getUrl())
                && text(props.getQdrant().getWriteCollection())
                && !props.getQdrant().getWriteCollection().equals(props.getQdrant().getReadAlias());
    }

    public void requireWrites() {
        if (!props.getIndex().isAdminWriteEnabled()) throw busy("知识维护窗口，暂不能写入知识或启动构建");
    }

    // Called inside the same transaction as the authoritative source write. Never accesses a remote service.
    @Transactional
    public Long enqueue(KnowledgeChunk chunk, String requestedBy) {
        if (!configured()) return null;
        KnowledgeIndexJob job = newJob("ENABLED".equals(chunk.getStatus()) ? "INCREMENTAL" : "DELETE", requestedBy);
        job.setTargetCollection(props.getQdrant().getWriteCollection());
        job.setScanCompleted(1);
        jobs.insert(job);
        addTask(job.getId(), chunk);
        return job.getId();
    }

    @Transactional
    public KnowledgeIndexJobAcceptedVO rebuild(String requestedBy) {
        requireWrites();
        if (!configured()) throw new BizException(ResultCode.PARAM_OUT_OF_RANGE, "向量配置不完整，无法构建索引");
        if (!props.getIndex().isWorkerEnabled()) throw busy("索引 worker 未开启，无法启动全量构建");
        KnowledgeIndexJob job = newJob("REBUILD", requestedBy);
        job.setTargetCollection("allocating");
        job.setActiveRebuildKey("ALL");
        job.setScanUpperId(chunks.selectMaxEnabledId());
        try { jobs.insert(job); } catch (DuplicateKeyException e) { throw busy("已有全量构建正在运行"); }
        String version = job.getIndexVersion().replaceAll("[^A-Za-z0-9_-]", "_");
        version = version.substring(0, Math.min(version.length(), 50));
        job.setTargetCollection("knowledge_" + version + "_j" + job.getId());
        if (job.getTargetCollection().equals(props.getQdrant().getReadAlias())
                || job.getTargetCollection().equals(props.getQdrant().getWriteCollection()))
            throw busy("生成的构建目标与在线目标冲突，请调整配置");
        jobs.updateById(job);
        return KnowledgeIndexJobAcceptedVO.of(job);
    }

    public KnowledgeIndexJob require(long id) {
        KnowledgeIndexJob job = jobs.selectById(id);
        if (job == null) throw new BizException(ResultCode.NOT_FOUND_OR_FORBIDDEN);
        return job;
    }

    public KnowledgeIndexJobVO get(long id) {
        KnowledgeIndexJob j = require(id);
        List<KnowledgeIndexTask> ts = tasks.selectLatestPerChunk(id);
        return new KnowledgeIndexJobVO(id, j.getJobType(), j.getStatus(), Integer.valueOf(1).equals(j.getScanCompleted()),
                ts.size(), count(ts,"PENDING"), count(ts,"RUNNING"), count(ts,"RETRY_WAIT"),
                count(ts,"SUCCEEDED"), count(ts,"FAILED"), count(ts,"SKIPPED"), j.getTargetCollection(),
                j.getIndexVersion(), j.getErrorCode(), j.getErrorSummary(), j.getManualRetryCount(),
                tasks.selectForJob(id).stream().filter(t -> "SKIPPED".equals(t.getStatus()))
                    .map(t -> new KnowledgeIndexJobVO.SkippedSource(t.getChunkId(), t.getSourceVersion(), t.getLastErrorCode())).toList());
    }

    @Transactional
    public KnowledgeIndexJobAcceptedVO retry(long id) {
        KnowledgeIndexJob job = jobs.lockById(id);
        if (job == null) throw new BizException(ResultCode.NOT_FOUND_OR_FORBIDDEN);
        if (!"FAILED".equals(job.getStatus()) || "BOOTSTRAP".equals(job.getJobType()))
            throw busy("只允许重试失败的后台任务；CLI 构建请用 resume-job-id");
        if (!props.getIndex().isWorkerEnabled()) throw busy("索引 worker 未开启");
        if (!"REBUILD".equals(job.getJobType()) && jobs.lockActiveRebuild() != null)
            throw busy("另一个全量构建正在运行");
        // Replay only the frozen snapshot. A changed deployment must restore its profile or start a new rebuild.
        try { requireReplayable(job); }
        catch (IndexCommandException e) { throw new BizException(ResultCode.PARAM_OUT_OF_RANGE, e.getMessage()); }
        try { jobs.retryWorkerJob(id, "REBUILD".equals(job.getJobType()) ? "ALL" : null); }
        catch (DuplicateKeyException e) { throw busy("另一个全量构建正在运行"); }
        tasks.retryFailed(id);
        job.setStatus("QUEUED");
        return KnowledgeIndexJobAcceptedVO.of(job);
    }

    public void requireReplayable(KnowledgeIndexJob job) {
        EmbeddingProvider current = ConfiguredEmbeddingProvider.snapshot(embedding);
        if (!configured(current) || !Objects.equals(job.getEmbeddingFingerprint(), current.profile().fingerprint())
                || !Objects.equals(job.getEmbeddingProfileJson() == null ? null :
                    JsonUtils.parse(job.getEmbeddingProfileJson(), java.util.Map.class), current.profile().toSnapshot())
                || !Objects.equals(job.getIndexVersion(), props.getIndex().getVersion()))
            throw new IndexCommandException("PROFILE_MISMATCH", "任务 profile 无法重放；请恢复原平台 Embedding 配置，或发起新构建");
    }

    public void addTask(long jobId, KnowledgeChunk source) {
        String op = "ENABLED".equals(source.getStatus()) ? "UPSERT" : "DELETE";
        if (tasks.selectByKey(jobId, source.getId(), source.getContentVersion(), op) != null) return;
        KnowledgeIndexTask task = new KnowledgeIndexTask();
        task.setJobId(jobId); task.setChunkId(source.getId()); task.setSourceVersion(source.getContentVersion());
        task.setSourceHash(source.getContentHash()); task.setOperation(op); task.setStatus("PENDING"); task.setAttempts(0);
        tasks.insert(task);
    }

    @Transactional
    public void aggregate(long id) {
        KnowledgeIndexJob j = jobs.lockById(id);
        if (j == null || !("QUEUED".equals(j.getStatus()) || "RUNNING".equals(j.getStatus()))
                || !Integer.valueOf(1).equals(j.getScanCompleted())) return;
        List<KnowledgeIndexTask> all = tasks.selectForJob(id);
        if (all.stream().anyMatch(t -> List.of("PENDING","RUNNING","RETRY_WAIT").contains(t.getStatus()))) return;
        List<KnowledgeIndexTask> latest = tasks.selectLatestPerChunk(id);
        if (latest.stream().anyMatch(t -> "FAILED".equals(t.getStatus())))
            jobs.markTerminal(id, "FAILED", "SOURCES_FAILED", "部分来源索引失败，可重试失败任务");
        else jobs.markSucceeded(id);
    }

    private KnowledgeIndexJob newJob(String type, String by) {
        var profile = ConfiguredEmbeddingProvider.snapshot(embedding).profile();
        KnowledgeIndexJob j = new KnowledgeIndexJob();
        j.setJobType(type); j.setRequestedBy(by); j.setIndexVersion(props.getIndex().getVersion());
        j.setEmbeddingFingerprint(profile.fingerprint());
        j.setEmbeddingProfileJson(JsonUtils.toJson(profile.toSnapshot()));
        j.setStatus("QUEUED"); j.setScanCursor(0L); j.setScanUpperId(0L); j.setScanCompleted(0); j.setManualRetryCount(0);
        return j;
    }
    private static long count(List<KnowledgeIndexTask> ts, String status) { return ts.stream().filter(t -> status.equals(t.getStatus())).count(); }
    private static boolean text(String s) { return s != null && !s.isBlank(); }
    private static BizException busy(String message) { return new BizException(ResultCode.KNOWLEDGE_INDEX_BUSY, message); }
}
