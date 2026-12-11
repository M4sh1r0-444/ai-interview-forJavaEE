package com.example.interview.knowledge;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.exception.BizException;
import com.example.interview.knowledge.dto.*;
import com.example.interview.knowledge.embedding.*;
import com.example.interview.knowledge.entity.*;
import com.example.interview.knowledge.mapper.*;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.service.*;
import com.example.interview.knowledge.vector.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real MySQL transactions/locks and controllable time; remote clients are protocol stubs, not semantic evaluation. */
@SpringBootTest(properties={"rag.index.poll-interval-ms=3600000","rag.qdrant.url=http://127.0.0.1:6333",
        "rag.qdrant.write-collection=p3_mock_target","rag.embedding.dimensions=8"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class KnowledgeIndexLifecycleIT {
    @Autowired KnowledgeAdminService admin;
    @Autowired KnowledgeIndexJobService jobs;
    @Autowired KnowledgeIndexJobMapper jobMapper;
    @SpyBean KnowledgeIndexTaskMapper tasks;
    @Autowired KnowledgeChunkMapper chunks;
    @Autowired KnowledgeIndexLeaseService leases;
    @Autowired KnowledgeIndexScanner scanner;
    @Autowired KnowledgeIndexWorker worker;
    @Autowired KnowledgeSegmenter segmenter;
    @Autowired RagProperties props;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @MockBean EmbeddingProvider embedding;
    @MockBean VectorStore vector;
    @MockBean(name="knowledgeIndexClock") Clock clock;
    final List<Long> sourceIds=new ArrayList<>();
    final List<Long> rebuildIds=new ArrayList<>();
    Instant instant;
    final String marker="P3_IT_"+UUID.randomUUID();

    @BeforeEach void setup() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()",String.class)).isEqualTo("ai_interview_test");
        instant=Instant.now(); time(instant);
        props.getIndex().setWorkerEnabled(true); props.getIndex().setAdminWriteEnabled(true);
        when(embedding.configured()).thenReturn(true);
        when(embedding.profile()).thenReturn(EmbeddingProfile.of("localhost","p3-stub",8,1,"query-v2","doc-v1","norm-v1","split-v1"));
        when(embedding.embedDocuments(anyList(),any())).thenAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            List<String> input=call.getArgument(0);
            return input.stream().map(s -> new float[]{1,0,0,0,0,0,0,0}).toList();
        });
    }
    void time(Instant value) { instant=value; when(clock.instant()).thenReturn(value); when(clock.getZone()).thenReturn(ZoneId.systemDefault()); }
    KnowledgeUpsertRequest request() {
        var r=new KnowledgeUpsertRequest(); r.setPositionId(1L); r.setTitle(marker); r.setContent("缓存击穿使用互斥锁重建，逻辑过期可以提高可用性。");
        r.setKeywords("缓存击穿,互斥锁"); r.setSkillTags("redis_mq"); return r;
    }
    KnowledgeCreateVO create() { var c=admin.create(request()); sourceIds.add(c.getId()); return c; }
    KnowledgeIndexTask task(long job) { return tasks.selectForJob(job).get(0); }
    KnowledgeIndexTask claim() { return leases.claim("test-worker"); }
    void complete(KnowledgeIndexTask t) { worker.execute(t); jobs.aggregate(t.getJobId()); }
    long rebuild() { long id=jobs.rebuild("p3-it").jobId(); rebuildIds.add(id); return id; }
    @AfterEach void cleanup() {
        reset(tasks);
        for(long id:sourceIds) {
            var ids=jdbc.queryForList("SELECT DISTINCT job_id FROM knowledge_index_task WHERE chunk_id=?",Long.class,id);
            for(long job:ids) {
                jdbc.update("DELETE FROM knowledge_index_task WHERE job_id=?",job);
                jdbc.update("DELETE FROM knowledge_index_job WHERE id=?",job);
            }
            jdbc.update("DELETE FROM knowledge_chunk WHERE id=? AND title=?",id,marker);
        }
        for(long id:rebuildIds) {
            jdbc.update("DELETE FROM knowledge_index_task WHERE job_id=?",id);
            jdbc.update("DELETE FROM knowledge_index_job WHERE id=?",id);
        }
        props.getIndex().setWorkerEnabled(false);
        props.getIndex().setAdminWriteEnabled(true);
    }

    @Test void saveAndTaskCommitTogetherAndRollbackTogether() {
        var c=create();
        assertThat(c.getIndexStatus()).isEqualTo("PENDING");
        assertThat(c.getCreatedAt()).isNotNull();
        assertThat(chunks.searchByFulltext(1L,"+互斥锁",100)).extracting(KnowledgeChunk::getId).contains(c.getId());
        assertThat(task(c.getIndexJobId()).getSourceHash()).isEqualTo(segmenter.sourceHash(c));
        Long[] rolled=new Long[2];
        tx.executeWithoutResult(s -> {
            var r=admin.create(request()); rolled[0]=r.getId(); rolled[1]=r.getIndexJobId(); s.setRollbackOnly();
        });
        assertThat(chunks.selectById(rolled[0])).isNull(); assertThat(jobMapper.selectById(rolled[1])).isNull();
        assertThat(tasks.selectForJob(rolled[1])).isEmpty(); verifyNoInteractions(vector);
    }
    @Test void taskInsertFailureRollsBackAuthoritativeSource() {
        doThrow(new org.springframework.dao.DataIntegrityViolationException("test task insert failure"))
                .when(tasks).insert(any(KnowledgeIndexTask.class));
        assertThatThrownBy(() -> admin.create(request())).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_chunk WHERE title=?",Integer.class,marker)).isZero();
    }
    @Test void unconfiguredSavesWithoutJobAndDisabledWorkerKeepsPending() {
        when(embedding.configured()).thenReturn(false); var c=create();
        assertThat(c.getIndexStatus()).isEqualTo("NOT_CONFIGURED"); assertThat(c.getIndexJobId()).isNull();
        when(embedding.configured()).thenReturn(true); props.getIndex().setWorkerEnabled(false);
        var p=create(); assertThat(p.getIndexStatus()).isEqualTo("PENDING"); assertThat(claim()).isNull();
        verifyNoInteractions(vector);
    }
    @Test void externalFailureDoesNotLoseOriginalAndBackoffIsDurable() {
        var c=create(); when(embedding.embedDocuments(anyList(),any())).thenThrow(new EmbeddingException(EmbeddingError.SERVER_ERROR,"secret body"));
        complete(claim()); var t=task(c.getIndexJobId());
        assertThat(t.getStatus()).isEqualTo("RETRY_WAIT"); assertThat(t.getAttempts()).isEqualTo(1);
        assertThat(t.getNextRetryAt()).isEqualTo(LocalDateTime.ofInstant(instant,ZoneId.systemDefault()).plusSeconds(5).withNano(t.getNextRetryAt().getNano()));
        assertThat(t.getLastError()).doesNotContain("secret body"); assertThat(claim()).isNull();
        assertThat(chunks.selectSnapshot(c.getId())).isNotNull();
        time(instant.plusSeconds(6)); assertThat(claim().getAttempts()).isEqualTo(2);
    }
    @Test void failedTaskCanBeRetriedWithoutRequeueingSucceededOnes() {
        var c=create(); when(embedding.embedDocuments(anyList(),any())).thenThrow(new EmbeddingException(EmbeddingError.AUTH,"unauthorized"));
        complete(claim()); assertThat(jobs.get(c.getIndexJobId()).status()).isEqualTo("FAILED");
        String target=jobs.require(c.getIndexJobId()).getTargetCollection();
        jobs.retry(c.getIndexJobId());
        assertThat(task(c.getIndexJobId()).getAttempts()).isZero();
        assertThat(jobs.require(c.getIndexJobId()).getManualRetryCount()).isEqualTo(1);
        assertThat(jobs.require(c.getIndexJobId()).getTargetCollection()).isEqualTo(target);
        doReturn(List.of(new float[]{1,0,0,0,0,0,0,0})).when(embedding).embedDocuments(anyList(),any());
        complete(claim()); assertThat(jobs.get(c.getIndexJobId()).status()).isEqualTo("SUCCEEDED");
        assertThatThrownBy(() -> jobs.retry(c.getIndexJobId())).isInstanceOf(BizException.class);
    }
    @Test void leaseExpiresAndLateOwnerCannotRenewOrAcknowledge() {
        var c=create(); var first=claim(); assertThat(claim()).isNull();
        leases.checkpoint(first); time(instant.plusSeconds(61)); var next=leases.claim("replacement");
        assertThat(Long.parseLong(next.getLeaseToken())).isGreaterThan(Long.parseLong(first.getLeaseToken()));
        assertThatThrownBy(() -> leases.checkpoint(first)).isInstanceOf(KnowledgeIndexLeaseService.LeaseLostException.class);
        assertThat(leases.finish(first,"SUCCEEDED",1,null,null,null)).isFalse();
        complete(next); assertThat(jobs.get(c.getIndexJobId()).succeeded()).isEqualTo(1);
    }
    @Test void twoWorkersOnlyOneCanHoldATask() throws Exception {
        create(); ExecutorService pool=Executors.newFixedThreadPool(2); CountDownLatch ready=new CountDownLatch(1);
        try {
            var a=pool.submit(() -> { ready.await(); return leases.claim("a"); });
            var b=pool.submit(() -> { ready.await(); return leases.claim("b"); }); ready.countDown();
            assertThat(java.util.stream.Stream.of(a.get(),b.get()).filter(Objects::nonNull).count()).isEqualTo(1);
        } finally { pool.shutdownNow(); }
    }
    @Test void leaseLossBetweenEmbeddingBatchesStopsFurtherWrites() {
        var r=request(); r.setContent("缓存互斥锁。".repeat(600)); var c=admin.create(r); sourceIds.add(c.getId());
        var t=claim(); when(embedding.embedDocuments(anyList(),any())).thenAnswer(call -> {
            time(instant.plusSeconds(61)); return List.of(new float[]{1,0,0,0,0,0,0,0});
        });
        worker.execute(t); verify(vector,never()).upsertPoints(anyString(),anyList(),any());
        assertThat(task(c.getIndexJobId()).getStatus()).isEqualTo("RUNNING");
        assertThat(claim()).isNotNull();
    }
    @Test void staleSourceIsSkippedAndCurrentVersionQueuedInSameJob() {
        var c=create(); var first=claim();
        jdbc.update("UPDATE knowledge_chunk SET content=CONCAT(content,'直接修改') WHERE id=?",c.getId());
        complete(first);
        var vo=jobs.get(c.getIndexJobId()); assertThat(vo.total()).isEqualTo(1); assertThat(vo.pending()).isEqualTo(1);
        assertThat(vo.skippedSources()).hasSize(1); assertThat(tasks.selectForJob(c.getIndexJobId())).hasSize(2);
        assertThat(chunks.selectSnapshot(c.getId()).getContentVersion()).isEqualTo(2);
        complete(claim()); assertThat(jobs.get(c.getIndexJobId()).status()).isEqualTo("SUCCEEDED");
    }
    @Test void changesAtAcknowledgementAreAlsoFenced() {
        var c=create(); var t=claim(); admin.synchronize(c.getId(),null,"DISABLED");
        assertThat(leases.finish(t,"SUCCEEDED",1,null,null,null)).isTrue();
        assertThat(tasks.selectById(t.getId()).getStatus()).isEqualTo("SKIPPED");
        assertThat(tasks.selectLatestPerChunk(t.getJobId()).get(0).getOperation()).isEqualTo("DELETE");
    }
    @Test void disableAndReenableUseBoundedDeleteAndNeverDeleteWholeSource() {
        var c=create(); complete(claim());
        long off=admin.synchronize(c.getId(),null,"DISABLED"); var deleted=claim();
        long on=admin.synchronize(c.getId(),null,"ENABLED"); complete(deleted); complete(claim());
        verify(vector).deleteSourceThroughVersion(eq("p3_mock_target"),eq(c.getId()),eq(2L),anyString(),any());
        verify(vector,never()).deleteSource(anyString(),anyLong(),any());
        assertThat(jobs.get(off).status()).isEqualTo("SUCCEEDED"); assertThat(jobs.get(on).status()).isEqualTo("SUCCEEDED");
    }
    @Test void rebuildCompetitionAndWorkerOffAreBusinessConflicts() throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(2); CountDownLatch ready=new CountDownLatch(1);
        Callable<Long> submit=() -> { ready.await(); try { return jobs.rebuild("p3-it").jobId(); } catch(BizException e) { return -1L; } };
        try {
            var a=pool.submit(submit); var b=pool.submit(submit); ready.countDown();
            var ids=List.of(a.get(),b.get()); rebuildIds.addAll(ids.stream().filter(i -> i>0).toList());
            assertThat(ids.stream().filter(i -> i>0).count()).isEqualTo(1);
            assertThat(ids).contains(-1L);
        } finally { pool.shutdownNow(); }
        props.getIndex().setWorkerEnabled(false);
        assertThatThrownBy(() -> jobs.rebuild("p3-it")).isInstanceOf(BizException.class);
    }
    @Test void scanningResumesFromCommittedPageAndCoversNonSeedSources() {
        for(int n=0;n<101;n++) {
            jdbc.update("INSERT INTO knowledge_chunk(position_id,title,content,keywords,skill_tags,source_type,status) VALUES(1,?,?,'缓存,互斥锁','redis_mq','MANUAL','ENABLED')",marker,"非种子知识缓存使用互斥锁重建");
            sourceIds.add(jdbc.queryForObject("SELECT MAX(id) FROM knowledge_chunk WHERE title=?",Long.class,marker));
        }
        long id=rebuild();
        jdbc.update("UPDATE knowledge_index_job SET scan_cursor=?,scan_upper_id=? WHERE id=?",sourceIds.get(0)-1,sourceIds.get(100),id);
        scanner.scanPage(id);
        assertThat(tasks.selectForJob(id)).hasSize(100); assertThat(jobs.get(id).scanCompleted()).isFalse();
        scanner.scanPage(id); scanner.scanPage(id);
        assertThat(tasks.selectForJob(id)).hasSize(101); assertThat(jobs.get(id).scanCompleted()).isTrue();
        assertThat(jobs.require(id).getScanCursor()).isEqualTo(sourceIds.get(100));
        verifyNoInteractions(vector);
    }
    @Test void retryLimitAndSuccessCountsSurviveManualRetry() {
        var c=create(); when(embedding.embedDocuments(anyList(),any())).thenThrow(new EmbeddingException(EmbeddingError.TIMEOUT,"stub"));
        for(int attempt=1; attempt<=5; attempt++) { complete(claim()); time(instant.plusSeconds(601)); }
        assertThat(jobs.get(c.getIndexJobId()).status()).isEqualTo("FAILED");
        assertThat(task(c.getIndexJobId()).getAttempts()).isEqualTo(5);
        assertThat(jobs.get(c.getIndexJobId()).total()).isEqualTo(1);
        jobs.retry(c.getIndexJobId()); assertThat(task(c.getIndexJobId()).getAttempts()).isZero();
    }
    @Test @WithMockUser(roles="ADMIN") void rebuildApiReturnsAcceptedAndConflictsWhileActive() throws Exception {
        var logger=(ch.qos.logback.classic.Logger)org.slf4j.LoggerFactory.getLogger("AUDIT");
        var audit=new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();
        audit.start(); logger.addAppender(audit);
        org.springframework.test.web.servlet.MvcResult result;
        try {
            result=mvc.perform(post("/api/admin/knowledge/vector/rebuild")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("QUEUED")).andExpect(jsonPath("$.data.jobType").value("REBUILD")).andReturn();
        } finally { logger.detachAppender(audit); audit.stop(); }
        assertThat(audit.list).anyMatch(event -> event.getFormattedMessage().contains("args=[]"));
        assertThat(audit.list).allMatch(event -> !event.getFormattedMessage().contains("passwordHash")
                && !event.getFormattedMessage().contains("principal"));
        long id=com.example.interview.common.util.JsonUtils.mapper().readTree(result.getResponse().getContentAsString()).path("data").path("jobId").asLong();
        rebuildIds.add(id);
        assertThat(jobs.require(id).getTargetCollection()).endsWith("_j"+id).isNotEqualTo(props.getQdrant().getWriteCollection());
        mvc.perform(post("/api/admin/knowledge/vector/rebuild")).andExpect(status().isOk()).andExpect(jsonPath("$.code").value(10012));
    }
    @Test void manualRetryPreservesSuccessfulSourcesAndCompetesWithRebuild() {
        var a=create(); var b=create();
        jdbc.update("DELETE FROM knowledge_index_task WHERE job_id=?",b.getIndexJobId());
        jdbc.update("DELETE FROM knowledge_index_job WHERE id=?",b.getIndexJobId());
        tx.executeWithoutResult(status -> jobs.addTask(a.getIndexJobId(),chunks.selectSnapshot(b.getId())));
        when(embedding.embedDocuments(anyList(),any())).thenThrow(new EmbeddingException(EmbeddingError.AUTH,"stub"));
        complete(claim());
        doReturn(List.of(new float[]{1,0,0,0,0,0,0,0})).when(embedding).embedDocuments(anyList(),any());
        complete(claim());
        var before=jobs.get(a.getIndexJobId()); assertThat(before.succeeded()).isEqualTo(1); assertThat(before.failed()).isEqualTo(1);
        rebuild();
        assertThatThrownBy(() -> jobs.retry(a.getIndexJobId())).isInstanceOf(BizException.class);
        jobMapper.markTerminal(rebuildIds.get(0),"CANCELLED",null,null);
        jobs.retry(a.getIndexJobId());
        var ts=tasks.selectForJob(a.getIndexJobId());
        assertThat(ts).filteredOn(t -> "SUCCEEDED".equals(t.getStatus())).hasSize(1).allMatch(t -> t.getAttempts()==1);
        complete(claim()); assertThat(jobs.get(a.getIndexJobId()).succeeded()).isEqualTo(2);
    }
    @Test void scannerPageAndCursorRollbackTogether() {
        var c=create(); long id=rebuild();
        jdbc.update("UPDATE knowledge_index_job SET scan_cursor=?,scan_upper_id=? WHERE id=?",c.getId()-1,c.getId(),id);
        doThrow(new org.springframework.dao.DataIntegrityViolationException("page insert interrupted"))
            .when(tasks).insert(any(KnowledgeIndexTask.class));
        assertThatThrownBy(() -> scanner.scanPage(id)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(jobs.require(id).getScanCursor()).isEqualTo(c.getId()-1); assertThat(tasks.selectForJob(id)).isEmpty();
        reset(tasks); scanner.scanPage(id);
        assertThat(tasks.selectForJob(id)).hasSize(1); assertThat(jobs.get(id).scanCompleted()).isTrue();
    }
    @Test void profileCannotBeChangedWhileReplayingFailedTask() {
        var c=create(); when(embedding.embedDocuments(anyList(),any())).thenThrow(new EmbeddingException(EmbeddingError.AUTH,"failure")); complete(claim());
        when(embedding.profile()).thenReturn(EmbeddingProfile.of("localhost","different-model",8,1,"query-v2","doc-v1","norm-v1","split-v1"));
        assertThatThrownBy(() -> jobs.retry(c.getIndexJobId())).isInstanceOf(BizException.class);
        assertThat(task(c.getIndexJobId()).getStatus()).isEqualTo("FAILED");
    }
    @Test @WithMockUser(roles="ADMIN") void apiCountsMaintenanceConflictsAndUnknownJob() throws Exception {
        var c=create();
        mvc.perform(get("/api/admin/knowledge/index-jobs/"+c.getIndexJobId())).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.total").value(1)).andExpect(jsonPath("$.data.pending").value(1));
        mvc.perform(get("/api/admin/knowledge/index-jobs/9223372036854775807")).andExpect(jsonPath("$.code").value(40401));
        mvc.perform(post("/api/admin/knowledge/index-jobs/"+c.getIndexJobId()+"/retry")).andExpect(jsonPath("$.code").value(10012));
        props.getIndex().setAdminWriteEnabled(false);
        mvc.perform(post("/api/admin/knowledge/vector/rebuild")).andExpect(status().isOk()).andExpect(jsonPath("$.code").value(10012));
        mvc.perform(post("/api/admin/knowledge").contentType("application/json")
            .content(com.example.interview.common.util.JsonUtils.toJson(request()))).andExpect(jsonPath("$.code").value(10012));
        mvc.perform(get("/api/admin/knowledge/index-jobs/"+c.getIndexJobId())).andExpect(jsonPath("$.code").value(0));
    }
    @Test @WithMockUser(roles="STUDENT") void allNewEndpointsRequireAdmin() throws Exception {
        mvc.perform(post("/api/admin/knowledge/vector/rebuild")).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(40301));
        mvc.perform(get("/api/admin/knowledge/index-jobs/1")).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/knowledge/index-jobs/1/retry")).andExpect(status().isForbidden());
    }
}
