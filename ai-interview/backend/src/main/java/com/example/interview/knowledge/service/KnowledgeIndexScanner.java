package com.example.interview.knowledge.service;

import com.example.interview.knowledge.entity.*;
import com.example.interview.knowledge.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class KnowledgeIndexScanner {
    private final KnowledgeIndexJobMapper jobs;
    private final KnowledgeChunkMapper chunks;
    private final KnowledgeIndexJobService jobService;
    private final KnowledgeSegmenter segmenter;

    /** One short DB transaction per page. No Embedding/Qdrant calls while holding locks. */
    @Transactional
    public void scanPage(long id) {
        KnowledgeIndexJob job = jobs.lockById(id);
        if (job == null || !java.util.List.of("QUEUED","RUNNING").contains(job.getStatus())) return;
        jobs.startWorkerJob(id);
        job.setStatus("RUNNING");
        if (!"REBUILD".equals(job.getJobType()) || Integer.valueOf(1).equals(job.getScanCompleted())) return;
        var page = chunks.scanEnabledAfter(job.getScanCursor(), job.getScanUpperId(), 100);
        for (KnowledgeChunk snapshot : page) {
            KnowledgeChunk source = chunks.lockSnapshot(snapshot.getId());
            if (source != null && "ENABLED".equals(source.getStatus())) {
                alignHash(source);
                jobService.addTask(id, source);
            }
        }
        if (!page.isEmpty()) job.setScanCursor(page.get(page.size()-1).getId());
        if (page.size() < 100 || job.getScanCursor() >= job.getScanUpperId()) job.setScanCompleted(1);
        jobs.updateById(job);
    }

    /** Caller holds the source row lock. Hash repair always advances the version. */
    public void alignHash(KnowledgeChunk source) {
        String hash = segmenter.sourceHash(source);
        if (hash.equals(source.getContentHash())) return;
        if (source.getContentHash() == null) chunks.backfillHash(source.getId(), source.getContentVersion(), hash);
        else {
            chunks.repairHash(source.getId(), source.getContentVersion(), source.getContentHash(), hash);
            source.setContentVersion(source.getContentVersion()+1);
        }
        source.setContentHash(hash);
    }
}
