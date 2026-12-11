package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.embedding.EmbeddingProvider;
import com.example.interview.knowledge.entity.*;
import com.example.interview.knowledge.mapper.*;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.vector.VectorStore;
import org.junit.jupiter.api.BeforeEach;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

abstract class RetrievalTestSupport {
    final RagProperties props = new RagProperties();
    final KnowledgeChunkMapper chunks = mock(KnowledgeChunkMapper.class);
    final KnowledgeIndexJobMapper jobs = mock(KnowledgeIndexJobMapper.class);
    final EmbeddingProvider embedding = mock(EmbeddingProvider.class);
    final VectorStore vectors = mock(VectorStore.class);
    final KeywordExtractor keywords = mock(KeywordExtractor.class);
    final KnowledgeSegmenter segmenter = new KnowledgeSegmenter();
    final KnowledgeSearchRequest request = new KnowledgeSearchRequest(1L,"Redis 缓存如何重建？",null,"不会",List.of("redis"));
    final EmbeddingProfile profile = EmbeddingProfile.of("stub", "stub", 3, 10,
            KnowledgeSegmenter.QUERY_TEMPLATE_VERSION, "doc-v1", "norm-v1", "chunk-v1");
    KnowledgeSearchService service;
    KnowledgeChunk source;

    @BeforeEach
    void setupRetrieval() {
        props.setMode("vector");
        props.setMinScore(0.5);
        props.getQdrant().setWriteCollection("p2_test");
        props.getEmbedding().setApiUrl("http://127.0.0.1/embeddings");
        props.getEmbedding().setApiKey("stub-key");
        props.getQdrant().setUrl("http://127.0.0.1:6333");
        source = source(1, "正常知识", "缓存重建时用互斥锁。\n    rebuild();");
        when(embedding.configured()).thenReturn(true);
        when(embedding.profile()).thenReturn(profile);
        when(embedding.embedQuery(anyString(), any())).thenReturn(new float[]{1,0,0});
        when(vectors.resolveAlias(anyString(),any())).thenReturn("p2_test");
        when(vectors.describeCollection(anyString(),any())).thenReturn(new IndexManifest("p2_test",3,"Cosine",10));
        KnowledgeIndexJob build = new KnowledgeIndexJob();
        build.setIndexVersion("rag-v1"); build.setEmbeddingFingerprint(profile.fingerprint());
        build.setEmbeddingProfileJson(JsonUtils.toJson(profile.toSnapshot()));
        when(jobs.selectReadManifest(anyString(),anyInt())).thenReturn(build);
        when(chunks.selectSourcesBounded(anyList(),anyInt())).thenAnswer(call -> List.of(source));
        when(chunks.searchFulltextBounded(anyLong(),anyString(),anyInt(),anyInt())).thenReturn(List.of(source));
        when(keywords.extractCached(any())).thenAnswer(call -> {
            String s = call.getArgument(0); return s == null || s.isBlank() ? List.of() : List.of("redis","缓存");
        });
        when(keywords.buildBooleanQuery(anyList())).thenAnswer(call -> ((List<?>)call.getArgument(0)).isEmpty()?null:"+redis +缓存");
        when(keywords.buildLooseQuery(anyList())).thenReturn("redis 缓存");
        rebuildService();
    }

    void rebuildService() {
        service = new KnowledgeSearchService(chunks,jobs,embedding,vectors,segmenter,
                new KnowledgeQueryBuilder(segmenter),new FulltextKnowledgeRetriever(chunks,keywords,props),
                new KnowledgeContextFormatter(props),props);
    }

    KnowledgeChunk source(long id, String title, String text) {
        KnowledgeChunk c = new KnowledgeChunk(); c.setId(id); c.setPositionId(1L); c.setStatus("ENABLED");
        c.setTitle(title); c.setContent(text); c.setKeywords("redis,缓存"); c.setSkillTags("redis");
        c.setContentVersion(1L); c.setContentHash(segmenter.sourceHash(c)); return c;
    }

    VectorSearchHit hit(KnowledgeChunk c, int no, double score) {
        return new VectorSearchHit(segmenter.pointId("rag-v1",c.getId(),1,c.getContentHash(),no),
                c.getId(),1,c.getContentHash(),no,c.getTitle(),segmenter.segment(c.getContent()).get(no).text(),
                c.getPositionId(),score,"rag-v1",profile.fingerprint());
    }

    void hits(VectorSearchHit... hits) {
        when(vectors.query(anyString(),any(),anyInt(),anyLong(),anyString(),any(),any())).thenReturn(List.of(hits));
    }
}
