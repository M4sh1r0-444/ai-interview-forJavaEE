package com.example.interview.knowledge;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.service.*;
import com.example.interview.knowledge.vector.VectorStore;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

/** 真实 Qdrant + MySQL + STUB Embedding，只证明在线协议链路，不证明语义提升。 */
@SpringBootTest(properties={"rag.mode=vector","rag.min-score=0.5","rag.embedding.dimensions=8","rag.embedding.model=p2-stub"})
@ActiveProfiles("test")
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
@EnabledIfEnvironmentVariable(named="RAG_QDRANT_IT",matches="true")
class P2VectorRetrievalIT {
    static final String suffix=UUID.randomUUID().toString().replace("-","").substring(0,10);
    static final String collection="rag_p2_"+suffix;
    static final String alias="rag_p2_alias_"+suffix;
    static final String marker="P2缓存联调"+suffix;
    static final StubEmbeddingServer stub=new StubEmbeddingServer();
    static {
        stub.vectorFn=inputs -> inputs.stream().map(t -> {
            float[] v=new float[8]; v[t.contains(marker)?0:1]=1; return v;
        }).toList();
        try { stub.start(); } catch(Exception e) { throw new ExceptionInInitializerError(e); }
    }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("rag.embedding.api-url",stub::url);
        registry.add("rag.embedding.api-key",()->StubEmbeddingServer.API_KEY);
        registry.add("rag.qdrant.url",()->System.getenv().getOrDefault("RAG_QDRANT_IT_URL","http://127.0.0.1:6333"));
        registry.add("rag.qdrant.read-alias",()->alias);
        registry.add("rag.qdrant.write-collection",()->collection);
        registry.add("rag.index.version",()->"p2-it-"+suffix);
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired KnowledgeIndexService index;
    @Autowired KnowledgeSearchService search;
    @Autowired VectorStore store;
    @Autowired RagProperties props;
    @AfterAll static void stopStub() { stub.close(); }
    @Test void actualIndexToIsolatedAliasCanBeReadAndStaleMysqlSourceIsRejected() throws Exception {
        assertThat(jdbc.queryForObject("SELECT DATABASE()",String.class)).isEqualTo("ai_interview_test");
        List<Long> created=new ArrayList<>();
        Map<String,Object> report=new LinkedHashMap<>();
        try {
            for(int position:List.of(1,2)) {
                jdbc.update("INSERT INTO knowledge_chunk(position_id,title,content,keywords,skill_tags,source_type,status) "
                        +"VALUES(?,?,?,?,?,'MANUAL','ENABLED')",position,marker,marker+"：互斥锁重建缓存，逻辑过期兜底。",marker+",缓存,redis","redis_mq");
                created.add(jdbc.queryForObject("SELECT id FROM knowledge_chunk WHERE title=? AND position_id=?",Long.class,marker,position));
            }
            var build=index.build(new KnowledgeIndexService.BuildCommand(collection,null));
            assertThat(build.isPassed()).as("build error=%s",build.getErrorCode()).isTrue();
            store.switchAlias(alias,collection,Deadline.after(3000));
            var request=new KnowledgeSearchRequest(1L,marker+"如何重建缓存？",null,"不会",List.of("redis_mq"));
            var vector=search.retrieve(request);
            assertThat(vector.retrievalType()).isEqualTo(RetrievalType.VECTOR);
            assertThat(vector.hits()).extracting(KnowledgeRetrievalHit::chunkId).containsExactly(created.get(0));
            report.put("recordedAt",LocalDateTime.now().toString()); report.put("passed",true);
            report.put("embedding","LOCAL_STUB_PROTOCOL_ONLY"); report.put("semanticQualityVerified",false);
            report.put("database","ai_interview_test"); report.put("collection",collection); report.put("alias",alias);
            report.put("indexVersion",props.getIndex().getVersion()); report.put("fingerprint",index.profile().fingerprint());
            report.put("queryTemplateVersion",index.profile().queryTemplateVersion()); report.put("dimensions",8);
            report.put("vectorElapsedMs",vector.elapsedMs()); report.put("hitChunkIds",vector.hits().stream().map(KnowledgeRetrievalHit::chunkId).toList());
            jdbc.update("UPDATE knowledge_chunk SET content=CONCAT(content,'绕过服务修改') WHERE id=?",created.get(0));
            var stale=search.retrieve(request);
            assertThat(stale.fallbackReason()).isEqualTo(FallbackReason.SOURCE_VALIDATION_FAILED);
            assertThat(stale.retrievalType()).isEqualTo(RetrievalType.FULLTEXT);
            report.put("staleSourceFallback",stale.fallbackReason()); report.put("fallbackElapsedMs",stale.elapsedMs());
            jdbc.update("UPDATE knowledge_chunk SET status='DISABLED' WHERE id=?",created.get(0));
            var disabled=search.retrieve(request);
            assertThat(disabled.hits()).extracting(KnowledgeRetrievalHit::chunkId).doesNotContain(created.get(0),created.get(1));
            report.put("disabledSourceRejected",true); report.put("positionIsolationVerified",true);
        } finally {
            store.deleteCollection(collection,Deadline.after(5000));
            jdbc.update("DELETE FROM knowledge_index_task WHERE job_id IN (SELECT id FROM knowledge_index_job WHERE target_collection=?)",collection);
            jdbc.update("DELETE FROM knowledge_index_job WHERE target_collection=?",collection);
            for(Long id:created) jdbc.update("DELETE FROM knowledge_chunk WHERE id=? AND title=?",id,marker);
            report.put("isolatedArtifactsCleaned",true);
        }
        if(Boolean.parseBoolean(System.getenv().getOrDefault("RAG_P2_WRITE_REPORT","false"))) {
            Files.writeString(Path.of("../qa/rag/p2-integration.json"),JsonUtils.toJson(report)+"\n");
        }
        System.out.println("P2 real Qdrant protocol report: "+JsonUtils.toJson(report));
    }
}
