package com.example.interview.knowledge.service;

import com.example.interview.common.exception.BizException;
import com.example.interview.common.result.ResultCode;
import com.example.interview.knowledge.dto.KnowledgeUpsertRequest;
import com.example.interview.knowledge.dto.KnowledgeCreateVO;
import org.springframework.beans.BeanUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.example.interview.knowledge.entity.KnowledgeChunk;
import com.example.interview.knowledge.mapper.KnowledgeChunkMapper;
import com.example.interview.position.mapper.PositionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 知识库管理服务（计划 §5.5-25/26）：新增片段（落库即入全文索引，立即可检索）与
 * FULLTEXT 索引重建；新增后刷新关键词词典（计划 §6.5-1）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeAdminService {

    private final KnowledgeChunkMapper chunkMapper;
    private final PositionMapper positionMapper;
    private final KeywordExtractor keywordExtractor;
    private final KnowledgeSegmenter segmenter;
    private final KnowledgeIndexJobService indexJobs;

    /** 新增知识片段（sourceType=MANUAL），刷新词典使其立即可被检索。 */
    @Transactional
    public KnowledgeCreateVO create(KnowledgeUpsertRequest req) {
        indexJobs.requireWrites();
        if (positionMapper.selectById(req.getPositionId()) == null) {
            throw new BizException(ResultCode.PARAM_OUT_OF_RANGE, "岗位不存在：" + req.getPositionId());
        }
        KnowledgeChunk chunk = new KnowledgeChunk();
        chunk.setPositionId(req.getPositionId());
        chunk.setTitle(req.getTitle());
        chunk.setContent(req.getContent());
        chunk.setKeywords(req.getKeywords());
        chunk.setSkillTags(req.getSkillTags());
        chunk.setSourceType("MANUAL");
        chunk.setStatus("ENABLED");
        // V10：新来源自带版本与规范 hash，后续向量索引据此判定是否需要重建（存量记录由批量构建回填）
        chunk.setContentVersion(1L);
        chunk.setContentHash(segmenter.sourceHash(chunk));
        chunkMapper.insert(chunk);
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        Long jobId = indexJobs.enqueue(chunk, authentication == null ? null : authentication.getName());
        refreshAfterCommit();
        log.info("新增知识片段 id={} position={} title={}", chunk.getId(), req.getPositionId(), req.getTitle());
        var response = new KnowledgeCreateVO();
        BeanUtils.copyProperties(chunkMapper.selectSnapshot(chunk.getId()), response);
        response.setIndexJobId(jobId);
        response.setIndexStatus(jobId == null ? "NOT_CONFIGURED" : "PENDING");
        return response;
    }

    /** Internal source synchronization; no new public CRUD API. Source and task commit atomically. */
    @Transactional
    public Long synchronize(long id, KnowledgeUpsertRequest req, String status) {
        indexJobs.requireWrites();
        if (!java.util.List.of("ENABLED","DISABLED").contains(status))
            throw new BizException(ResultCode.PARAM_OUT_OF_RANGE, "知识状态不合法");
        KnowledgeChunk source = chunkMapper.lockSnapshot(id);
        if (source == null) throw new BizException(ResultCode.NOT_FOUND_OR_FORBIDDEN);
        if (req != null) {
            if (positionMapper.selectById(req.getPositionId()) == null)
                throw new BizException(ResultCode.PARAM_OUT_OF_RANGE, "岗位不存在");
            source.setPositionId(req.getPositionId()); source.setTitle(req.getTitle()); source.setContent(req.getContent());
            source.setKeywords(req.getKeywords()); source.setSkillTags(req.getSkillTags());
        }
        source.setStatus(status); source.setContentVersion(source.getContentVersion()+1);
        source.setContentHash(segmenter.sourceHash(source));
        chunkMapper.updateById(source);
        Long job = indexJobs.enqueue(source, null);
        refreshAfterCommit();
        return job;
    }

    private void refreshAfterCommit() {
        TransactionSynchronizationManager.registerSynchronization(
            new TransactionSynchronization() {
                @Override public void afterCommit() {
                    try { keywordExtractor.refresh(); }
                    catch (RuntimeException e) { log.warn("知识已保存，词典刷新失败 kind={}",e.getClass().getSimpleName()); }
                }
            });
    }

    /** 重建全文索引（OPTIMIZE TABLE）。 */
    public void rebuild() {
        chunkMapper.rebuildFulltextIndex();
        log.info("知识库全文索引已重建（OPTIMIZE TABLE knowledge_chunk）");
    }
}
