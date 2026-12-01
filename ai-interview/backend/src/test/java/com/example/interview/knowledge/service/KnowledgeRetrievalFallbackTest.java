package com.example.interview.knowledge.service;

import com.example.interview.knowledge.embedding.*;
import com.example.interview.knowledge.vector.*;
import com.example.interview.knowledge.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class KnowledgeRetrievalFallbackTest extends RetrievalTestSupport {
    @Test void fulltextModeAndCompatibilityMethodsNeverCallVectorServices() {
        props.setMode("fulltext");
        assertThat(service.retrieve(request).retrievalType()).isEqualTo(RetrievalType.FULLTEXT);
        assertThat(service.searchForAnswer(1L,"redis 缓存")).isNotEmpty();
        assertThat(service.search(1L,"+redis")).isNotEmpty();
        verifyNoInteractions(embedding,vectors,jobs);
    }
    @Test void invalidOrEmptyRequestsDoNoIo() {
        assertThat(service.retrieve(null).fallbackReason()).isEqualTo(FallbackReason.EMPTY_QUERY);
        assertThat(service.retrieve(new KnowledgeSearchRequest(null,"问题",null,"答",List.of())).hits()).isEmpty();
        assertThat(service.retrieve(new KnowledgeSearchRequest(0L,"问题",null,"答",List.of())).hits()).isEmpty();
        assertThat(service.retrieve(new KnowledgeSearchRequest(1L,null," ",null,List.of())).fallbackReason()).isEqualTo(FallbackReason.EMPTY_QUERY);
        assertThat(service.search(null,"+redis")).isEmpty();
        verifyNoInteractions(embedding,vectors,jobs,chunks);
    }
    @Test void missingConfigOrUncalibratedThresholdFallsBackWithoutRemoteCalls() {
        props.setMinScore(null);
        assertThat(service.retrieve(request).fallbackReason()).isEqualTo(FallbackReason.CONFIG_MISSING);
        verifyNoInteractions(vectors,jobs);
    }
    @ParameterizedTest @EnumSource(EmbeddingError.class)
    void everyEmbeddingFailureFallsBackWithoutRetry(EmbeddingError error) {
        when(embedding.embedQuery(anyString(),any())).thenThrow(new EmbeddingException(error,"error"));
        var r=service.retrieve(request);
        assertThat(r.retrievalType()).isEqualTo(RetrievalType.FULLTEXT);
        assertThat(r.fallbackReason()).isEqualTo(error==EmbeddingError.TIMEOUT?FallbackReason.EMBEDDING_TIMEOUT:
                error==EmbeddingError.NOT_CONFIGURED?FallbackReason.CONFIG_MISSING:FallbackReason.EMBEDDING_ERROR);
        verify(embedding,times(1)).embedQuery(anyString(),any());
    }
    @ParameterizedTest @EnumSource(VectorStoreError.class)
    void everyVectorFailureFallsBackWithoutRetry(VectorStoreError error) {
        when(vectors.query(anyString(),any(),anyInt(),anyLong(),anyString(),any(),any()))
                .thenThrow(new VectorStoreException(error,"error"));
        var r=service.retrieve(request);
        assertThat(r.retrievalType()).isEqualTo(RetrievalType.FULLTEXT);
        assertThat(r.fallbackReason()).isEqualTo(switch(error) {
            case TIMEOUT -> FallbackReason.QDRANT_TIMEOUT;
            case INCOMPATIBLE,FINGERPRINT_MISMATCH -> FallbackReason.PROFILE_MISMATCH;
            default -> FallbackReason.QDRANT_ERROR;
        });
        verify(vectors,times(1)).query(anyString(),any(),anyInt(),anyLong(),anyString(),any(),any());
    }
    @Test void fulltextTermsPrioritizeQuestionOverLongOffTopicAnswer() {
        props.setMode("fulltext");
        when(keywords.extractCached("主问题 Redis")).thenReturn(List.of("redis","缓存"));
        when(keywords.extractCached("回答偏离数据库事务")).thenReturn(List.of("数据库事务","事务隔离"));
        service.retrieve(new KnowledgeSearchRequest(1L,"主问题 Redis",null,"回答偏离数据库事务",List.of()));
        verify(keywords).buildBooleanQuery(List.of("redis","缓存","数据库事务","事务隔离"));
    }
    @Test void exhaustedBudgetDoesNotStartMoreSql() {
        props.setTotalTimeoutMs(1); props.setVectorBudgetMs(1);
        assertThat(service.retrieve(request).fallbackReason()).isEqualTo(FallbackReason.BUDGET_EXHAUSTED);
        verify(chunks,never()).searchFulltextBounded(anyLong(),anyString(),anyInt(),anyInt());
    }
    @Test void strictThenLooseUsesAtMostTwoQueriesAndReturnsEmptyNormally() {
        props.setMode("fulltext");
        when(chunks.searchFulltextBounded(anyLong(),anyString(),anyInt(),anyInt())).thenReturn(List.of());
        assertThat(service.retrieve(request).retrievalType()).isEqualTo(RetrievalType.EMPTY);
        verify(chunks,times(2)).searchFulltextBounded(anyLong(),anyString(),anyInt(),anyInt());
    }
    @Test void fulltextFailureIsObservableEmptyResult() {
        when(vectors.query(anyString(),any(),anyInt(),anyLong(),anyString(),any(),any())).thenReturn(List.of());
        when(chunks.searchFulltextBounded(anyLong(),anyString(),anyInt(),anyInt())).thenThrow(new IllegalStateException("db failure"));
        var r=service.retrieve(request);
        assertThat(r.retrievalType()).isEqualTo(RetrievalType.EMPTY);
        assertThat(r.fallbackReason()).isEqualTo(FallbackReason.FULLTEXT_ERROR);
    }
}
