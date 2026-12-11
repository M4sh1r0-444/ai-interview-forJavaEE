package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.mapper.KnowledgeChunkMapper;
import com.example.interview.knowledge.model.Deadline;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class LegacyRetrievalTest {
    @Test void originalAnswerOnlyBaselineExtractsAfterEightHundredCharactersAndTriesStrictThenLoose() {
        var mapper=mock(KnowledgeChunkMapper.class);var keywords=mock(KeywordExtractor.class);
        String answer="无关开头".repeat(300)+"Redis 缓存击穿";
        var terms=List.of("redis","缓存击穿");
        when(keywords.extractCached(answer)).thenReturn(terms);
        when(keywords.buildBooleanQuery(terms)).thenReturn("+redis +缓存击穿");
        when(keywords.buildLooseQuery(terms)).thenReturn("redis 缓存击穿");
        when(mapper.searchFulltextBounded(anyLong(),anyString(),anyInt(),anyInt())).thenReturn(List.of());
        var retriever=new FulltextKnowledgeRetriever(mapper,keywords,new RagProperties());
        retriever.retrieveLegacy(1L,answer,Deadline.after(2500));
        verify(keywords).extractCached(answer);
        var order=inOrder(mapper);
        order.verify(mapper).searchFulltextBounded(eq(1L),eq("+redis +缓存击穿"),eq(5),anyInt());
        order.verify(mapper).searchFulltextBounded(eq(1L),eq("redis 缓存击穿"),eq(5),anyInt());
        verifyNoMoreInteractions(mapper);
    }
}
