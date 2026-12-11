package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.config.RagSqlDeadline;
import com.example.interview.knowledge.embedding.*;
import com.example.interview.knowledge.entity.KnowledgeChunk;
import com.example.interview.knowledge.entity.KnowledgeIndexJob;
import com.example.interview.knowledge.mapper.KnowledgeChunkMapper;
import com.example.interview.knowledge.mapper.KnowledgeIndexJobMapper;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.vector.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.example.interview.knowledge.model.FallbackReason.*;

/** 向量优先、MySQL 权威回源、有界全文降级；所有热路径都不重试。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeSearchService {
    private final KnowledgeChunkMapper chunkMapper;
    private final KnowledgeIndexJobMapper jobMapper;
    private final EmbeddingProvider embedding;
    private final VectorStore vectors;
    private final KnowledgeSegmenter segmenter;
    private final KnowledgeQueryBuilder queryBuilder;
    private final FulltextKnowledgeRetriever fulltext;
    private final KnowledgeContextFormatter formatter;
    private final RagProperties properties;

    /** 兼容 answer-only 基线，始终为全文模式。 */
    public List<String> searchForAnswer(Long positionId, String answerText) {
        return fulltextResult(new KnowledgeSearchRequest(positionId, null, null, answerText, List.of()),
                Deadline.after(properties.getTotalTimeoutMs()), null, 0, 0, "", System.nanoTime()).formattedChunks();
    }

    /** 明确的全文兼容入口，不访问任何向量客户端。 */
    public List<String> search(Long positionId, String booleanQuery) {
        try {
            return formatter.format(fulltext.query(positionId, booleanQuery, Deadline.after(properties.getTotalTimeoutMs())));
        } catch (Exception e) {
            log.warn("RAG 全文兼容查询失败 position={} error={}", positionId, e.getClass().getSimpleName());
            return List.of();
        }
    }

    public KnowledgeSearchResult retrieve(KnowledgeSearchRequest request) {
        return retrieve(request, new RetrievalDiagnostics());
    }

    /** Same production path, with opt-in measurements for the isolated evaluation CLI. */
    public KnowledgeSearchResult retrieve(KnowledgeSearchRequest request, RetrievalDiagnostics diagnostics) {
        long started = System.nanoTime();
        Deadline total = Deadline.after(properties.getTotalTimeoutMs());
        if (request == null || request.positionId() == null || request.positionId() <= 0) {
            return result(List.of(), EMPTY_QUERY, 0, 0, "", started);
        }
        String query = diagnostics.measure("query", () -> queryBuilder.build(request));
        if (query.isBlank()) return result(List.of(), EMPTY_QUERY, 0, 0, "", started);
        if (!properties.isVectorMode()) return tracedFulltext(request, total, null, 0, 0, "", started, diagnostics);
        Deadline vectorDeadline = total.limit(properties.getVectorBudgetMs());
        int candidates = 0;
        int qualified = 0;
        String fingerprint = "";
        FallbackReason reason;
        try {
            EmbeddingProvider embedding = diagnostics.measure("configuration",
                    () -> ConfiguredEmbeddingProvider.snapshot(this.embedding, vectorDeadline));
            if (!embedding.configured() || properties.getQdrant().getUrl() == null
                    || properties.getQdrant().getUrl().isBlank() || properties.getMinScore() == null) {
                return tracedFulltext(request, total, CONFIG_MISSING, 0, 0, "", started, diagnostics);
            }
            EmbeddingProfile profile = embedding.profile();
            fingerprint = profile.fingerprint().substring(0, Math.min(12, profile.fingerprint().length()));
            if (!diagnostics.measure("manifest", () -> compatibleManifest(profile, vectorDeadline))) {
                return tracedFulltext(request, total, PROFILE_MISMATCH, 0, 0, fingerprint, started, diagnostics);
            }
            float[] vector = diagnostics.measure("embedding", () -> embedding.embedQuery(query, vectorDeadline));
            List<VectorSearchHit> raw = diagnostics.measure("qdrant", () -> vectors.query(properties.getQdrant().getReadAlias(), vector,
                    properties.getCandidateLimit(), request.positionId(), profile.fingerprint(),
                    properties.getMinScore(), vectorDeadline).stream().limit(properties.getCandidateLimit()).toList());
            diagnostics.candidates(raw);
            candidates = raw.size();
            List<VectorSearchHit> scored = raw.stream()
                    .filter(h -> Double.isFinite(h.score()) && h.score() >= properties.getMinScore()).toList();
            if (scored.isEmpty()) reason = NO_QUALIFIED_HITS;
            else {
                List<Long> ids = scored.stream().map(VectorSearchHit::chunkId).distinct().toList();
                Map<Long, KnowledgeChunk> sources = diagnostics.measure("mysql", () -> RagSqlDeadline.call(vectorDeadline,
                                () -> chunkMapper.selectSourcesBounded(ids, RagSqlDeadline.timeoutMs(vectorDeadline)))
                        .stream().collect(Collectors.toMap(KnowledgeChunk::getId, Function.identity())));
                Map<Long, List<KnowledgeSegment>> segments = new HashMap<>();
                List<VectorSearchHit> valid = scored.stream().filter(h -> validSource(h, request.positionId(),
                        profile, sources.get(h.chunkId()), segments)).sorted(Comparator
                        .comparingDouble(VectorSearchHit::score).reversed()
                        .thenComparing(Comparator.comparingInt((VectorSearchHit h) ->
                                skillOverlap(sources.get(h.chunkId()), request.skillTags())).reversed())).toList();
                qualified = valid.size();
                if (vectorDeadline.isExpired() || total.isExpired()) reason = BUDGET_EXHAUSTED;
                else if (valid.isEmpty()) reason = SOURCE_VALIDATION_FAILED;
                else {
                    // 使用 MySQL 重切的原文，不直接信任 payload 正文。
                    List<KnowledgeRetrievalHit> hits = new ArrayList<>();
                    Set<Long> selected = new LinkedHashSet<>();
                    for (VectorSearchHit hit : valid) {
                        if (!selected.contains(hit.chunkId()) && selected.size() >= properties.getTopK()) continue;
                        selected.add(hit.chunkId());
                        KnowledgeChunk source = sources.get(hit.chunkId());
                        hits.add(new KnowledgeRetrievalHit(hit.chunkId(), hit.sourceVersion(), hit.segmentNo(),
                                source.getTitle(), segments.get(hit.chunkId()).get(hit.segmentNo()).text(), hit.score(),
                                RetrievalType.VECTOR, hit.indexVersion()));
                    }
                    diagnostics.vectorHits(hits);
                    return diagnostics.measure("format", () -> result(hits, null, raw.size(), valid.size(), profile.fingerprint().substring(0,12), started));
                }
            }
        } catch (RagSqlDeadline.Exhausted e) { reason = BUDGET_EXHAUSTED;
        } catch (EmbeddingException e) {
            reason = e.getError() == EmbeddingError.TIMEOUT ? EMBEDDING_TIMEOUT
                    : e.getError() == EmbeddingError.NOT_CONFIGURED ? CONFIG_MISSING : EMBEDDING_ERROR;
        } catch (VectorStoreException e) {
            reason = switch (e.getError()) {
                case TIMEOUT -> QDRANT_TIMEOUT;
                case INCOMPATIBLE, FINGERPRINT_MISMATCH -> PROFILE_MISMATCH;
                default -> QDRANT_ERROR;
            };
        } catch (Exception e) {
            reason = total.isExpired() || causedByBudget(e) ? BUDGET_EXHAUSTED : SOURCE_VALIDATION_FAILED;
        }
        return tracedFulltext(request, total, reason, candidates, qualified, fingerprint, started, diagnostics);
    }

    private KnowledgeSearchResult tracedFulltext(KnowledgeSearchRequest request, Deadline total,
            FallbackReason reason, int candidates, int qualified, String fingerprint, long started,
            RetrievalDiagnostics diagnostics) {
        try {
            List<KnowledgeRetrievalHit> hits = diagnostics.measure("fulltext", () -> fulltext.retrieve(request, total));
            FallbackReason finalReason = total.isExpired() ? BUDGET_EXHAUSTED : reason;
            List<KnowledgeRetrievalHit> accepted = total.isExpired() ? List.of() : hits;
            return diagnostics.measure("format", () -> result(accepted, finalReason, candidates, qualified, fingerprint, started));
        } catch (Exception e) {
            return result(List.of(), total.isExpired() || causedByBudget(e) ? BUDGET_EXHAUSTED : FULLTEXT_ERROR,
                    candidates, qualified, fingerprint, started);
        }
    }

    private boolean compatibleManifest(EmbeddingProfile profile, Deadline deadline) {
        String collection = vectors.resolveAlias(properties.getQdrant().getReadAlias(),
                deadline.limit(properties.getQdrant().getTimeoutMs()));
        if (collection == null || !collection.equals(properties.getQdrant().getWriteCollection())) return false;
        IndexManifest manifest = vectors.describeCollection(collection,
                deadline.limit(properties.getQdrant().getTimeoutMs()));
        if (!manifest.isCompatibleWith(profile.dimensions())) return false;
        KnowledgeIndexJob build = RagSqlDeadline.call(deadline,
                () -> jobMapper.selectReadManifest(collection, RagSqlDeadline.timeoutMs(deadline)));
        if (build == null || !properties.getIndex().getVersion().equals(build.getIndexVersion())
                || !profile.fingerprint().equals(build.getEmbeddingFingerprint())) return false;
        try {
            var snapshot = JsonUtils.mapper().readTree(build.getEmbeddingProfileJson());
            // batchSize 不改变向量，其余规范字段必须逐项匹配。
            return profile.toSnapshot().entrySet().stream().filter(e -> !e.getKey().equals("batchSize"))
                    .allMatch(e -> snapshot.has(e.getKey())
                            && String.valueOf(e.getValue()).equals(snapshot.get(e.getKey()).asText()));
        } catch (Exception e) { return false; }
    }

    private boolean validSource(VectorSearchHit hit, Long positionId, EmbeddingProfile profile,
                                KnowledgeChunk source, Map<Long, List<KnowledgeSegment>> segments) {
        if (source == null || !positionId.equals(source.getPositionId()) || hit.positionId() != positionId
                || !"ENABLED".equals(source.getStatus()) || source.getContentVersion() == null
                || source.getContentVersion() != hit.sourceVersion() || source.getContentHash() == null
                || !source.getContentHash().equals(hit.sourceHash())
                || !source.getContentHash().equals(segmenter.sourceHash(source))
                || !profile.fingerprint().equals(hit.embeddingFingerprint())
                || !properties.getIndex().getVersion().equals(hit.indexVersion())) return false;
        List<KnowledgeSegment> pieces = segments.computeIfAbsent(hit.chunkId(), k -> segmenter.segment(source.getContent()));
        return hit.segmentNo() >= 0 && hit.segmentNo() < pieces.size()
                && pieces.get(hit.segmentNo()).text().equals(hit.text())
                && segmenter.pointId(hit.indexVersion(), hit.chunkId(), hit.sourceVersion(), hit.sourceHash(),
                        hit.segmentNo()).equals(hit.pointId());
    }

    private int skillOverlap(KnowledgeChunk source, List<String> skills) {
        if (skills == null) return 0;
        return (int) KeywordExtractor.splitCsv(source.getSkillTags()).stream().filter(skills::contains).count();
    }

    private KnowledgeSearchResult fulltextResult(KnowledgeSearchRequest request, Deadline total,
                                                 FallbackReason reason, int candidates, int qualified,
                                                 String fingerprint, long started) {
        try {
            List<KnowledgeRetrievalHit> hits = fulltext.retrieve(request, total);
            if (total.isExpired()) return result(List.of(), BUDGET_EXHAUSTED, candidates, qualified, fingerprint, started);
            return result(hits, reason, candidates, qualified, fingerprint, started);
        } catch (RagSqlDeadline.Exhausted e) {
            return result(List.of(), BUDGET_EXHAUSTED, candidates, qualified, fingerprint, started);
        } catch (Exception e) {
            return result(List.of(), total.isExpired() || causedByBudget(e) ? BUDGET_EXHAUSTED : FULLTEXT_ERROR,
                    candidates, qualified, fingerprint, started);
        }
    }

    private boolean causedByBudget(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof RagSqlDeadline.Exhausted) return true;
        }
        return false;
    }

    private KnowledgeSearchResult result(List<KnowledgeRetrievalHit> hits, FallbackReason reason,
                                          int candidates, int qualified, String fingerprint, long started) {
        List<String> formatted = formatter.format(hits);
        RetrievalType type = formatted.isEmpty() ? RetrievalType.EMPTY : hits.get(0).retrievalType();
        String version = type == RetrievalType.VECTOR ? properties.getIndex().getVersion() : null;
        return new KnowledgeSearchResult(hits, formatted, type, reason,
                (System.nanoTime() - started) / 1_000_000, version, candidates, qualified, fingerprint);
    }
}
