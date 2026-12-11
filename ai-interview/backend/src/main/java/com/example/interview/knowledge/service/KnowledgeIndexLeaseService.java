package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.entity.*;
import com.example.interview.knowledge.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class KnowledgeIndexLeaseService {
    private final KnowledgeIndexTaskMapper tasks;
    private final KnowledgeIndexJobMapper jobs;
    private final KnowledgeChunkMapper chunks;
    private final KnowledgeIndexScanner scanner;
    private final KnowledgeSegmenter segmenter;
    private final KnowledgeIndexJobService jobService;
    private final RagProperties props;
    private final Clock knowledgeIndexClock;

    @Transactional
    public KnowledgeIndexTask claim(String owner) {
        if (!props.getIndex().isWorkerEnabled()) return null;
        LocalDateTime now = now();
        KnowledgeIndexTask t = tasks.lockClaimable(now);
        if (t == null) return null;
        tasks.claim(t.getId(), owner, now.plusNanos(props.getIndex().getLeaseMs()*1_000_000));
        jobs.startWorkerJob(t.getJobId());
        return tasks.selectById(t.getId());
    }

    public void checkpoint(KnowledgeIndexTask t) {
        if (Thread.currentThread().isInterrupted() || !props.getIndex().isWorkerEnabled()) throw new LeaseLostException();
        LocalDateTime now = now();
        if (tasks.renew(t.getId(), t.getLeaseOwner(), t.getLeaseToken(), now,
                now.plusNanos(props.getIndex().getLeaseMs()*1_000_000)) != 1) throw new LeaseLostException();
    }

    @Transactional
    public boolean finish(KnowledgeIndexTask task, String state, Integer segments, String code, String error, Long retryMs) {
        // Same lock order as scanner: job then source. Prevent aggregate/retry racing with late acknowledgements.
        if (jobs.lockById(task.getJobId()) == null) return false;
        if ("SUCCEEDED".equals(state) && "UPSERT".equals(task.getOperation())) {
            KnowledgeChunk current = chunks.lockSnapshot(task.getChunkId());
            if (current == null || !"ENABLED".equals(current.getStatus())
                    || !Objects.equals(current.getContentVersion(), task.getSourceVersion())
                    || !Objects.equals(current.getContentHash(), task.getSourceHash())
                    || !Objects.equals(segmenter.sourceHash(current), task.getSourceHash())) {
                state="SKIPPED"; code="SOURCE_CHANGED"; error="确认前来源版本已变化，已安排同步";
            }
        }
        int updated = tasks.finish(task.getId(), task.getLeaseOwner(), task.getLeaseToken(), now(), state,
                segments, code, error, retryMs == null ? null : now().plusNanos(retryMs*1_000_000));
        if (updated != 1) return false;
        if ("SOURCE_CHANGED".equals(code)) {
            KnowledgeChunk current = chunks.lockSnapshot(task.getChunkId());
            if (current != null) {
                scanner.alignHash(current);
                if (!Objects.equals(current.getContentVersion(), task.getSourceVersion())
                        || !Objects.equals(current.getContentHash(), task.getSourceHash())
                        || !Objects.equals("ENABLED".equals(current.getStatus()) ? "UPSERT" : "DELETE", task.getOperation()))
                    jobService.addTask(task.getJobId(), current);
            }
        }
        return true;
    }

    public LocalDateTime now() { return LocalDateTime.now(knowledgeIndexClock); }
    public static class LeaseLostException extends RuntimeException {}
}
