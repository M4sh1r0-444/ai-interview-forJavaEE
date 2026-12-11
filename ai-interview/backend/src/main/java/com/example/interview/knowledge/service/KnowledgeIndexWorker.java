package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.entity.KnowledgeIndexTask;
import com.example.interview.knowledge.mapper.KnowledgeIndexJobMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
public class KnowledgeIndexWorker {
    private final RagProperties props;
    private final KnowledgeIndexJobMapper jobs;
    private final KnowledgeIndexJobService jobService;
    private final KnowledgeIndexScanner scanner;
    private final KnowledgeIndexLeaseService leases;
    private final KnowledgeIndexService index;
    private final Executor executor;
    private final AtomicBoolean active = new AtomicBoolean();
    private final String owner = UUID.randomUUID().toString();

    public KnowledgeIndexWorker(RagProperties props, KnowledgeIndexJobMapper jobs, KnowledgeIndexJobService jobService,
            KnowledgeIndexScanner scanner, KnowledgeIndexLeaseService leases, KnowledgeIndexService index,
            @Qualifier("knowledgeIndexExecutor") Executor executor) {
        this.props=props; this.jobs=jobs; this.jobService=jobService; this.scanner=scanner;
        this.leases=leases; this.index=index; this.executor=executor;
    }

    @Scheduled(fixedDelayString="${rag.index.poll-interval-ms:5000}")
    public void poll() {
        if (!props.getIndex().isWorkerEnabled() || !active.compareAndSet(false,true)) return;
        try { executor.execute(() -> {
            try { runOnce(); }
            catch (RuntimeException e) { log.warn("索引调度失败 kind={}", e.getClass().getSimpleName()); }
            finally { active.set(false); }
        }); } catch (RuntimeException rejected) { active.set(false); }
    }

    /** Bounded work per poll; persisted queues and retry timestamps survive restarts. */
    public void runOnce() {
        if (!props.getIndex().isWorkerEnabled()) return;
        for (var job : jobs.selectActiveWorkerJobs()) {
            scanner.scanPage(job.getId());
            var snapshot=jobService.get(job.getId());
            if (snapshot.scanCompleted() && snapshot.total()==0) {
                try { jobService.requireReplayable(job); index.prepareJob(job); }
                catch (RuntimeException e) {
                    jobs.markTerminal(job.getId(),"FAILED",KnowledgeIndexRetryPolicy.code(e),"空索引初始化失败，请检查平台向量配置");
                }
            }
            jobService.aggregate(job.getId());
        }
        for (int n=0; n<100 && props.getIndex().isWorkerEnabled() && !Thread.currentThread().isInterrupted(); n++) {
            KnowledgeIndexTask task = leases.claim(owner);
            if (task == null) break;
            execute(task);
            jobService.aggregate(task.getJobId());
        }
    }

    public void execute(KnowledgeIndexTask task) {
        try {
            if (task.getAttempts() > Math.min(5,props.getIndex().getMaxAttempts()))
                throw new IndexCommandException("ATTEMPTS_EXHAUSTED", "进程中断后本轮尝试次数已耗尽");
            var job = jobService.require(task.getJobId());
            jobService.requireReplayable(job);
            var result = index.indexTask(job, task, () -> leases.checkpoint(task));
            leases.finish(task, result.status(), result.segmentCount(), result.errorCode(), result.error(), null);
        } catch (KnowledgeIndexLeaseService.LeaseLostException lost) {
            log.info("索引任务租约已丢失 taskId={} token={}",task.getId(),task.getLeaseToken());
        } catch (RuntimeException e) {
            String code = KnowledgeIndexRetryPolicy.code(e);
            Long delay = KnowledgeIndexRetryPolicy.delay(e,task.getAttempts(),props.getIndex().getMaxAttempts());
            // Persist only allowlisted classifications. Never persist remote bodies, source text, keys or URLs.
            leases.finish(task, delay == null ? "FAILED" : "RETRY_WAIT", null, code,
                    "索引执行失败：" + code + "；检查平台向量配置或服务可用性", delay);
            log.warn("索引任务失败 taskId={} kind={} retry={}",task.getId(),code,delay != null);
        }
    }
}
