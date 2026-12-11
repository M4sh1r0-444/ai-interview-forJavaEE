package com.example.interview.knowledge.service;

import com.example.interview.knowledge.model.*;
import com.example.interview.common.util.JsonUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class VectorKnowledgeSearchTest extends RetrievalTestSupport {
    @Test void vectorRankingSurvivesUnorderedMysqlRowsAndPassesIsolationParameters() {
        var second = source(2,"第二来源","第二段知识");
        when(chunks.selectSourcesBounded(anyList(),anyInt())).thenReturn(List.of(second,source));
        hits(hit(source,0,0.9),hit(second,0,0.7));
        var r=service.retrieve(request);
        assertThat(r.retrievalType()).isEqualTo(RetrievalType.VECTOR);
        assertThat(r.hits()).extracting(KnowledgeRetrievalHit::chunkId).containsExactly(1L,2L);
        assertThat(r.formattedChunks().get(0)).contains("[K:1:v1:s0]","\n    rebuild();");
        verify(vectors).query(eq("knowledge_active"),any(),eq(20),eq(1L),eq(profile.fingerprint()),eq(0.5),any());
        verify(chunks,never()).searchFulltextBounded(anyLong(),anyString(),anyInt(),anyInt());
    }
    @Test void thresholdAndNonFiniteScoresAreRejectedEvenIfStoreIgnoresThreshold() {
        hits(hit(source,0,0.1),hit(source,0,Double.NaN),hit(source,0,Double.POSITIVE_INFINITY));
        var r=service.retrieve(request);
        assertThat(r.retrievalType()).isEqualTo(RetrievalType.FULLTEXT);
        assertThat(r.fallbackReason()).isEqualTo(FallbackReason.NO_QUALIFIED_HITS);
        assertThat(r.hits().get(0).score()).isNull();
        verify(chunks,never()).selectSourcesBounded(anyList(),anyInt());
    }
    @ParameterizedTest @ValueSource(strings={"disabled","position","version","nullhash","hash","outOfBand","missing","tamperedPayload"})
    void invalidSourcesNeverEnterVectorContext(String kind) {
        var old = hit(source,0,0.9);
        switch(kind) {
            case "disabled" -> source.setStatus("DISABLED");
            case "position" -> source.setPositionId(2L);
            case "version" -> source.setContentVersion(2L);
            case "nullhash" -> source.setContentHash(null);
            case "hash" -> source.setContentHash("other-hash");
            case "outOfBand" -> source.setContent("未经服务修改的原文");
            case "missing" -> when(chunks.selectSourcesBounded(anyList(),anyInt())).thenReturn(List.of());
            case "tamperedPayload" -> old = new VectorSearchHit(old.pointId(),old.chunkId(),1,old.sourceHash(),0,
                    old.title(),"伪造的 payload",1,0.9,old.indexVersion(),old.embeddingFingerprint());
        }
        hits(old);
        var r=service.retrieve(request);
        assertThat(r.fallbackReason()).isEqualTo(FallbackReason.SOURCE_VALIDATION_FAILED);
        assertThat(r.retrievalType()).isNotEqualTo(RetrievalType.VECTOR);
    }
    @Test void multipleSegmentsDoNotConsumeDistinctSourceSlots() {
        props.setTopK(2);
        var longSource=source(3,"长文","甲".repeat(720)+"乙".repeat(720)+"关键末段");
        var second=source(2,"另一来源","其他知识");
        when(chunks.selectSourcesBounded(anyList(),anyInt())).thenReturn(List.of(second,longSource,source));
        hits(hit(longSource,1,0.95),hit(longSource,0,0.92),hit(second,0,0.8),hit(source,0,0.7));
        var r=service.retrieve(request);
        assertThat(r.formattedChunks()).hasSize(2);
        assertThat(r.hits()).extracting(KnowledgeRetrievalHit::chunkId).containsOnly(3L,2L);
        assertThat(r.formattedChunks().get(0)).startsWith("[K:3:v1:s1]");
    }
    @Test void skillsOnlyBreakScoreTiesAndNeverExcludeOtherSources() {
        source.setSkillTags("mysql"); source.setContentHash(segmenter.sourceHash(source));
        var second=source(2,"技能重合","其他内容");
        when(chunks.selectSourcesBounded(anyList(),anyInt())).thenReturn(List.of(source,second));
        hits(hit(source,0,0.9),hit(second,0,0.9));
        assertThat(service.retrieve(request).hits()).extracting(KnowledgeRetrievalHit::chunkId).containsExactly(2L,1L);
    }
    @ParameterizedTest @ValueSource(strings={"missingAlias","writeTarget","dimensions","missingBuild","fingerprint","snapshot"})
    void incompatibleManifestFallsBackBeforeEmbedding(String kind) {
        switch(kind) {
            case "missingAlias" -> when(vectors.resolveAlias(anyString(),any())).thenReturn(null);
            case "writeTarget" -> props.getQdrant().setWriteCollection("different-write-target");
            case "dimensions" -> when(vectors.describeCollection(anyString(),any())).thenReturn(new IndexManifest("x",4,"Cosine",1));
            case "missingBuild" -> when(jobs.selectReadManifest(anyString(),anyInt())).thenReturn(null);
            default -> {
                var build=jobs.selectReadManifest("x",1000);
                if(kind.equals("fingerprint")) build.setEmbeddingFingerprint("old-profile");
                else build.setEmbeddingProfileJson("{}");
            }
        }
        assertThat(service.retrieve(request).fallbackReason()).isEqualTo(FallbackReason.PROFILE_MISMATCH);
        verify(embedding,never()).embedQuery(anyString(),any());
    }
}
