package com.example.interview.knowledge;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.dto.*;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.service.*;
import com.example.interview.knowledge.vector.VectorStore;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.nio.file.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real Qdrant and MySQL with LOCAL STUB embeddings: durability/protocol only, no semantic claim. */
@SpringBootTest(properties={"rag.index.poll-interval-ms=3600000", "rag.embedding.dimensions=8",
    "rag.embedding.batch-size=1", "rag.embedding.model=p3-stub"})
@ActiveProfiles("test")
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
@EnabledIfEnvironmentVariable(named="RAG_QDRANT_IT",matches="true")
class KnowledgeIndexQdrantIT {
    static final String suffix=UUID.randomUUID().toString().replace("-","");
    static final String collection="rag_p3_"+suffix;
    static final StubEmbeddingServer stub=new StubEmbeddingServer();
    static { stub.vectorFn=StubEmbeddingServer.hashVectors(8); try { stub.start(); } catch(Exception e) { throw new ExceptionInInitializerError(e); } }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry r) {
        r.add("rag.embedding.api-url",stub::url); r.add("rag.embedding.api-key",()->StubEmbeddingServer.API_KEY);
        r.add("rag.qdrant.url",()->System.getenv().getOrDefault("RAG_QDRANT_IT_URL","http://127.0.0.1:6333"));
        r.add("rag.qdrant.write-collection",()->collection); r.add("rag.index.version",()->"p3-"+suffix);
    }
    @Autowired KnowledgeAdminService admin;
    @Autowired KnowledgeIndexLeaseService leases;
    @Autowired KnowledgeIndexJobService jobs;
    @Autowired KnowledgeIndexWorker worker;
    @Autowired KnowledgeIndexService index;
    @Autowired KnowledgeSegmenter segmenter;
    @Autowired VectorStore store;
    @Autowired JdbcTemplate jdbc;
    @Autowired RagProperties props;
    @MockBean(name="knowledgeIndexClock") Clock clock;
    Instant now;
    final List<Long> created=new ArrayList<>();
    @BeforeEach void setup() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()",String.class)).isEqualTo("ai_interview_test");
        props.getIndex().setWorkerEnabled(true); time(Instant.now()); stub.statusFn=null;
    }
    void time(Instant value) { now=value; when(clock.instant()).thenReturn(value); when(clock.getZone()).thenReturn(ZoneId.systemDefault()); }
    KnowledgeCreateVO create(String content) {
        var r=new KnowledgeUpsertRequest(); r.setPositionId(1L); r.setTitle("P3_QDRANT_"+suffix); r.setContent(content);
        r.setKeywords("缓存击穿,互斥锁"); r.setSkillTags("redis_mq");
        var c=admin.create(r); created.add(c.getId()); return c;
    }
    @AfterEach void cleanup() {
        props.getIndex().setWorkerEnabled(false);
        for(long id:created) {
            var ids=jdbc.queryForList("SELECT DISTINCT job_id FROM knowledge_index_task WHERE chunk_id=?",Long.class,id);
            for(long job:ids) {
                jdbc.update("DELETE FROM knowledge_index_task WHERE job_id=?",job);
                jdbc.update("DELETE FROM knowledge_index_job WHERE id=?",job);
            }
            jdbc.update("DELETE FROM knowledge_chunk WHERE id=? AND title=?",id,"P3_QDRANT_"+suffix);
        }
        store.deleteCollection(collection,Deadline.after(5000));
    }
    @AfterAll static void stop() { stub.close(); }
    @Test void crashAfterUpsertBeforeAckResumesWithStablePointIdsAndFencedLease() throws Exception {
        var c=create("缓存击穿应使用互斥锁或逻辑过期重建，避免数据库压力过大。");
        var original=leases.claim("crashed-worker"); var job=jobs.require(c.getIndexJobId());
        var result=index.indexTask(job,original,()->leases.checkpoint(original));
        assertThat(result.success()).isTrue();
        long written=store.count(collection,Deadline.after(2000)); assertThat(written).isEqualTo(1);
        time(now.plusSeconds(61)); var recovered=leases.claim("restarted-worker"); worker.execute(recovered); jobs.aggregate(job.getId());
        assertThat(store.count(collection,Deadline.after(2000))).isEqualTo(written);
        assertThat(leases.finish(original,"SUCCEEDED",1,null,null,null)).isFalse();
        assertThat(jobs.get(job.getId()).status()).isEqualTo("SUCCEEDED");
        assertThat(store.resolveAlias(props.getQdrant().getReadAlias(),Deadline.after(2000))).isNull();
        if (Boolean.parseBoolean(System.getenv().getOrDefault("RAG_P3_WRITE_REPORT","false"))) {
            var report=new LinkedHashMap<String,Object>();
            report.put("recordedAt",LocalDateTime.now().toString()); report.put("database","ai_interview_test");
            report.put("embedding","LOCAL_STUB_PROTOCOL_ONLY"); report.put("semanticQualityVerified",false);
            report.put("jobId",job.getId()); report.put("collection",collection); report.put("fingerprint",job.getEmbeddingFingerprint());
            report.put("crashAfterWriteRecovered",true); report.put("stablePointCount",written); report.put("lateAckRejected",true);
            report.put("aliasSwitched",false); report.put("artifactsCleanedByAfterEach",true);
            Files.writeString(Path.of("../qa/rag/p3-integration.json"),JsonUtils.toJson(report)+"\n");
        }
    }
    @Test void halfBatchFailureIsRetriedWithoutDuplicatePoints() {
        String content="缓存击穿使用互斥锁重建，逻辑过期保障可用性。".repeat(100);
        var c=create(content); AtomicInteger batches=new AtomicInteger();
        stub.statusFn=input -> batches.incrementAndGet()==2 ? 500 : 0;
        worker.execute(leases.claim("first"));
        assertThat(store.count(collection,Deadline.after(2000))).isEqualTo(1);
        assertThat(jobs.get(c.getIndexJobId()).retryWait()).isEqualTo(1);
        stub.statusFn=null; time(now.plusSeconds(6)); worker.execute(leases.claim("recovered")); jobs.aggregate(c.getIndexJobId());
        assertThat(store.count(collection,Deadline.after(2000))).isEqualTo(segmenter.segment(content).size());
        assertThat(jobs.get(c.getIndexJobId()).succeeded()).isEqualTo(1);
    }
    @Test void lateDeletePreservesReenabledSourceAndCleanupIsExplicit() {
        var c=create("缓存击穿使用互斥锁重建，逻辑过期保障可用性。"); worker.execute(leases.claim("start")); jobs.aggregate(c.getIndexJobId());
        long off=admin.synchronize(c.getId(),null,"DISABLED"); var oldDelete=leases.claim("delete-delayed");
        long on=admin.synchronize(c.getId(),null,"ENABLED"); worker.execute(leases.claim("new-version")); jobs.aggregate(on);
        worker.execute(oldDelete); jobs.aggregate(off);
        assertThat(store.scrollAll(collection,Deadline.after(2000))).allMatch(p -> p.sourceVersion()==3);
        assertThat(store.count(collection,Deadline.after(2000))).isEqualTo(1);
        admin.synchronize(c.getId(),null,"DISABLED");
        var dry=index.cleanup(collection,false); assertThat(dry.isPassed()).isTrue(); assertThat(dry.getActualSegments()).isEqualTo(1);
        assertThat(store.count(collection,Deadline.after(2000))).isEqualTo(1);
        assertThat(index.cleanup(collection,true).isPassed()).isTrue(); assertThat(store.count(collection,Deadline.after(2000))).isZero();
    }
}
