package com.example.interview.knowledge;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.service.*;
import com.example.interview.knowledge.mapper.KnowledgeIndexJobMapper;
import com.example.interview.knowledge.vector.VectorStore;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import javax.sql.DataSource;
import java.nio.file.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"rag.mode=vector","rag.min-score=0.5","rag.embedding.dimensions=8","rag.embedding.model=p4-protocol-stub","rag.index.worker-enabled=false"})
@ActiveProfiles("test") @DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
@EnabledIfEnvironmentVariable(named="RAG_QDRANT_IT",matches="true")
class P4FaultRecoveryIT {
    static final String suffix=UUID.randomUUID().toString().replace("-","").substring(0,12);
    static final String collection="rag_p4_fault_"+suffix, second=collection+"_new", alias=collection+"_alias", marker="P4故障缓存"+suffix;
    static final StubEmbeddingServer stub=new StubEmbeddingServer();
    static { stub.vectorFn=inputs->inputs.stream().map(t->{float[] v=new float[8];v[t.contains(marker)?0:1]=1;return v;}).toList();try {stub.start();}catch(Exception e){throw new ExceptionInInitializerError(e);} }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry r) {
        r.add("rag.embedding.api-url",stub::url); r.add("rag.embedding.api-key",()->"stub-key");
        r.add("rag.qdrant.url",()->System.getenv().getOrDefault("RAG_QDRANT_IT_URL","http://127.0.0.1:6333"));
        r.add("rag.qdrant.read-alias",()->alias);r.add("rag.qdrant.write-collection",()->collection);
        r.add("rag.index.version",()->"p4-"+suffix);
    }
    @Autowired JdbcTemplate jdbc; @Autowired KnowledgeIndexService index; @Autowired KnowledgeSearchService search;
    @Autowired VectorStore store; @Autowired RagProperties props; @Autowired KnowledgeIndexJobMapper jobs; @Autowired DataSource dataSource;
    @Autowired KnowledgeAdminService admin; @Autowired KnowledgeIndexLeaseService leases;
    @Autowired KnowledgeIndexWorker worker; @Autowired KnowledgeIndexJobService jobService;
    @AfterAll static void close(){stub.close();}
    @Test void isolatedFaultsRecoverToActualVectorAndActivationRollsBackWithGuards() throws Exception {
        assertThat(jdbc.queryForObject("SELECT DATABASE()",String.class)).isEqualTo("ai_interview_test");
        List<Map<String,Object>> cases=new ArrayList<>(); List<Map<String,Object>> migration=new ArrayList<>();
        Long id=null;
        try {
            jdbc.update("INSERT INTO knowledge_chunk(position_id,title,content,keywords,skill_tags,source_type,status) VALUES(1,?,?,?,?, 'MANUAL','ENABLED')",marker,marker+"互斥锁重建缓存。",marker+",缓存","redis_mq");
            id=jdbc.queryForObject("SELECT id FROM knowledge_chunk WHERE title=?",Long.class,marker);
            var first=index.build(new KnowledgeIndexService.BuildCommand(collection,null)); assertThat(first.isPassed()).isTrue();
            store.switchAlias(alias,collection,Deadline.after(3000));
            var request=new KnowledgeSearchRequest(1L,marker+"如何重建缓存？","","不会",List.of("redis_mq"));
            assertThat(search.retrieve(request).retrievalType()).isEqualTo(RetrievalType.VECTOR);
            for (String fault:List.of("401","429","500","bad-json","dimension","timeout","missing-alias","fingerprint","disabled","deleted","version","hash")) {
                String content=jdbc.queryForObject("SELECT content FROM knowledge_chunk WHERE id=?",String.class,id);
                String hash=jdbc.queryForObject("SELECT content_hash FROM knowledge_chunk WHERE id=?",String.class,id);
                switch(fault) {
                    case "401","429","500" -> stub.respondWith(Integer.parseInt(fault),"{}");
                    case "bad-json" -> stub.respondWith(200,"{");
                    case "dimension" -> stub.respondWith(200,"{\"data\":[{\"index\":0,\"embedding\":[1,0]}]}");
                    case "timeout" -> {stub.delayMs=450;props.getEmbedding().setTimeoutMs(100);}
                    case "missing-alias" -> props.getQdrant().setReadAlias(alias+"_absent");
                    case "fingerprint" -> jdbc.update("UPDATE knowledge_index_job SET embedding_fingerprint='wrong' WHERE id=?",first.getJobId());
                    case "disabled" -> jdbc.update("UPDATE knowledge_chunk SET status='DISABLED' WHERE id=?",id);
                    case "deleted" -> jdbc.update("UPDATE knowledge_chunk SET id=id+1000000 WHERE id=?",id);
                    case "version" -> jdbc.update("UPDATE knowledge_chunk SET content_version=2 WHERE id=?",id);
                    case "hash" -> jdbc.update("UPDATE knowledge_chunk SET content=CONCAT(content,'unexpected') WHERE id=?",id);
                }
                try {
                    var result=search.retrieve(request);
                    assertThat(result.retrievalType()).as(fault).isNotEqualTo(RetrievalType.VECTOR);
                    assertThat(result.elapsedMs()).as(fault).isLessThan(2800);
                    if(Set.of("disabled","deleted").contains(fault)) assertThat(result.hits()).extracting(KnowledgeRetrievalHit::chunkId).doesNotContain(id);
                    cases.add(new LinkedHashMap<>(Map.of("fault",fault,"expected","bounded fallback; invalid vector source rejected", "actual",result.retrievalType().name(),"fallbackReason",result.fallbackReason().name(),"elapsedMs",result.elapsedMs(),"passed",true)));
                } finally {
                    stub.respondNormally();stub.delayMs=0;props.getEmbedding().setTimeoutMs(1200);props.getQdrant().setReadAlias(alias);
                    if(fault.equals("deleted"))jdbc.update("UPDATE knowledge_chunk SET id=? WHERE id=?",id,id+1000000);
                    jdbc.update("UPDATE knowledge_chunk SET content=?,content_hash=?,status='ENABLED',content_version=1 WHERE id=?",content,hash,id);
                    jdbc.update("UPDATE knowledge_index_job SET embedding_fingerprint=? WHERE id=?",index.profile().fingerprint(),first.getJobId());
                }
                var recovered=search.retrieve(request);assertThat(recovered.retrievalType()).as("recovery "+fault).isEqualTo(RetrievalType.VECTOR);
                cases.get(cases.size()-1).put("recovery",Map.of("retrievalType",recovered.retrievalType(),"elapsedMs",recovered.elapsedMs()));
            }
            var next=index.build(new KnowledgeIndexService.BuildCommand(second,null));assertThat(next.isPassed()).isTrue();
            var activation=new KnowledgeActivationService(index,jobs,store,props,dataSource);
            var unsafe=activation.activate(next.getJobId(),collection,false,true,false);
            assertThat(unsafe.get("errorCode")).isEqualTo("MAINTENANCE_CONFIG_REQUIRED");migration.add(unsafe);
            props.setMode("fulltext");props.getIndex().setAdminWriteEnabled(false);
            var wrong=activation.activate(next.getJobId(),"unexpected",false,true,false);
            assertThat(wrong.get("errorCode")).isEqualTo("EXPECTED_OLD_MISMATCH");migration.add(wrong);
            var forward=activation.activate(next.getJobId(),collection,false,true,false);assertThat(forward.get("passed")).isEqualTo(true);migration.add(forward);
            props.getQdrant().setWriteCollection(second);props.setMode("vector");
            assertThat(search.retrieve(request).retrievalType()).isEqualTo(RetrievalType.VECTOR);
            props.getIndex().setAdminWriteEnabled(true); props.getIndex().setWorkerEnabled(true);
            var created = new com.example.interview.knowledge.dto.KnowledgeUpsertRequest();
            created.setPositionId(1L); created.setTitle(marker+"_increment"); created.setContent(marker+"新增知识也要进入新目标。");
            created.setKeywords(marker); created.setSkillTags("redis_mq");
            var incremental = admin.create(created);
            assertThat(jobs.selectById(incremental.getIndexJobId()).getTargetCollection()).isEqualTo(second);
            worker.execute(leases.claim("p4-incremental")); jobService.aggregate(incremental.getIndexJobId());
            assertThat(jobService.get(incremental.getIndexJobId()).status()).isEqualTo("SUCCEEDED");
            assertThat(store.scrollAll(second,Deadline.after(3000))).extracting(PointMeta::chunkId).contains(incremental.getId());
            migration.add(Map.of("kind","POST_ACTIVATION_INCREMENTAL","target",second,"sourceId",incremental.getId(),"passed",true));
            props.setMode("fulltext"); props.getIndex().setAdminWriteEnabled(false); props.getIndex().setWorkerEnabled(false);
            // Rollback always re-builds the old target from current MySQL before switching.
            var refreshed=index.build(new KnowledgeIndexService.BuildCommand(collection,null));assertThat(refreshed.isPassed()).isTrue();
            var rollback=activation.activate(refreshed.getJobId(),second,false,true,false);assertThat(rollback.get("passed")).isEqualTo(true);migration.add(rollback);
            props.getQdrant().setWriteCollection(collection);props.setMode("vector");
            assertThat(search.retrieve(request).retrievalType()).isEqualTo(RetrievalType.VECTOR);
            assertThat(store.scrollAll(collection,Deadline.after(3000))).extracting(PointMeta::chunkId).contains(incremental.getId());
            migration.add(Map.of("kind","ROLLBACK_COVERS_NEW_SOURCE","target",collection,"sourceId",incremental.getId(),"passed",true));
        } finally {
            props.setMode("fulltext"); stub.respondNormally();stub.delayMs=0;
            store.deleteCollection(collection,Deadline.after(5000));store.deleteCollection(second,Deadline.after(5000));
            for(String target:List.of(collection,second)) {
                jdbc.update("DELETE FROM knowledge_index_task WHERE job_id IN (SELECT id FROM knowledge_index_job WHERE target_collection=?)",target);
                jdbc.update("DELETE FROM knowledge_index_job WHERE target_collection=?",target);
            }
            if(id!=null) jdbc.update("DELETE FROM knowledge_chunk WHERE (title=? AND id IN (?,?)) OR title=?",marker,id,id+1000000,marker+"_increment");
            String output=System.getenv("RAG_P4_REPORT");
            if(output!=null) Files.writeString(Path.of(output),JsonUtils.toJson(Map.of("embedding","LOCAL_STUB_PROTOCOL_ONLY", "semanticQualityVerified",false,"cases",cases,"migration",migration,"artifactsCleaned",true))+"\n");
        }
    }
}
