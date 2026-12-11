package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.config.RagSqlDeadline;
import com.example.interview.knowledge.mapper.KnowledgeChunkMapper;
import com.example.interview.knowledge.model.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;

@Component
@RequiredArgsConstructor
public class FulltextKnowledgeRetriever {
    private final KnowledgeChunkMapper mapper;
    private final KeywordExtractor keywords;
    private final RagProperties properties;

    public List<KnowledgeRetrievalHit> retrieve(KnowledgeSearchRequest request, Deadline deadline) {
        // 题目词优先；answer-only 包装仍沿用原词序。
        LinkedHashSet<String> terms = new LinkedHashSet<>();
        terms.addAll(keywords.extractCached(KnowledgeQueryBuilder.clip(request.questionText(), 600)));
        terms.addAll(keywords.extractCached(KnowledgeQueryBuilder.clip(request.currentFollowup(), 300)));
        terms.addAll(keywords.extractCached(KnowledgeQueryBuilder.clip(request.answerText(), 800)));
        List<String> list = List.copyOf(terms);
        String strict = keywords.buildBooleanQuery(list);
        if (strict == null) return List.of();
        List<KnowledgeRetrievalHit> hits = query(request.positionId(), strict, deadline);
        if (!hits.isEmpty()) return hits;
        String loose = keywords.buildLooseQuery(list);
        return loose == null || loose.equals(strict) ? hits : query(request.positionId(), loose, deadline);
    }

    /** Pre-vector answer-only baseline: extract from the entire answer, strict AND then loose OR. */
    public List<KnowledgeRetrievalHit> retrieveLegacy(Long positionId, String answerText, Deadline deadline) {
        List<String> terms = keywords.extractCached(answerText);
        String strict = keywords.buildBooleanQuery(terms);
        if (strict == null) return List.of();
        List<KnowledgeRetrievalHit> hits = query(positionId, strict, deadline);
        if (!hits.isEmpty()) return hits;
        String loose = keywords.buildLooseQuery(terms);
        return loose == null || loose.equals(strict) ? hits : query(positionId, loose, deadline);
    }

    public List<KnowledgeRetrievalHit> query(Long positionId, String booleanQuery, Deadline deadline) {
        if (positionId == null || positionId <= 0 || booleanQuery == null || booleanQuery.isBlank()) return List.of();
        return RagSqlDeadline.call(deadline, () -> mapper.searchFulltextBounded(positionId, booleanQuery,
                        properties.getTopK(), RagSqlDeadline.timeoutMs(deadline)))
                .stream().map(c -> new KnowledgeRetrievalHit(c.getId(),
                        c.getContentVersion() == null ? 1 : c.getContentVersion(), 0, c.getTitle(),
                        c.getContent(), null, RetrievalType.FULLTEXT, null)).toList();
    }
}
